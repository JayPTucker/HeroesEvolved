package com.jayptucker.heroesevolved.speed;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.speed.SpeedMoves.Move;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Accelerate, six ways: the run on and off, a second's wind-up on the spot, a kick off the air, a swerve, quiet feet, and gone. */
final class Runs {
    private Runs() {}
    private static final Set<UUID> HUSHED = new HashSet<>();
    /** Who's kicked off the air since they last stood on something. */
    private static final Set<UUID> KICKED = new HashSet<>();
    private static final Map<UUID, Long> TAPPED = new HashMap<>();

    static boolean hushed(ServerPlayer p) { return HUSHED.contains(p.getUUID()); }
    static boolean winding(ServerPlayer p) { Winding w = Casts.running(p, Winding.class); return w != null && w.age >= Press.HOLD; }
    static boolean kicked(ServerPlayer p) { return KICKED.contains(p.getUUID()); }
    static void tick(ServerPlayer p) { if (p.onGround() || p.isInWater()) KICKED.remove(p.getUUID()); }
    static void forget(ServerPlayer p) { HUSHED.remove(p.getUUID()); KICKED.remove(p.getUUID()); TAPPED.remove(p.getUUID()); }
    static void clear() { HUSHED.clear(); KICKED.clear(); TAPPED.clear(); }
    /** The run's over: so are the quiet feet. */
    static void stopped(ServerPlayer p) { HUSHED.remove(p.getUUID()); }

    static boolean press(ServerPlayer p, Press how) {
        if (how != Press.SNEAK && HUSHED.remove(p.getUUID()) && how == Press.TAP) { loud(p); return true; }
        return switch (how) {
            case AIR -> kick(p);
            case SPRINT -> SpeedService.active(p) ? swerve(p) : on(p);
            case SNEAK -> hush(p);
            case DODGE -> gone(p);
            default -> tap(p);
        };
    }
    private static boolean on(ServerPlayer p) { SpeedService.begin(p); fuse(p); return true; }
    private static boolean tap(ServerPlayer p) {
        boolean was = SpeedService.active(p);
        if (fuse(p)) return true;
        if (was) {
            // Slowing up's still stopping, if there's anybody behind them. It just isn't much of a stop.
            Wake w = Wake.has(p);
            if (w != null && !w.in.isEmpty() && w.pace > WakeGeometry.JOG && Stops.go(p, w, w.way, w.pace * .7, .5, 14, false) > 0) SpeedMoves.pose(p, ArmPose.SPEED_SKID_STOP, 12);
            SpeedService.stop(p);
        } else SpeedService.begin(p);
        if (p.onGround()) Casts.start(new Winding(p));
        return true;
    }
    /** Short Fuse: the second of two quick presses, and they're flat out from nothing. */
    private static boolean fuse(ServerPlayer p) {
        long now = Wake.now(p), was = TAPPED.getOrDefault(p.getUUID(), -100L);
        TAPPED.put(p.getUUID(), now);
        if (!SpeedMoves.has(p, SpeedSkills.SHORT_FUSE) || now - was > 9) return false;
        TAPPED.remove(p.getUUID());
        Casts.stop(p, Winding.class);
        off(p, 1);
        SpeedService.flat(p, 60);
        SpeedMoves.say(p, "speed.heroesevolved.short_fuse");
        return true;
    }
    private static void loud(ServerPlayer p) { SpeedMoves.say(p, "speed.heroesevolved.loud"); SpeedMoves.sound(p, p.position(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), .4F, 1.6F); }

    /** Down on their toes, going nowhere, faster and faster. */
    private static final class Winding extends SpeedMoves.Hands {
        final Vec3 at;
        Winding(ServerPlayer p) { super(p); at = p.position(); }
        @Override protected boolean tick() {
            boolean on = held(Move.RUN);
            if (age < Press.HOLD) return on;
            int wound = age - Press.HOLD;
            if (wound == 0) {
                if (p.position().distanceToSqr(at) > .6) return false;
                SpeedService.begin(p);
                SpeedMoves.pose(p, ArmPose.SPEED_WIND, WakeGeometry.WINDS + 6);
                Sparks.SPARKS.sync(p, true);
            }
            StyleMotion.push(p, new Vec3(0, Math.min(0, p.getDeltaMovement().y), 0));
            if (wound % 4 == 0) {
                SpeedMoves.show(p, Piece.WAKE_WINDS, p.position(), p.position().add(SpeedMoves.forward(p)), .3 + wound / (double) WakeGeometry.WINDS, p);
                SpeedMoves.sound(p, p.position(), SoundEvents.WOOL_STEP, .7F, .9F + wound * .05F);
            }
            if (on && wound < WakeGeometry.WINDS) return true;
            off(p, Math.max(.3, wound / (double) WakeGeometry.WINDS));
            return false;
        }
    }
    /** Out of the blocks, with {@code share} of everything they've got. */
    static void off(ServerPlayer p, double share) {
        SpeedService.begin(p);
        SpeedService.atLeastMomentum(p, (int) (100 * share));
        Vec3 way = SpeedMoves.forward(p), from = p.position(), to = SpeedMoves.ground(p, SpeedService.swept(p, way.scale(3 + 6 * share)));
        SpeedMoves.dash(p, to, .6 + 1.4 * share);
        p.setSprinting(true);
        StyleMotion.push(p, way.scale(.8 + 1.2 * share));
        Wake w = Wake.of(p);
        for (var t : SpeedMoves.along(p, from, to, WakeGeometry.WIDE)) if (!Wake.carries(p, t) && !Wake.heavy(t)) { StyleHits.hurt(p, t, WakeGeometry.BRUSH); w.seize(t, false); }
        SpeedMoves.pose(p, ArmPose.SPEED_OFF, 12);
        SpeedMoves.show(p, Piece.WAKE_OFF, from, from.add(way), .6 + share, null);
        SpeedMoves.sound(p, from, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, .5F + .5F * (float) share, 1.4F);
        SpeedMoves.sound(p, from, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1, .9F);
    }
    /** Off nothing at all, whichever way they look. */
    private static boolean kick(ServerPlayer p) {
        Vec3 look = p.getLookAngle(), from = p.position(), to = SpeedService.swept(p, look.scale(WakeGeometry.KICK));
        if (to.distanceToSqr(from) < 1) return false;
        SpeedService.begin(p);
        KICKED.add(p.getUUID());
        SpeedMoves.dash(p, to, 1.4);
        StyleMotion.push(p, look.scale(.7).add(0, .15, 0));
        StyleMotion.cushion(p, 80);
        SpeedMoves.pose(p, ArmPose.SPEED_KICK_OFF, 12);
        SpeedMoves.show(p, Piece.WAKE_OFF, from, from.add(look), .5, null);
        SpeedMoves.sound(p, from, SoundEvents.BREEZE_JUMP, .9F, 1.4F);
        return true;
    }
    /** Six blocks to the side they're leaning, at the same pace, and everything behind them swings out the other way. */
    private static boolean swerve(ServerPlayer p) {
        Wake w = Wake.of(p);
        double side = Stops.Turning.side(p);
        Vec3 way = w.way, across = StyleHits.right(way).scale(side), from = p.position();
        Vec3 to = SpeedMoves.ground(p, SpeedService.swept(p, across.scale(WakeGeometry.SWERVE).add(way.scale(2))));
        if (to.distanceToSqr(from) < 4) return false;
        double pace = w.pace;
        SpeedMoves.dash(p, to, pace);
        StyleMotion.push(p, way.scale(Math.clamp(pace * .6, .4, 1.5)));
        w.way = way;
        SpeedMoves.pose(p, side > 0 ? ArmPose.SPEED_SWERVE_RIGHT : ArmPose.SPEED_SWERVE_LEFT, 12);
        SpeedMoves.sound(p, from, SoundEvents.PLAYER_ATTACK_SWEEP, .8F, 1.2F);
        return true;
    }
    /** On the balls of their feet: half the pace, and nobody'd know. */
    private static boolean hush(ServerPlayer p) {
        SpeedService.begin(p);
        if (!HUSHED.add(p.getUUID())) { HUSHED.remove(p.getUUID()); loud(p); return true; }
        Wake.of(p).ease();
        Sparks.SPARKS.sync(p, true);
        SpeedMoves.pose(p, ArmPose.SPEED_HUSH, 14);
        SpeedMoves.say(p, "speed.heroesevolved.hushed");
        return true;
    }
    private static boolean gone(ServerPlayer p) {
        Vec3 from = p.position(), to = SpeedMoves.ground(p, SpeedService.swept(p, SpeedMoves.forward(p).scale(WakeGeometry.GONE)));
        if (to.distanceToSqr(from) < 1) return false;
        SpeedService.begin(p);
        SpeedMoves.dash(p, to, 1.5);
        for (Mob m : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(16), m -> m.getTarget() == p && !Casts.boss(m))) m.setTarget(null);
        SpeedMoves.pose(p, ArmPose.SPEED_GONE, 10);
        SpeedMoves.sound(p, from, SoundEvents.PLAYER_ATTACK_SWEEP, .6F, 1.9F);
        return true;
    }
}
