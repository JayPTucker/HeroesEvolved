package com.jayptucker.heroesevolved.flight;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.entity.EntityCarryService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.FlightVisualSyncService;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.network.SkyburstMotionPayload;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Flight's transient Momentum and tap-or-hold Skyburst. No state survives a flight session. */
public final class FlightDynamicsService {
    public static final double MAX_MOMENTUM = 100.0D;
    public static final int SKYBURST_TAP_TICKS = 6;
    public static final int SKYBURST_FULL_CHARGE_TICKS = 30;
    public static final int SKYBURST_AUTO_RELEASE_TICKS = 40;
    private static final double SKYBURST_MAX_SPEED = 10;
    /** Skyburst's cooldown, which the key's press starts and its dash's end starts again ({@link #recharge}). */
    private static final ResourceLocation SKYBURST = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "flight_launch");
    private static final double SKYBURST_EXIT_SPEED = 1.25;
    /** A Skyburst driven into the ground at least this fast (blocks a tick) blasts everything round it back. */
    public static final double GROUND_BLAST_MIN_SPEED = 2;
    private static final Map<UUID, Dynamics> STATES = new HashMap<>();

    private FlightDynamicsService() {}

    public static double momentum(ServerPlayer player) {
        Dynamics dynamics = STATES.get(player.getUUID());
        return dynamics == null ? 0 : dynamics.momentum;
    }

    /** Learned techniques can bank airspeed, but cannot create a Flight session or exceed its reserve. */
    public static void addMomentum(ServerPlayer player, double amount) {
        if (!Double.isFinite(amount) || amount <= 0 || !eligible(player) || !FlightService.hasActiveSession(player)) return;
        Dynamics dynamics = state(player);
        dynamics.momentum = Math.clamp(dynamics.momentum + amount, 0, MAX_MOMENTUM);
        announce(player, dynamics);
        FlightVisualSyncService.syncToTrackingPlayers(player);
    }

    public static int skyburstChargeTicks(ServerPlayer player) {
        return com.jayptucker.heroesevolved.skills.SkillTreeService.has(player, "flight_1_2") ? 18 : SKYBURST_FULL_CHARGE_TICKS;
    }

    /** Spending is shared by Skyburst, Dive Bomb and Tempest. */
    public static double consumeMomentum(ServerPlayer player) {
        Dynamics dynamics = STATES.get(player.getUUID());
        if (dynamics == null) return 0;
        double spent = dynamics.momentum;
        dynamics.momentum = 0;
        dynamics.announcedTier = 0;
        return spent;
    }

    public static boolean isCharging(ServerPlayer player) {
        Dynamics dynamics = STATES.get(player.getUUID());
        return dynamics != null && dynamics.charging;
    }

    public static boolean isBursting(ServerPlayer player) {
        Dynamics dynamics = STATES.get(player.getUUID());
        return dynamics != null && dynamics.burstTicks > 0;
    }

    /** Gives other flight maneuvers the burst pose while their own movement takes over. */
    public static void beginBurst(ServerPlayer player, int ticks) {
        if (ticks <= 0 || !FlightService.hasActiveSession(player)) return;
        Dynamics dynamics = state(player);
        recharge(player, dynamics);
        dynamics.skyburst = null;
        dynamics.burstTicks = Math.clamp(ticks, 1, 40);
        FlightVisualSyncService.syncToTrackingPlayers(player);
    }

    /** Stops a dash where it is, keeping Momentum, for a maneuver that takes over the flyer's movement. */
    public static void endBurst(ServerPlayer player) {
        Dynamics dynamics = STATES.get(player.getUUID());
        if (dynamics == null || dynamics.burstTicks == 0 && dynamics.skyburst == null) return;
        recharge(player, dynamics);
        dynamics.skyburst = null;
        dynamics.burstTicks = 0;
        push(player, Vec3.ZERO);
        FlightVisualSyncService.syncToTrackingPlayers(player);
    }

    public static void pressSkyburst(ServerPlayer player) {
        if (!eligible(player) || isCharging(player) || FlightService.isCycloneActive(player)
                || DiveBombService.isDiving(player) || FlightSkillService.isRolling(player)
                || FlightSkillService.isChanneling(player)) return;
        Dynamics dynamics = state(player);
        if (dynamics.skyburst != null) push(player, Vec3.ZERO);
        dynamics.skyburst = null;
        dynamics.recharge = dynamics.wait = 0;
        dynamics.pressedAt = player.serverLevel().getGameTime();
        dynamics.charging = true;
        dynamics.heldTicks = 0;
        dynamics.burstTicks = 0;
        if (!FlightService.hasActiveSession(player)) FlightService.startFlightSession(player, 0);
        PlayerFlightData flight = player.getData(ModDataAttachments.PLAYER_FLIGHT.get());
        player.setData(ModDataAttachments.PLAYER_FLIGHT.get(), flight
                .withLaunchTicksRemaining(0).withVisualPoseActive(false));
        FlightVisualSyncService.syncToTrackingPlayers(player);
    }

    public static void releaseSkyburst(ServerPlayer player) {
        Dynamics dynamics = STATES.get(player.getUUID());
        if (dynamics == null || !dynamics.charging) return;
        dynamics.charging = false;
        ArmPosePayload.clear(player);
        if (!FlightService.hasActiveSession(player) || !eligible(player)
                || !player.getData(ModDataAttachments.PLAYER_FLIGHT.get()).flightEnabled()
                || FlightService.isCycloneActive(player) || DiveBombService.isDiving(player)
                || !dynamics.dimension.equals(player.level().dimension())) {
            forget(player);
            return;
        }
        Vec3 burstStart = player.position();
        double spent = consumeMomentum(player);
        double charge = com.jayptucker.heroesevolved.amplify.Amplification.surged(player) ? 1 : dynamics.heldTicks < SKYBURST_TAP_TICKS ? 0
                : Math.min(1, dynamics.heldTicks / (double) skyburstChargeTicks(player));
        double reserve = spent / MAX_MOMENTUM;
        Vec3 direction = player.getLookAngle().normalize();
        // A low or downward aim on the ground lifts off along the player's heading immediately.
        if (player.onGround() && direction.y < .2) direction = Vec3.directionFromRotation(-12, player.getYRot());
        double peak = Math.min(SKYBURST_MAX_SPEED,
                HeroesEvolvedConfig.COMMON.flightForwardSpeed.get() * 2.5 + charge * 2.25 + reserve * 1.25);
        int ticks = (20 + (int) Math.round(charge * 6 + reserve * 3)) * (com.jayptucker.heroesevolved.amplify.Amplification.overcharged(player) ? 3 : 1);
        dynamics.skyburst = new Skyburst(direction, peak, ticks);
        dynamics.burstTicks = ticks;
        holdWait(player, dynamics, ticks);
        applySkyburst(player, dynamics);
        FlightVisualSyncService.syncToTrackingPlayers(player);

        Vec3 center = FlightVisualGeometry.bodyCenter(burstStart);
        float strength = (float) (4.6 + charge * 2.2 + reserve * 1.2);
        SetPiecePayload.send(player.serverLevel(), Piece.FLIGHT_SKYBURST, center, center.add(direction), strength, null);
        ArmPosePayload.show(player, ArmPose.FLIGHT_BRACE, 10);
        player.serverLevel().playSound(null, center.x, center.y, center.z, ModSounds.SKYBURST_BOOM.get(),
                SoundSource.PLAYERS, (float) (.82 + charge * .12 + reserve * .06), (float) (.92 - charge * .18));
        player.serverLevel().playSound(null, center.x, center.y, center.z, ModSounds.FLIGHT_BOOST.get(),
                SoundSource.PLAYERS, 1.15F, 1.12F);
        CameraShakePayload.sendAround(player.serverLevel(), center, 64, (float) (.42 + charge * .16 + reserve * .07), 9);
        // The release is the dash's sonic boom: it breaks the barrier (and its glass) itself, so the barrier does not
        // boom again a tick later.
        if (peak > SoundBarrier.BARRIER) SoundBarrier.claim(player, center);
        MasteryService.markPowerUse(player, ModAbilities.FLIGHT_ID);
        FlightSkillService.onSkyburst(player, burstStart, direction, spent);
    }

    /** Cancelling never releases a stored burst or spends Momentum. */
    public static boolean cancelSkyburst(ServerPlayer player) {
        Dynamics dynamics = STATES.get(player.getUUID());
        if (dynamics == null || !dynamics.charging) return false;
        dynamics.charging = false;
        dynamics.heldTicks = 0;
        ArmPosePayload.clear(player);
        player.resetFallDistance();
        FlightVisualSyncService.syncToTrackingPlayers(player);
        return true;
    }

    /** Run after FlightService.tick: charging has final say over this tick's movement. */
    public static void tick(ServerPlayer player) {
        // The session (one attachment read) first: eligible() asks every power rule, for every player each tick.
        if (!FlightService.hasActiveSession(player) || !eligible(player)) {
            forget(player);
            return;
        }
        Dynamics dynamics = state(player);
        if (!dynamics.dimension.equals(player.level().dimension())) {
            forget(player);
            return;
        }
        PlayerFlightData flight = player.getData(ModDataAttachments.PLAYER_FLIGHT.get());
        if (DiveBombService.isDiving(player) || FlightService.isCycloneActive(player)
                || FlightSkillService.isRolling(player) || FlightSkillService.isChanneling(player)) {
            if (dynamics.burstTicks > 0) {
                recharge(player, dynamics);
                dynamics.skyburst = null;
                dynamics.burstTicks = 0;
                FlightVisualSyncService.syncToTrackingPlayers(player);
            }
            dynamics.lastPosition = player.position();
            return;
        }
        if (dynamics.burstTicks > 0) {
            if (--dynamics.burstTicks == 0) {
                recharge(player, dynamics);
                dynamics.skyburst = null;
                FlightVisualSyncService.syncToTrackingPlayers(player);
            } else if (dynamics.skyburst != null && !applySkyburst(player, dynamics)) {
                FlightVisualSyncService.syncToTrackingPlayers(player);
            }
            dynamics.lastPosition = player.position();
            return;
        }
        if (dynamics.charging) {
            noteWait(player, dynamics);
            dynamics.heldTicks++;
            push(player, Vec3.ZERO);
            player.resetFallDistance();
            if (dynamics.heldTicks >= SKYBURST_TAP_TICKS) {
                if (dynamics.heldTicks == SKYBURST_TAP_TICKS) {
                    ArmPosePayload.show(player, ArmPose.FLIGHT_COIL, SKYBURST_AUTO_RELEASE_TICKS);
                    player.serverLevel().playSound(null, player.blockPosition(),
                            SoundEvents.BREEZE_CHARGE, SoundSource.PLAYERS, 0.7F, 1.5F);
                }
                if (dynamics.heldTicks == skyburstChargeTicks(player))
                    player.serverLevel().playSound(null, player.blockPosition(),
                            SoundEvents.BREEZE_WHIRL, SoundSource.PLAYERS, 0.7F, 1.8F);
            }
            if (dynamics.heldTicks >= SKYBURST_AUTO_RELEASE_TICKS) releaseSkyburst(player);
        } else {
            // Read real displacement as well as velocity: pressing Forward into a wall earns nothing.
            double distance = player.position().distanceTo(dynamics.lastPosition);
            boolean gaining = flight.flightEnabled() && flight.movingForward() && flight.speedStep() > 0
                    && !player.onGround() && flight.launchTicksRemaining() == 0
                    && player.getDeltaMovement().length() > 0.35D && distance > 0.12D && distance < 12;
            double gain = (0.40D + flight.speedStep() * 0.18D)
                    * (com.jayptucker.heroesevolved.skills.SkillTreeService.has(player, "flight_1_0") ? 1.3D : 1.0D);
            dynamics.momentum = Math.clamp(dynamics.momentum + (gaining ? gain : -0.20D), 0, MAX_MOMENTUM);
            announce(player, dynamics);
        }
        dynamics.lastPosition = player.position();
    }

    public static void forget(ServerPlayer player) {
        Dynamics dynamics = STATES.remove(player.getUUID());
        if (dynamics == null) return;
        recharge(player, dynamics);
        if (dynamics.skyburst != null) push(player, Vec3.ZERO);
        if (dynamics.charging || dynamics.skyburst != null) ArmPosePayload.clear(player);
    }

    public static void clear() { STATES.clear(); }

    /**
     * Reads back, once, the cooldown the key's press started (the table's, after skills and ranks): the action starts
     * it just after {@link #pressSkyburst}, so it is on record by the first charging tick or the release, whichever
     * comes first, and is read before a long hold can let it lapse.
     */
    private static void noteWait(ServerPlayer player, Dynamics dynamics) {
        if (dynamics.pressedAt < 0) return;
        Long expires = player.getData(ModDataAttachments.PLAYER_COOLDOWNS.get()).expirationTimes().get(SKYBURST);
        if (expires != null && expires > dynamics.pressedAt) dynamics.wait = (int) Math.min(Integer.MAX_VALUE, expires - dynamics.pressedAt);
        dynamics.pressedAt = -1000;
    }

    /**
     * Skyburst's wait counts from the end of its dash, not the press. It used to run from the press, and was shorter
     * than a full hold and the thrust together, so a flier could fire dash into dash with no wait at all (Trello,
     * December 2026). On release the cooldown is stretched over the whole dash, so the key is refused (and shows
     * cooling down) while it flies; {@link #recharge} starts the wait again where the dash really ends.
     */
    private static void holdWait(ServerPlayer player, Dynamics dynamics, int dashTicks) {
        noteWait(player, dynamics);
        dynamics.recharge = dynamics.wait;
        dynamics.wait = 0;
        if (dynamics.recharge <= 0) return;
        CooldownService.startCooldown(player, SKYBURST, dashTicks + dynamics.recharge);
        PlayerPowerSyncService.sync(player);
    }

    /**
     * The dash is over (run out, stopped by a wall or the ground, taken over by another maneuver, or flight ended): the
     * wait runs its full length from now. Never longer than what is left of it, so a cooldown made ready meanwhile
     * (Downburst's reward, the admin menu) or shortened (Borrowed Hours) stays as it is.
     */
    private static void recharge(ServerPlayer player, Dynamics dynamics) {
        int wait = dynamics.recharge;
        dynamics.recharge = 0;
        if (wait <= 0 || CooldownService.getRemainingTicks(player, SKYBURST) <= wait) return;
        CooldownService.startCooldown(player, SKYBURST, wait);
        if (!player.hasDisconnected()) PlayerPowerSyncService.sync(player);
    }

    private static boolean eligible(ServerPlayer player) {
        return PowerRules.canAct(player) && !player.isPassenger() && !player.isFallFlying()
                && !player.isInWaterOrBubble()
                && FlightService.isFlightAuthorized(player);
    }

    private static Dynamics state(ServerPlayer player) {
        return STATES.computeIfAbsent(player.getUUID(), ignored -> new Dynamics(
                player.level().dimension(), player.position()));
    }

    private static void announce(ServerPlayer player, Dynamics dynamics) {
        int tier = dynamics.momentum >= MAX_MOMENTUM ? 2 : dynamics.momentum >= 50 ? 1 : 0;
        if (tier > dynamics.announcedTier) {
            player.displayClientMessage(Component.literal(tier == 2
                    ? "FULL MOMENTUM: your next burst, dive or Tempest is empowered."
                    : "Momentum building: hold Skyburst to turn speed into a slingshot.")
                    .withStyle(tier == 2 ? ChatFormatting.WHITE : ChatFormatting.AQUA), true);
            player.serverLevel().playSound(null, player.blockPosition(),
                    SoundEvents.BREEZE_WHIRL, SoundSource.PLAYERS, 0.35F, tier == 2 ? 1.8F : 1.3F);
        }
        dynamics.announcedTier = tier;
    }

    private static void push(ServerPlayer player, Vec3 velocity) {
        boolean changed = player.getDeltaMovement().distanceToSqr(velocity) > 0.0001D;
        player.setDeltaMovement(velocity);
        // Reassure the client periodically while hovering; avoid sending identical zero packets every tick.
        if (changed || velocity.lengthSqr() > 0.0001D || player.tickCount % 4 == 0)
            player.connection.send(new ClientboundSetEntityMotionPacket(player));
    }

    private static boolean applySkyburst(ServerPlayer player, Dynamics dynamics) {
        Skyburst burst = dynamics.skyburst;
        double age = (burst.ticks - dynamics.burstTicks) / (double) (burst.ticks - 1);
        double exit = Math.min(SKYBURST_EXIT_SPEED, burst.peak);
        double speed = burst.peak + (exit - burst.peak) * age * age;
        Vec3 start = player.position();
        Vec3 velocity = SpeedService.swept(player, burst.direction.scale(speed),
                point -> EntityCarryService.canTravelTo(player, point)).subtract(start);
        player.resetFallDistance();
        if (velocity.lengthSqr() < .0001) {
            recharge(player, dynamics);
            dynamics.burstTicks = 0;
            dynamics.skyburst = null;
            push(player, Vec3.ZERO);
            if (burst.direction.y < -.2 && speed >= GROUND_BLAST_MIN_SPEED && grounded(player)) groundBlast(player, speed);
            return false;
        }
        player.setDeltaMovement(velocity);
        PacketDistributor.sendToPlayer(player, new SkyburstMotionPayload(velocity));
        return true;
    }

    /** The ground is under the flyer's feet: the dash was stopped by it, not by a wall or a ceiling. */
    private static boolean grounded(ServerPlayer player) {
        return !player.level().noCollision(player, player.getBoundingBox().move(0, -.3, 0));
    }

    /** A Skyburst's ground blast: 2 to 4.5 blocks and 1 to 5 damage with the dash's speed. Meteor Drop is always more. */
    public static double groundBlastRadius(double speed) {
        return 2 + 2.5 * Math.min(1, speed / SKYBURST_MAX_SPEED);
    }

    public static float groundBlastDamage(double speed) {
        return (float) (1 + 4 * Math.min(1, speed / SKYBURST_MAX_SPEED));
    }

    /** Driven into the ground, the dash's sonic boom goes off against it and throws everything round it back. */
    static void groundBlast(ServerPlayer player, double speed) {
        double s = Math.min(1, speed / SKYBURST_MAX_SPEED);
        Vec3 center = player.position();
        Vec3 up = new Vec3(0, 1, 0);
        PressureWave.blast(player, player.damageSources().explosion(player, player), center, center.add(0, .09, 0), up,
                groundBlastRadius(speed), groundBlastDamage(speed), .6 + .8 * s, .35 + .25 * s, (float) (.5 + .5 * s));
        player.serverLevel().playSound(null, center.x, center.y, center.z, ModSounds.SKYBURST_BOOM.get(),
                SoundSource.PLAYERS, (float) (.7 + .3 * s), 1.1F);
        player.serverLevel().playSound(null, center.x, center.y, center.z, SoundEvents.WIND_CHARGE_BURST.value(),
                SoundSource.PLAYERS, 1F, .8F);
        ArmPosePayload.show(player, ArmPose.FLIGHT_LAND, 12);
    }

    private record Skyburst(Vec3 direction, double peak, int ticks) {}

    private static final class Dynamics {
        final ResourceKey<Level> dimension;
        Vec3 lastPosition;
        double momentum;
        int announcedTier;
        boolean charging;
        int heldTicks;
        int burstTicks;
        Skyburst skyburst;
        /**
         * When the press that began this charge came (until its cooldown is read back), that cooldown, and the wait to
         * start again once the dash it fired is over (0: none, as for a maneuver that only borrows the burst pose).
         */
        long pressedAt = -1000;
        int wait, recharge;
        Dynamics(ResourceKey<Level> dimension, Vec3 position) {
            this.dimension = dimension;
            this.lastPosition = position;
        }
    }
}
