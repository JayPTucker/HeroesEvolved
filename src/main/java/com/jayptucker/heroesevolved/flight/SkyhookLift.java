package com.jayptucker.heroesevolved.flight;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.entity.EntityCarryService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.FlightVisualSyncService;
import com.jayptucker.heroesevolved.speed.SpeedService;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Skyhook on a foe (Trello, November 2026). The flyer carries it straight up, fast, to
 * {@link FlightVisualGeometry#SKYHOOK_LIFT_HEIGHT} blocks above where it was caught (or as high as the sky over it
 * allows). There they spin round with it and let go in a random direction, so the fall kills most mobs.
 * <ul>
 *   <li>Friends are never lifted: they stay in your arms to be carried to safety.</li>
 *   <li>A second press throws the foe early along your aim.</li>
 *   <li>Any other maneuver, losing the load or being stopped ends the lift and leaves the load in your arms.</li>
 * </ul>
 * The drawing turns the flyer (and the load with them) by {@link FlightVisualGeometry#skyhookSpin}, which ends facing
 * the throw's direction on the tick this class lets go.
 */
public final class SkyhookLift {
    /** The climb's top speed in blocks a tick, reached in about seven ticks. */
    public static final double RISE_SPEED = 2.8;
    private static final int MAX_RISE_TICKS = 60;
    private static final double THROW_SPEED = 1.5;
    private static final Map<UUID, Lift> LIFTS = new HashMap<>();

    private SkyhookLift() {}

    public static boolean isLifting(ServerPlayer player) { return LIFTS.containsKey(player.getUUID()); }

    public static boolean isSpinning(ServerPlayer player) {
        Lift lift = LIFTS.get(player.getUUID());
        return lift != null && lift.spinAge >= 0;
    }

    /** Which of {@link FlightVisualGeometry#SKYHOOK_DIRECTIONS} the throw leaves along, or -1 before the spin. */
    public static int throwIndex(ServerPlayer player) {
        Lift lift = LIFTS.get(player.getUUID());
        return lift == null || lift.spinAge < 0 ? -1 : lift.direction;
    }

    /** Begins the climb with a foe already in the flyer's arms (Skyhook's catch). */
    public static void start(ServerPlayer player, LivingEntity foe) {
        if (!FlightService.hasActiveSession(player)) FlightService.startFlightSession(player, 0);
        FlightDynamicsService.endBurst(player);
        LIFTS.put(player.getUUID(), new Lift(player.serverLevel(), foe,
                player.getY() + FlightVisualGeometry.SKYHOOK_LIFT_HEIGHT));
        player.resetFallDistance();
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.BREEZE_JUMP,
                SoundSource.PLAYERS, 1, .7F);
        player.serverLevel().playSound(null, player.blockPosition(), com.jayptucker.heroesevolved.sounds.ModSounds.FLIGHT_LAUNCH.get(),
                SoundSource.PLAYERS, .9F, 1.1F);
        FlightVisualSyncService.syncToTrackingPlayers(player);
    }

    /** Run after the other Flight ticks, so the lift has the last word on this tick's movement. */
    public static void tick(ServerPlayer player) {
        Lift lift = LIFTS.get(player.getUUID());
        if (lift == null) return;
        if (lift.level != player.serverLevel() || EntityCarryService.carrierOf(lift.cargo) != player
                || !PowerRules.canAct(player) || PowerRules.immobilized(player) || !FlightService.hasActiveSession(player)
                || FlightDynamicsService.isCharging(player) || FlightDynamicsService.isBursting(player)
                || DiveBombService.isDiving(player) || FlightService.isCycloneActive(player)
                || FlightSkillService.isRolling(player) || FlightSkillService.isChanneling(player)) {
            end(player);
            return;
        }
        player.resetFallDistance();
        lift.age++;
        if (lift.spinAge < 0) {
            double left = lift.top - player.getY();
            Vec3 wanted = new Vec3(0, Math.min(Math.min(RISE_SPEED, .9 + lift.age * .3), Math.max(0, left)), 0);
            Vec3 moved = wanted.y < .05 ? Vec3.ZERO : SpeedService.swept(player, wanted,
                    point -> EntityCarryService.canTravelTo(player, point)).subtract(player.position());
            // At the top, under a ceiling or out of time: spin there.
            if (left < .05 || moved.y < wanted.y * .5 || lift.age >= MAX_RISE_TICKS) beginSpin(player, lift);
            else push(player, moved);
            return;
        }
        push(player, Vec3.ZERO);
        if (++lift.spinAge >= FlightVisualGeometry.SKYHOOK_SPIN_TICKS) release(player, lift);
    }

    private static void beginSpin(ServerPlayer player, Lift lift) {
        lift.spinAge = 0;
        lift.direction = player.getRandom().nextInt(FlightVisualGeometry.SKYHOOK_DIRECTIONS);
        push(player, Vec3.ZERO);
        ArmPosePayload.show(player, ArmPose.FLIGHT_LIFT, FlightVisualGeometry.SKYHOOK_SPIN_TICKS);
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.BREEZE_WHIRL,
                SoundSource.PLAYERS, 1, 1.2F);
        FlightVisualSyncService.syncToTrackingPlayers(player);
    }

    /** Lets go along the rolled direction, from the side the spin left the load on. */
    private static void release(ServerPlayer player, Lift lift) {
        LIFTS.remove(player.getUUID());
        Vec3 out = FlightVisualGeometry.skyhookThrow(lift.direction);
        double momentum = FlightDynamicsService.consumeMomentum(player);
        Entity thrown = EntityCarryService.hurl(player, out.scale(THROW_SPEED + momentum * .012).add(0, .3, 0));
        if (thrown != null) {
            if (!(thrown instanceof ServerPlayer)) {
                Vec3 side = player.position().add(out.scale(player.getBbWidth() * .5 + thrown.getBbWidth() * .5 + .5))
                        .add(0, player.getBbHeight() * .5, 0);
                if (player.serverLevel().noCollision(thrown, thrown.getBoundingBox().move(side.subtract(thrown.position()))))
                    thrown.moveTo(side.x, side.y, side.z, thrown.getYRot(), thrown.getXRot());
            }
            // The fall is the flyer's doing: its kill gives experience and a player's drops.
            if (thrown instanceof LivingEntity living) living.setLastHurtByPlayer(player);
            FlightService.showRelease(player.serverLevel(), thrown.getBoundingBox().getCenter(), out,
                    (float) (1.4 + momentum * .01));
        }
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP,
                SoundSource.PLAYERS, 1, .55F);
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.WIND_CHARGE_BURST.value(),
                SoundSource.PLAYERS, .8F, 1.3F);
        ArmPosePayload.show(player, ArmPose.FLIGHT_CAST, 8);
        FlightVisualSyncService.syncToTrackingPlayers(player);
    }

    /** Ends the lift and leaves whatever is held in the flyer's arms. */
    public static void end(ServerPlayer player) {
        if (LIFTS.remove(player.getUUID()) == null) return;
        push(player, Vec3.ZERO);
        FlightVisualSyncService.syncToTrackingPlayers(player);
    }

    public static void forget(ServerPlayer player) { LIFTS.remove(player.getUUID()); }

    public static void clear() { LIFTS.clear(); }

    private static void push(ServerPlayer player, Vec3 velocity) {
        boolean changed = player.getDeltaMovement().distanceToSqr(velocity) > .0001;
        player.setDeltaMovement(velocity);
        if (changed || velocity.lengthSqr() > .0001 || player.tickCount % 4 == 0)
            player.connection.send(new ClientboundSetEntityMotionPacket(player));
    }

    private static final class Lift {
        final ServerLevel level;
        final Entity cargo;
        final double top;
        int age;
        int spinAge = -1;
        int direction;

        Lift(ServerLevel level, Entity cargo, double top) {
            this.level = level;
            this.cargo = cargo;
            this.top = top;
        }
    }
}
