package com.jayptucker.heroesevolved.flight;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.events.EclipseService;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.network.FlightVisualSyncService;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import net.minecraft.sounds.SoundSource;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class FlightService {
    private static final double LAUNCH_ANGLE_RADIANS =
            Math.toRadians(75.0D);
    /** How high up the funnel the flyer circles their Tempest, and how far it draws things in. */
    private static final double CYCLONE_ORBIT_HEIGHT = 8.0D;
    public static final double TEMPEST_PULL = 20.0D;
    /** Fastest the flyer whips round their Tempest, in blocks a tick. */
    private static final double TEMPEST_ORBIT_SPEED = 3.6D;
    private static final int CYCLONE_ASCENT_TICKS = 8;
    public static final int TEMPEST_WINDUP_TICKS = 20;
    /**
     * Ticks of laps it takes the flyer's wind to form the funnel (three seconds: about three and a half laps), and the tightest
     * they circle the eye while it forms and after. Nothing is pulled, and it is not steered, until it has formed; a lap
     * that runs into something before then breaks the wind up.
     */
    public static final int TEMPEST_FORM_TICKS = 60;
    public static final double TEMPEST_TIGHT_ORBIT = 4.5D;
    private static final int SKYBURST_ASCENT_TICKS = 12;

    // Cyclones are short-lived combat effects. Keeping their active state in
    // memory avoids persisting an incomplete tornado across a server restart.
    private static final Map<UUID, CycloneState> ACTIVE_CYCLONES =
            new HashMap<>();

    private static final ResourceLocation FLIGHT_PERMISSION_MODIFIER_ID =
            ResourceLocation.fromNamespaceAndPath(
                    HeroesEvolved.MOD_ID,
                    "flight_permission"
            );

    private static final AttributeModifier FLIGHT_PERMISSION_MODIFIER =
            new AttributeModifier(
                    FLIGHT_PERMISSION_MODIFIER_ID,
                    1.0D,
                    AttributeModifier.Operation.ADD_VALUE
            );

    private FlightService() {
    }

    public static boolean isFlightAuthorized(ServerPlayer player) {
        return com.jayptucker.heroesevolved.ability.service.PlayerAbilityService
                .getAbility(player, ModAbilities.FLIGHT_ID)
                .map(com.jayptucker.heroesevolved.ability.data.AbilityProgress::isUnlocked).orElse(false)
                || com.jayptucker.heroesevolved.mimicry.MimicryService.isBorrowingFlight(player);
    }

    public static boolean hasActiveSession(ServerPlayer player) {
        return player.getData(
                ModDataAttachments.PLAYER_FLIGHT.get()
        ).sessionActive();
    }

    public static boolean isCycloneActive(ServerPlayer player) {
        return ACTIVE_CYCLONES.containsKey(player.getUUID());
    }

    public static void stopForPowerRemoval(ServerPlayer player) {
        com.jayptucker.heroesevolved.energy.StaminaDrain.stop(player, "flight_cyclone");
        if (hasActiveSession(player)) endSession(player, false);
        else {
            FlightDynamicsService.forget(player);
            ACTIVE_CYCLONES.remove(player.getUUID());
        }
    }

    public static void launch(ServerPlayer player) {
        player.serverLevel().playSound(
                null,
                player.getX(),
                player.getY(),
                player.getZ(),
                ModSounds.FLIGHT_LAUNCH.get(),
                SoundSource.PLAYERS,
                0.90F,
                1.0F
        );

        boolean grounded = player.onGround();
        startFlightSession(player, grounded ? SKYBURST_ASCENT_TICKS : 0, true);
        player.resetFallDistance();
        if (grounded) {
            applyLaunchAscentVelocity(player);
            showRelease(player.serverLevel(), player.position().add(0, .12, 0),
                    player.getDeltaMovement().normalize(), 1.5F);
        } else {
            Vec3 direction = player.getLookAngle().normalize();
            setPlayerVelocity(player, direction.scale(Math.min(3.6D,
                    HeroesEvolvedConfig.COMMON.flightForwardSpeed.get())));
            FlightDynamicsService.beginBurst(player, 12);
            Vec3 center = FlightVisualGeometry.bodyCenter(player.position());
            showRelease(player.serverLevel(), center, direction, 1.6F);
        }
        MasteryService.markPowerUse(player, ModAbilities.FLIGHT_ID);
    }

    public static boolean toggleFlight(ServerPlayer player) {
        PlayerFlightData flightData = player.getData(
                ModDataAttachments.PLAYER_FLIGHT.get()
        );

        if (flightData.flightEnabled()) {
            endSession(player, false);
            return true;
        }

        // Flight Toggle may be used from the ground or while falling.
        // Launch is optional mobility, not a prerequisite for sustained flight.
        startFlightSession(player, 0);
        Vec3 at = player.position().add(0, .15, 0);
        SetPiecePayload.send(player.serverLevel(), Piece.FLIGHT_INTERCEPT, at, at, .85F, null);
        player.serverLevel().playSound(null, player.blockPosition(),
                SoundEvents.BREEZE_WHIRL, SoundSource.PLAYERS, .35F, 1.45F);
        return true;
    }

    /**
     * Tempest: a tornado touches down on the ground ahead (however high you are flying), rises over its wind-up,
     * and you circle it partway up its funnel. Look to steer it across the ground; it draws in everything for
     * twenty blocks, carries it up its wall, then throws its captives clear. It wears the sky's colours.
     */
    public static void startCyclone(ServerPlayer player) {
        FlightDynamicsService.cancelSkyburst(player);
        double strength = 1.0D + FlightDynamicsService.consumeMomentum(player) / 200.0D;
        Vec3 horizontalLook = horizontalLookDirection(player);
        double orbitRadius = HeroesEvolvedConfig.COMMON.flightCycloneOrbitRadius.get();
        Vec3 ahead = player.position().add(horizontalLook.scale(orbitRadius));
        Vec3 center = ground(player.serverLevel(), ahead, 4,
                Math.max(0, BlockPos.containing(ahead).getY() - player.level().getMinBuildHeight()));
        if (center == null) center = ahead;
        Vec3 fromCenter = player.position().subtract(center);
        startFlightSession(player, 0);
        ACTIVE_CYCLONES.put(player.getUUID(), new CycloneState(center,
                Math.atan2(fromCenter.z, fromCenter.x),
                HeroesEvolvedConfig.COMMON.flightCycloneDurationSeconds.get() * 20,
                CYCLONE_ASCENT_TICKS, TEMPEST_WINDUP_TICKS, strength));
        com.jayptucker.heroesevolved.energy.StaminaDrain.start(player, "flight_cyclone",
                com.jayptucker.heroesevolved.ability.PowerBalance.drain("flight_cyclone", 12), false, () -> cancelCyclone(player));
        syncTempest(player, ACTIVE_CYCLONES.get(player.getUUID()), false);
        player.serverLevel().playSound(null, player.blockPosition(),
                SoundEvents.BREEZE_CHARGE, SoundSource.PLAYERS, 1.0F, 0.75F);
        MasteryService.markPowerUse(player, ModAbilities.FLIGHT_ID);
        FlightVisualSyncService.syncToTrackingPlayers(player);
    }

    /** Shift + V always cancels for free, including during the wind-up. */
    public static boolean cancelCyclone(ServerPlayer player) {
        com.jayptucker.heroesevolved.energy.StaminaDrain.stop(player, "flight_cyclone");
        CycloneState cyclone = ACTIVE_CYCLONES.remove(player.getUUID());
        if (cyclone == null) return false;
        syncTempest(player, cyclone, true);
        setPlayerVelocity(player, Vec3.ZERO);
        player.setData(ModDataAttachments.PLAYER_FLIGHT.get(),
                player.getData(ModDataAttachments.PLAYER_FLIGHT.get()).withVisualPoseActive(false));
        player.resetFallDistance();
        FlightVisualSyncService.syncToTrackingPlayers(player);
        return true;
    }

    public static void setForwardInput(ServerPlayer player, boolean movingForward) {
        PlayerFlightData data = player.getData(ModDataAttachments.PLAYER_FLIGHT.get());
        if (!data.flightEnabled() || isCycloneActive(player)) return;
        if (movingForward && !com.jayptucker.heroesevolved.ability.service.PowerRules.canAct(player)) return;
        player.setData(ModDataAttachments.PLAYER_FLIGHT.get(), data.withForwardInput(movingForward));
        // Keep key state current without letting maneuver input change the cruise.
        if (FlightDynamicsService.isCharging(player) || FlightDynamicsService.isBursting(player)
                || DiveBombService.isDiving(player)
                || FlightSkillService.isRolling(player) || FlightSkillService.isChanneling(player)) return;
        if (!movingForward && data.visualPoseActive())
            setPlayerVelocity(player, player.getDeltaMovement().scale(.45));
        refreshSpeedState(player);
    }

    public static void changeSpeed(ServerPlayer player, int direction) {
        PlayerFlightData data = player.getData(ModDataAttachments.PLAYER_FLIGHT.get());
        if (direction == 0 || !data.flightEnabled() || player.onGround() || !player.isAlive()
                || !com.jayptucker.heroesevolved.ability.service.PowerRules.canAct(player)
                || player.isSpectator() || player.isPassenger() || isCycloneActive(player)
                || FlightDynamicsService.isCharging(player) || DiveBombService.isDiving(player)
                || FlightSkillService.isRolling(player) || FlightSkillService.isChanneling(player)
                || EclipseService.arePowersSuppressed(player)
                || !isFlightAuthorized(player)) return;
        int level = com.jayptucker.heroesevolved.mimicry.MimicryService.workingTier(player, com.jayptucker.heroesevolved.ability.registry.ModAbilities.FLIGHT_ID);
        int step = FlightSpeedControl.adjust(data.speedStep(), direction, level);
        player.setData(ModDataAttachments.PLAYER_FLIGHT.get(), data.withSpeedStep(step));
        if (!FlightDynamicsService.isBursting(player)) {
            if (step == 0 && data.speedStep() > 0) setPlayerVelocity(player, player.getDeltaMovement().scale(.25D));
            refreshSpeedState(player);
        }
        FlightVisualSyncService.syncToTrackingPlayers(player);
        player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                "message.heroesevolved.flight_speed", step + 1, FlightSpeedControl.maximumStep(level) + 1), true);
    }

    private static void refreshSpeedState(ServerPlayer player) {
        PlayerFlightData data = player.getData(ModDataAttachments.PLAYER_FLIGHT.get());
        int step = Math.min(data.speedStep(), FlightSpeedControl.maximumStep(com.jayptucker.heroesevolved.mimicry.MimicryService.workingTier(player, com.jayptucker.heroesevolved.ability.registry.ModAbilities.FLIGHT_ID)));
        boolean active = data.movingForward() && step > 0 && !player.onGround() && data.launchTicksRemaining() == 0
                && !FlightDynamicsService.isCharging(player) && !FlightSkillService.isRolling(player)
                && !FlightSkillService.isChanneling(player);
        PlayerFlightData updated = data.withSpeedStep(step).withVisualPoseActive(active);
        if (updated == data) return;
        player.setData(ModDataAttachments.PLAYER_FLIGHT.get(), updated);
        // Starting to cruise used to set off an explosion with a boom (every scroll up from a hover, every press of
        // Forward). The only boom now is the sound barrier's, which SoundBarrier decides from real speed.
        FlightVisualSyncService.syncToTrackingPlayers(player);
    }

    static void startFlightSession(
            ServerPlayer player,
            int launchDelayTicks
    ) {
        startFlightSession(player, launchDelayTicks, false);
    }

    private static void startFlightSession(ServerPlayer player, int launchDelayTicks, boolean preserveCruise) {
        CRUISING.remove(player.getUUID());
        PlayerFlightData current = player.getData(ModDataAttachments.PLAYER_FLIGHT.get());
        boolean grantedMayfly = current.grantedMayfly() || grantFlightPermission(player);

        player.getAbilities().flying = true;
        player.onUpdateAbilities();

        player.setData(
                ModDataAttachments.PLAYER_FLIGHT.get(),
                preserveCruise && current.flightEnabled() ? current.enableFlight(grantedMayfly)
                        .withLaunchTicksRemaining(launchDelayTicks).withVisualPoseActive(false)
                        : PlayerFlightData.empty().startLaunch(grantedMayfly, launchDelayTicks)
        );

        FlightVisualSyncService.syncToTrackingPlayers(player);
    }

    /** Where each flier was last tick, for the wind of their flight. */
    private record Rushed(Vec3 at, long tick) {}
    private static final java.util.Map<java.util.UUID, Rushed> RUSHED = new java.util.HashMap<>();

    public static void tick(ServerPlayer player) {
        PlayerFlightData flightData = player.getData(
                ModDataAttachments.PLAYER_FLIGHT.get()
        );

        // Persistent movement is subject to the same gates as activation.
        if (!player.isAlive() || player.isSpectator() || player.isPassenger() || player.isFallFlying()
                || player.isInWaterOrBubble() || EclipseService.arePowersSuppressed(player)
                || (flightData.sessionActive() && !isFlightAuthorized(player))) {
            if (flightData.sessionActive()) {
                endSession(player, player.isAlive());
            } else FlightDynamicsService.forget(player);
            return;
        }

        if (!flightData.sessionActive()) {
            return;
        }
        // The wind of a fast flight blows out the fire it passes through (Trello, November 2026).
        long rushTick = player.serverLevel().getGameTime();
        Rushed was = RUSHED.put(player.getUUID(), new Rushed(player.position(), rushTick));
        if (was != null && was.tick() == rushTick - 1) {
            com.jayptucker.heroesevolved.ability.service.Elements.rush(player, was.at(), player.position());
            SoundBarrier.check(player, was.at(), player.position());
            // Cruise flown through a foe rams it, and a tight turn low down leaves vortices (December 2026).
            CruiseStrikes.travel(player, was.at(), player.position(), flightData.visualPoseActive()
                    && flightData.flightEnabled() && flightData.launchTicksRemaining() == 0 && !isCycloneActive(player)
                    && !FlightDynamicsService.isCharging(player) && !FlightDynamicsService.isBursting(player)
                    && !DiveBombService.isDiving(player) && !FlightSkillService.isRolling(player)
                    && !FlightSkillService.isChanneling(player));
        }
        if (com.jayptucker.heroesevolved.ability.service.PowerRules.immobilized(player)) {
            FlightDynamicsService.forget(player);
            cancelCyclone(player);
            setPlayerVelocity(player, Vec3.ZERO);
            return;
        }

        if (!flightData.flightEnabled()) {
            if (player.onGround()) {
                endSession(player, false);
            }

            return;
        }

        // A session started on the ground may remain ready for takeoff.
        // Once the player has actually left the ground, landing ends it.
        if (!player.onGround()) {
            if (!flightData.hasBeenAirborne()) {
                flightData = flightData.markAirborne();
                player.setData(
                        ModDataAttachments.PLAYER_FLIGHT.get(),
                        flightData
                );
            }
        } else if (flightData.hasBeenAirborne() && !FlightDynamicsService.isCharging(player)
                && !isCycloneActive(player) && flightData.launchTicksRemaining() == 0) {
            // Touched down in the middle of a steep cruise dive: the dive strikes where the flyer landed.
            CruiseStrikes.landed(player);
            endSession(player, false);
            return;
        }

        flightData = handlePendingForwardLaunch(player, flightData);

        // Launch has its own one-time cost. Sustained-flight drain begins
        // only after its upward/forward launch movement has finished.
        if (flightData.launchTicksRemaining() > 0) {
            return;
        }

        boolean cycloneActive = tickCyclone(player);
        flightData = player.getData(ModDataAttachments.PLAYER_FLIGHT.get());

        if (!cycloneActive && !FlightDynamicsService.isCharging(player) && !FlightDynamicsService.isBursting(player)
                && !DiveBombService.isDiving(player)
                && !FlightSkillService.isRolling(player) && !FlightSkillService.isChanneling(player)) {
            refreshSpeedState(player);
            flightData = player.getData(ModDataAttachments.PLAYER_FLIGHT.get());
            if (applyForwardFlightMovement(player, flightData)) return;
        }

        if (flightData.visualPoseActive()) {
            MasteryService.markPowerUse(player, ModAbilities.FLIGHT_ID);
        }

        long gameTime = player.serverLevel().getGameTime();

        // Both modes use the pitched flight pose; cyclone yaw follows travel.

        // Wind rushing past at Boost speed whitens the edges of vision.
        if (flightData.visualPoseActive() && gameTime % 10 == 0) {
            com.jayptucker.heroesevolved.network.ScreenTintPayload.send(
                    player, 0x25F0EFE7, 14,
                    com.jayptucker.heroesevolved.network.ScreenTintPayload.Style.EDGE
            );
        }

        // Vapor is reconstructed on clients from the existing synchronized flight pose.

        // Tempest pays its own wind upkeep through StaminaDrain; never also charge ordinary cruise here.
        if (cycloneActive) {
            return;
        }

        if (gameTime % 20 != 0) {
            return;
        }

        double energyDrain = drainPerSecond(flightData.visualPoseActive());

        // Past an empty bar Flight over-exerts: it keeps you up on your health until you land or your body gives out.
        double before = PlayerEnergyService.getStamina(player);
        if (!OverexertionService.drain(player, energyDrain)) {
            endSession(player, true);
            return;
        }
        double paid = before - PlayerEnergyService.getStamina(player);
        if (paid > 0) MasteryService.awardEnergySpent(player, (int) Math.round(paid));
    }

    /**
     * Stamina a second for staying in the air (Trello, November 2026: it drained far too fast). Flying forward costs
     * the balance table's {@code flight_toggle} drain; hovering a share of it set by the two config values.
     */
    public static double drainPerSecond(boolean movingForward) {
        double forward = com.jayptucker.heroesevolved.ability.PowerBalance.scaledDrain("flight_toggle",
                HeroesEvolvedConfig.COMMON.flightBoostEnergyDrainPerSecond.get());
        if (movingForward) return forward;
        double boost = HeroesEvolvedConfig.COMMON.flightBoostEnergyDrainPerSecond.get();
        return boost <= 0 ? 0 : forward * HeroesEvolvedConfig.COMMON.flightEnergyDrainPerSecond.get() / boost;
    }

    private static PlayerFlightData handlePendingForwardLaunch(
            ServerPlayer player,
            PlayerFlightData flightData
    ) {
        if (flightData.launchTicksRemaining() <= 0) {
            return flightData;
        }

        // A short, controlled takeoff clears the ground before the forward burst.
        applyLaunchAscentVelocity(player);

        int remainingTicks = flightData.launchTicksRemaining() - 1;

        PlayerFlightData updatedData = flightData.withLaunchTicksRemaining(
                remainingTicks
        );

        player.setData(
                ModDataAttachments.PLAYER_FLIGHT.get(),
                updatedData
        );

        if (remainingTicks == 0) {
            applyForwardLaunchVelocity(player);
        }

        return updatedData;
    }

    /** One tick of cruise. True if it ended the flight (a dive that struck the ground). */
    private static boolean applyForwardFlightMovement(
            ServerPlayer player,
            PlayerFlightData flightData
    ) {
        if (!flightData.visualPoseActive() || FlightDynamicsService.isBursting(player)) {
            CRUISING.remove(player.getUUID());
            return false;
        }

        Vec3 lookDirection = player.getLookAngle().normalize();
        Vec3 currentVelocity = player.getDeltaMovement();
        currentVelocity = withoutFriction(player, currentVelocity, CRUISING.get(player.getUUID()));
        double desiredCruiseSpeed = cruiseSpeed(player, flightData.speedStep(), lookDirection);
        // Approach the selected velocity in either direction, so scrolling down brakes
        // rather than retaining the old minimum-speed boost indefinitely.
        double alignment = currentVelocity.lengthSqr() < .01 ? 1 : currentVelocity.normalize().dot(lookDirection);
        double steering = .20 + .16 * (1 - Math.max(0, alignment));
        Vec3 next = currentVelocity.lerp(lookDirection.scale(desiredCruiseSpeed), steering);
        // A steep dive that reaches the ground this tick lands in a dive strike, and the flight is over.
        if (CruiseStrikes.diveInto(player, next)) {
            endSession(player, false);
            return true;
        }
        setPlayerVelocity(player, next);
        CRUISING.put(player.getUUID(), next);
        return false;
    }

    /**
     * The velocity to ease on from: the one we set last tick, if all that has happened to it since is vanilla's own air
     * friction, which the player's server tick applies once for each movement packet (none, one or a bunch of them a
     * tick): 0.91 across, and 0.6 up and down in creative-style flight (gravity and 0.98 otherwise). Eased from what
     * the friction left, the cruise settled at three quarters of the speed asked for: the old top flew at 2.2 blocks a
     * tick, not 3 (December 2026, measured in the speed preview; game-test players are never ticked, so tests never
     * saw it). Anything else (a knock, a wall, another power's slow) is taken as it is. Flame Flight's jets
     * ({@code PyroFlightService}) ease the same way and use it too.
     */
    public static Vec3 withoutFriction(ServerPlayer player, Vec3 current, Vec3 last) {
        if (last == null) return current;
        double tolerance = .02 * last.length() + .01;
        boolean flying = player.getAbilities().flying;
        Vec3 expected = last;
        for (int packets = 0; packets <= 3; packets++) {
            if (current.distanceTo(expected) <= tolerance) return last;
            double y = flying ? expected.y * .6 : player.isNoGravity() ? expected.y * .98 : (expected.y - .08) * .98;
            expected = new Vec3(expected.x * .91, y, expected.z * .91);
        }
        return current;
    }

    /** The cruise velocity last set for each flyer, to tell vanilla's friction from a real push. */
    private static final Map<UUID, Vec3> CRUISING = new HashMap<>();

    /** Forgets a flyer's cruise (logout, death, a new dimension, the server stopping). */
    public static void forgetCruise(ServerPlayer player) { CRUISING.remove(player.getUUID()); }

    public static void clearCruises() { CRUISING.clear(); }

    /**
     * The speed the wheel step asks for, flying along {@code look}: {@link FlightSpeedControl#cruise}, held to
     * {@link FlightSpeedControl#OUTRUN} while the world ahead has not loaded yet, so a flyer never outruns the chunks
     * being made for them (the old top speed's cost, no more).
     */
    public static double cruiseSpeed(ServerPlayer player, int step, Vec3 look) {
        return heldToLoadedWorld(player, FlightSpeedControl.cruise(step, HeroesEvolvedConfig.COMMON.flightCruiseSpeed.get()), look);
    }

    /**
     * A cruise speed {@code wanted} along {@code look}, held to {@link FlightSpeedControl#OUTRUN} while the chunk a
     * second of travel ahead has not loaded. Flight's cruise and Flame Flight's jets both ask it.
     */
    public static double heldToLoadedWorld(ServerPlayer player, double wanted, Vec3 look) {
        if (wanted <= FlightSpeedControl.OUTRUN) return wanted;
        int view = player.server == null ? 10 : player.server.getPlayerList().getViewDistance();
        double reach = FlightSpeedControl.lookahead(wanted, view);
        Vec3 ahead = player.position().add(look.x * reach, 0, look.z * reach);
        return player.serverLevel().hasChunkAt(net.minecraft.util.Mth.floor(ahead.x), net.minecraft.util.Mth.floor(ahead.z))
                ? wanted : FlightSpeedControl.OUTRUN;
    }

    /** True once a Tempest's funnel has formed from the flyer's laps (and is pulling). */
    public static boolean tempestFormed(ServerPlayer player) {
        CycloneState cyclone = ACTIVE_CYCLONES.get(player.getUUID());
        return cyclone != null && cyclone.formedAt >= 0;
    }

    /** How far out the flyer circles: tight round the eye, never inside the funnel's wall at their height. */
    private static double orbitRadius(double ring) {
        double tight = Math.min(HeroesEvolvedConfig.COMMON.flightCycloneOrbitRadius.get(), TEMPEST_TIGHT_ORBIT);
        return Math.max(tight, com.jayptucker.heroesevolved.speed.TornadoShape.radius((float) CYCLONE_ORBIT_HEIGHT,
                com.jayptucker.heroesevolved.speed.TornadoShape.HEIGHT, (float) ring) + 1.6D);
    }

    private static boolean tickCyclone(ServerPlayer player) {
        CycloneState cyclone = ACTIVE_CYCLONES.get(player.getUUID());
        if (cyclone == null) return false;
        double radius = HeroesEvolvedConfig.COMMON.flightCycloneRadius.get();
        long time = player.serverLevel().getGameTime();
        cyclone.age++;
        if (cyclone.age % 2 == 0) syncTempest(player, cyclone, false);
        if (cyclone.windupTicks > 0) {
            // The flyer gathers the wind where the eye will be.
            setPlayerVelocity(player, player.getDeltaMovement().scale(.72));
            player.resetFallDistance();
            cyclone.windupTicks--;
            return true;
        }
        boolean formed = cyclone.formedAt >= 0;
        if (formed) {
            // Once it has formed, looking steers it across the ground; forward input and wheel speed never override its orbit.
            Vec3 candidate = cyclone.center.add(horizontalLookDirection(player).scale(0.16D));
            Vec3 landed = ground(player.serverLevel(), candidate, 3, 12);
            if (landed != null) cyclone.center = cyclone.center.lerp(landed, .25);
        }
        if (cyclone.ascentTicksRemaining > 0 || !cyclone.orbiting && Math.abs(cyclone.center.y + CYCLONE_ORBIT_HEIGHT - player.getY()) > 1.5) {
            double ascent = cyclone.center.y + CYCLONE_ORBIT_HEIGHT - player.getY();
            Vec3 approach = new Vec3(0, Math.clamp(ascent * .35, -3, 1.4), 0);
            setPlayerVelocity(player, SpeedService.swept(player, approach).subtract(player.position()));
            if (cyclone.ascentTicksRemaining > 0) cyclone.ascentTicksRemaining--;
        } else {
            // Whip round the eye partway up where the funnel will stand, tight to it, at the configured turn rate
            // (never over three and a half blocks a tick): a lap about every two-thirds of a second once up to speed.
            // An ideal point runs round the circle and the flyer is carried along with it, nudged gently back toward
            // it: aiming straight at it from a position the client reported a tick ago overshoots at this speed.
            double orbitRadius = orbitRadius(radius);
            if (!cyclone.orbiting) {
                Vec3 offset = player.position().subtract(cyclone.center).multiply(1, 0, 1);
                if (offset.lengthSqr() > 0.01D) cyclone.angleRadians = Math.atan2(offset.z, offset.x);
                cyclone.orbiting = true;
            }
            double speed = Math.min(orbitRadius * HeroesEvolvedConfig.COMMON.flightCycloneOrbitSpeed.get() * 3.0D, TEMPEST_ORBIT_SPEED);
            // The laps spin up over the first two seconds of forming, from a quarter of full speed.
            double entry = Math.clamp(++cyclone.orbitTicks / 40D, 0, 1);
            speed *= .25 + .75 * entry * entry * (3 - 2 * entry);
            double angle = cyclone.angleRadians, next = angle + speed / orbitRadius;
            Vec3 ideal = cyclone.center.add(Math.cos(angle) * orbitRadius, CYCLONE_ORBIT_HEIGHT, Math.sin(angle) * orbitRadius);
            Vec3 ahead = cyclone.center.add(Math.cos(next) * orbitRadius, CYCLONE_ORBIT_HEIGHT, Math.sin(next) * orbitRadius);
            Vec3 correction = ideal.subtract(player.position()).scale(0.3D);
            if (correction.length() > 1.2D) correction = correction.normalize().scale(1.2D);
            Vec3 orbit = ahead.subtract(ideal).add(correction);
            Vec3 smoothOrbit = player.getDeltaMovement().lerp(orbit, .28);
            Vec3 reached = SpeedService.swept(player, smoothOrbit);
            // Before the funnel has formed, a lap that runs into anything breaks the wind up.
            if (!formed && reached.distanceToSqr(player.position().add(smoothOrbit)) > .09D) {
                breakUp(player, cyclone);
                return true;
            }
            setPlayerVelocity(player, reached.subtract(player.position()));
            cyclone.angleRadians = next;
            if (!formed && ++cyclone.formTicks >= TEMPEST_FORM_TICKS) form(player, cyclone);
        }
        PlayerFlightData flightData = player.getData(ModDataAttachments.PLAYER_FLIGHT.get());
        if (!flightData.visualPoseActive()) {
            player.setData(ModDataAttachments.PLAYER_FLIGHT.get(), flightData.withVisualPoseActive(true));
            FlightVisualSyncService.syncToTrackingPlayers(player);
        }
        player.resetFallDistance();
        // Until it has formed it pulls nothing, and its time has not begun.
        if (cyclone.formedAt < 0) return true;
        int built = cyclone.age - cyclone.formedAt;
        com.jayptucker.heroesevolved.speed.TornadoWind.blowTempest(player, player.serverLevel(), cyclone.center, built,
                (float) radius, TEMPEST_PULL, (float) cyclone.strength * 1.5F, false, cyclone.caught, time);
        if (time % 20L == 0L)
            player.serverLevel().playSound(null, cyclone.center.x, cyclone.center.y, cyclone.center.z,
                    SoundEvents.BREEZE_WHIRL, SoundSource.PLAYERS, 1.2F, 0.8F);
        if (--cyclone.remainingTicks > 0) return true;
        launchCycloneTargets(player, cyclone);
        com.jayptucker.heroesevolved.energy.StaminaDrain.stop(player, "flight_cyclone");
        ACTIVE_CYCLONES.remove(player.getUUID());
        syncTempest(player, cyclone, true);
        player.setData(ModDataAttachments.PLAYER_FLIGHT.get(),
                player.getData(ModDataAttachments.PLAYER_FLIGHT.get()).withVisualPoseActive(false));
        FlightVisualSyncService.syncToTrackingPlayers(player);
        // This tick belongs to the finale; normal flight resumes on the next.
        return true;
    }

    /** The laps have whipped up enough wind: the funnel forms, and its pull and its time begin. */
    private static void form(ServerPlayer player, CycloneState cyclone) {
        cyclone.formedAt = cyclone.age;
        syncTempest(player, cyclone, false);
        Vec3 o = cyclone.center;
        player.serverLevel().playSound(null, o.x, o.y, o.z, SoundEvents.ELYTRA_FLYING, SoundSource.PLAYERS, 1.4F, 0.6F);
        player.serverLevel().playSound(null, o.x, o.y, o.z, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 1.3F, 0.55F);
        com.jayptucker.heroesevolved.network.CameraShakePayload.sendAround(player.serverLevel(), o, 24, 0.3F, 18);
    }

    /** A lap ran into something before the funnel formed: the wind breaks up and the Tempest is over. */
    private static void breakUp(ServerPlayer player, CycloneState cyclone) {
        com.jayptucker.heroesevolved.energy.StaminaDrain.stop(player, "flight_cyclone");
        ACTIVE_CYCLONES.remove(player.getUUID());
        syncTempest(player, cyclone, true);
        setPlayerVelocity(player, player.getDeltaMovement().scale(0.2D));
        player.setData(ModDataAttachments.PLAYER_FLIGHT.get(),
                player.getData(ModDataAttachments.PLAYER_FLIGHT.get()).withVisualPoseActive(false));
        FlightVisualSyncService.syncToTrackingPlayers(player);
        Vec3 at = player.position();
        player.serverLevel().playSound(null, at.x, at.y, at.z, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 0.9F, 1.3F);
        player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.heroesevolved.tempest_broke")
                .withStyle(net.minecraft.ChatFormatting.GOLD), true);
    }

    private static boolean cycloneTarget(ServerPlayer player, Entity target, CycloneState cyclone, double radius) {
        if (!(target instanceof net.minecraft.world.entity.LivingEntity living)
                || !FlightSkillService.hostile(player, living)) return false;
        Vec3 center = cyclone.center;
        Vec3 delta = target.position().subtract(center);
        return (cyclone.caught.contains(target.getUUID()) || delta.horizontalDistanceSqr() <= radius * radius)
                && com.jayptucker.heroesevolved.speed.TornadoWind.exposed(player, center, target);
    }

    /**
     * Tells everyone near enough what the Tempest is doing: where it stands, how long the flyer has been lapping to
     * form it, and how long ago its funnel formed (-1 until it has).
     */
    private static void syncTempest(ServerPlayer player, CycloneState cyclone, boolean ended) {
        if (cyclone == null) return;
        com.jayptucker.heroesevolved.network.SpeedCyclonePayload.sendTempest(player.serverLevel(), player, cyclone.center,
                HeroesEvolvedConfig.COMMON.flightCycloneRadius.get().floatValue(), cyclone.age,
                cyclone.formedAt < 0 ? -1 : cyclone.age - cyclone.formedAt, ended, cyclone.orbiting ? cyclone.formTicks : -1);
    }

    /**
     * The ground under {@code at}: the top of the first solid block (or water) found from {@code up} blocks above
     * to {@code down} below, or null if there is none.
     */
    public static Vec3 ground(ServerLevel level, Vec3 at, int up, int down) {
        BlockPos.MutableBlockPos pos = BlockPos.containing(at.x, at.y + up, at.z).mutable();
        if (!level.hasChunkAt(pos)) return null;
        for (int i = 0; i <= up + down; i++, pos.move(net.minecraft.core.Direction.DOWN)) {
            if (pos.getY() <= level.getMinBuildHeight()) return null;
            BlockPos below = pos.below();
            boolean floor = !level.getBlockState(below).getCollisionShape(level, below).isEmpty() || !level.getFluidState(below).isEmpty();
            boolean open = level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && level.getFluidState(pos).isEmpty();
            if (floor && open) return new Vec3(at.x, pos.getY(), at.z);
        }
        return null;
    }

    private static void launchCycloneTargets(ServerPlayer player, CycloneState cyclone) {
        double radius = HeroesEvolvedConfig.COMMON.flightCycloneRadius.get();
        double speed = Math.min(3.2D, HeroesEvolvedConfig.COMMON.flightCycloneLaunchSpeed.get() * cyclone.strength);
        for (Entity target : player.serverLevel().getEntities(player,
                new AABB(cyclone.center, cyclone.center).inflate(Math.max(radius, TEMPEST_PULL), 30, Math.max(radius, TEMPEST_PULL)),
                entity -> cycloneTarget(player, entity, cyclone, radius))) {
            Vec3 offset = target.position().subtract(cyclone.center).multiply(1, 0, 1);
            Vec3 outward = offset.lengthSqr() < 0.001D ? horizontalLookDirection(player) : offset.normalize();
            target.hurt(player.damageSources().playerAttack(player), (float) (6.0D * cyclone.strength));
            pushEntity(target, outward.scale(speed).add(0, 0.8D, 0));
        }
        Vec3 center = cyclone.center.add(0, .12, 0);
        SetPiecePayload.send(player.serverLevel(), Piece.FLIGHT_IMPACT, center, center.add(0, 1, 0), (float) radius, null);
        player.serverLevel().playSound(null, cyclone.center.x, cyclone.center.y, cyclone.center.z,
                SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 1.5F, 0.7F);
        com.jayptucker.heroesevolved.network.CameraShakePayload.sendAround(player.serverLevel(),
                cyclone.center, radius * 3, 0.7F, 10);
        setPlayerVelocity(player, player.getDeltaMovement().scale(0.3D));
    }

    private static void pushEntity(Entity entity, Vec3 velocity) {
        entity.setDeltaMovement(velocity);
        if (entity instanceof ServerPlayer player)
            player.connection.send(new ClientboundSetEntityMotionPacket(player));
        else entity.hurtMarked = true;
    }

    private static Vec3 horizontalLookDirection(ServerPlayer player) {
        Vec3 horizontalLook = player.getLookAngle()
                .multiply(1.0D, 0.0D, 1.0D);

        if (horizontalLook.lengthSqr() < 0.0001D) {
            return Vec3.directionFromRotation(0.0F, player.getYRot());
        }

        return horizontalLook.normalize();
    }

    private static void applyLaunchAscentVelocity(ServerPlayer player) {
        Vec3 lookDirection = player.getLookAngle();
        Vec3 horizontalDirection = new Vec3(
                lookDirection.x,
                0.0D,
                lookDirection.z
        ).normalize();

        // Looking straight up or down has no horizontal direction.
        if (horizontalDirection.lengthSqr() < 0.001D) {
            horizontalDirection = new Vec3(0.0D, 0.0D, 1.0D);
        }

        double ascentSpeedPerTick = HeroesEvolvedConfig.COMMON
                .flightAscentSpeed
                .get();

        Vec3 launchVelocity = horizontalDirection
                .scale(Math.cos(LAUNCH_ANGLE_RADIANS) * ascentSpeedPerTick)
                .add(0.0D,
                        Math.sin(LAUNCH_ANGLE_RADIANS) * ascentSpeedPerTick,
                        0.0D
                );

        setPlayerVelocity(player, launchVelocity);
    }

    private static void applyForwardLaunchVelocity(ServerPlayer player) {
        Vec3 lookDirection = player.getLookAngle().normalize();

        double forwardSpeed = HeroesEvolvedConfig.COMMON
                .flightForwardSpeed
                .get();

        // The second burst follows the player's current look direction.
        Vec3 forwardVelocity = lookDirection.scale(forwardSpeed);

        setPlayerVelocity(player, forwardVelocity.scale(
                Math.min(3.6D, forwardVelocity.length()) / Math.max(0.001D, forwardVelocity.length())));
        player.resetFallDistance();
        FlightDynamicsService.beginBurst(player, 12);

        spawnForwardShockwave(player, lookDirection);
    }

    static void setPlayerVelocity(
            ServerPlayer player,
            Vec3 velocity
    ) {
        boolean changed = player.getDeltaMovement().distanceToSqr(velocity) > 0.0001D;
        player.setDeltaMovement(velocity);
        // Moving impulses need continual synchronization; idle wind-ups only need a heartbeat.
        if (!changed && velocity.lengthSqr() <= 0.0001D && player.tickCount % 4 != 0) return;
        // Vanilla's motion packet clamps each axis to 3.9 blocks a tick; the top cruise speed is faster than that.
        if (Math.max(Math.abs(velocity.x), Math.max(Math.abs(velocity.y), Math.abs(velocity.z))) > MOTION_PACKET_LIMIT)
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
                    new com.jayptucker.heroesevolved.network.SkyburstMotionPayload(velocity));
        else player.connection.send(new ClientboundSetEntityMotionPacket(player));
    }

    /** The most a vanilla motion packet carries on one axis, in blocks a tick. */
    private static final double MOTION_PACKET_LIMIT = 3.85D;

    private static boolean grantFlightPermission(ServerPlayer player) {
        if (player.mayFly()) {
            return false;
        }

        AttributeInstance flightAttribute = player.getAttribute(
                NeoForgeMod.CREATIVE_FLIGHT
        );

        if (flightAttribute == null) {
            throw new IllegalStateException(
                    "Player is missing the creative flight attribute."
            );
        }

        if (flightAttribute.getModifier(
                FLIGHT_PERMISSION_MODIFIER_ID
        ) == null) {
            flightAttribute.addTransientModifier(
                    FLIGHT_PERMISSION_MODIFIER
            );
        }

        return true;
    }

    private static void endSession(
            ServerPlayer player,
            boolean applySafeLanding
    ) {
        CRUISING.remove(player.getUUID());
        PlayerFlightData flightData = player.getData(
                ModDataAttachments.PLAYER_FLIGHT.get()
        );

        if (flightData.grantedMayfly()) {
            removeFlightPermission(player);

            player.getAbilities().flying = false;
            player.onUpdateAbilities();
        }

        player.setData(
                ModDataAttachments.PLAYER_FLIGHT.get(),
                PlayerFlightData.empty()
        );
        syncTempest(player, ACTIVE_CYCLONES.remove(player.getUUID()), true);
        com.jayptucker.heroesevolved.energy.StaminaDrain.stop(player, "flight_cyclone");
        FlightDynamicsService.forget(player);
        player.resetFallDistance();

        FlightVisualSyncService.syncToTrackingPlayers(player);

        if (applySafeLanding) {
            player.addEffect(new MobEffectInstance(
                    MobEffects.SLOW_FALLING,
                    HeroesEvolvedConfig.COMMON
                            .flightSafeLandingSeconds
                            .get() * 20,
                    0
            ));
        }
    }

    private static void removeFlightPermission(ServerPlayer player) {
        AttributeInstance flightAttribute = player.getAttribute(
                NeoForgeMod.CREATIVE_FLIGHT
        );

        if (flightAttribute != null) {
            flightAttribute.removeModifier(
                    FLIGHT_PERMISSION_MODIFIER_ID
            );
        }
    }

    private static void spawnForwardShockwave(
            ServerPlayer player,
            Vec3 direction
    ) {
        Vec3 center = FlightVisualGeometry.bodyCenter(player.position());
        showRelease(player.serverLevel(), center, direction, 2.1F);
    }

    public static void showRelease(ServerLevel level, Vec3 center, Vec3 direction, float strength) {
        SetPiecePayload.send(level, Piece.FLIGHT_RELEASE, center, center.add(direction), strength, null);
    }

    private static final class CycloneState {
        Vec3 center;
        double angleRadians;
        int remainingTicks;
        int ascentTicksRemaining;
        int windupTicks;
        /** Ticks since it touched down (its funnel rises with this), and what its wind has caught. */
        int age;
        /** The flyer has started circling (the ideal point round the funnel is now theirs to follow). */
        boolean orbiting;
        int orbitTicks;
        /** Ticks of laps toward forming the funnel, and the age it formed at (-1 until it has). */
        int formTicks, formedAt = -1;
        final java.util.Set<UUID> caught = new java.util.HashSet<>();
        final double strength;
        CycloneState(Vec3 center, double angleRadians, int remainingTicks,
                int ascentTicksRemaining, int windupTicks, double strength) {
            this.center = center;
            this.angleRadians = angleRadians;
            this.remainingTicks = remainingTicks;
            this.ascentTicksRemaining = ascentTicksRemaining;
            this.windupTicks = windupTicks;
            this.strength = strength;
        }
    }
}
