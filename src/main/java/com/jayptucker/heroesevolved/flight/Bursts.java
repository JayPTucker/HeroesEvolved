package com.jayptucker.heroesevolved.flight;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Skyburst. The kick itself is {@link FlightDynamicsService}'s; here is everything else the key does with speed they've already got. */
final class Bursts {
    /** Afterburner: how long after a kick another one's free. */
    static final int AGAIN = 26;
    private static final Map<UUID, Long> KICKED = new HashMap<>();
    private Bursts() {}

    static boolean press(ServerPlayer p, Press how) {
        return switch (how) {
            case AIR -> { Casts.start(new Turn(p)); yield true; }
            case SPRINT -> { Casts.start(new Pass(p)); yield true; }
            case SNEAK -> brake(p);
            case DODGE -> behind(p);
            default -> { FlightDynamicsService.pressSkyburst(p); yield FlightDynamicsService.isCharging(p); }
        };
    }
    /** A kick has gone off. */
    static void kicked(ServerPlayer p, double charge, Vec3 from, Vec3 way) {
        Height.give(p, FlightGeometry.KICK * (1 + charge));
        if (FlightMoves.has(p, FlightNodes.AFTERBURNER)) KICKED.put(p.getUUID(), Reserve.now(p));
        if (FlightMoves.has(p, FlightNodes.WHIPCRACK)) whip(p, from, way);
    }
    /** Afterburner: the second one, any way they like. */
    static boolean again(ServerPlayer p) {
        Long at = KICKED.remove(p.getUUID());
        if (at == null || Reserve.now(p) - at > AGAIN || !FlightMoves.has(p, FlightNodes.AFTERBURNER) || !FlightDynamicsService.isBursting(p)) return false;
        FlightDynamicsService.kick(p);
        KICKED.remove(p.getUUID());
        return true;
    }
    /** Whipcrack: the air they were dragging, out behind them. */
    private static void whip(ServerPlayer p, Vec3 from, Vec3 way) {
        Vec3 back = way.scale(-1), at = from.add(0, .9, 0);
        double blow = Height.blow(p) * .6;
        for (LivingEntity t : FlightMoves.foes(p, at.add(back.scale(4)), 5)) {
            Vec3 off = Casts.centre(t).subtract(at);
            if (off.lengthSqr() > 1 && off.normalize().dot(back) < .5) continue;
            FlightMoves.strike(p, t, blow, back.multiply(1, .2, 1).scale(1.2).add(0, .35, 0));
        }
        FlightMoves.show(p, Piece.FLIGHT_SHOVE, at, at.add(back.scale(8)), 2, null);
        FlightMoves.sound(p, from, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1, .9F);
    }

    /** In a dive: all of it, the way they're looking now. */
    static final class Turn extends FlightMoves.Body {
        final Vec3 way = p.getLookAngle();
        final double speed = Math.clamp(Height.speed(p) * 1.15, 1.8, 3.6);
        Turn(ServerPlayer p) {
            super(p);
            Vec3 at = FlightMoves.centre(p);
            FlightMoves.show(p, Piece.FLIGHT_SHOVE, at, at.add(Height.heading(p).scale(5)), 1.4, null);
            FlightMoves.pose(p, ArmPose.FLIGHT_PULL, 12);
            FlightMoves.sound(p, at, com.jayptucker.heroesevolved.sounds.ModSounds.FLIGHT_BOOST.get(), .9F, 1.3F);
            Height.lift(p, Math.max(0, way.y) * speed * 11);
        }
        @Override protected boolean tick() {
            Vec3 at = p.position(), v = way.scale(speed);
            FlightMoves.ram(p, at, at.add(v), struck);
            return go(v) && age < 11;
        }
    }

    /** A low pass: everyone they go by is turned right round. */
    static final class Pass extends FlightMoves.Body {
        final Vec3 way = FlightMoves.forward(p);
        final double speed = Math.clamp(Height.speed(p) * 1.2, 1.5, 2.4);
        Pass(ServerPlayer p) {
            super(p);
            FlightMoves.pose(p, ArmPose.FLIGHT_BRACE, FlightGeometry.PASS + 2);
            FlightMoves.sound(p, p.position(), com.jayptucker.heroesevolved.sounds.ModSounds.FLIGHT_BOOST.get(), 1, 1.1F);
        }
        @Override boolean lands() { return true; }
        @Override protected boolean tick() {
            Vec3 at = p.position();
            double up = FlightMoves.above(p, 6), y = up > 1.2 && up < 6 ? -Math.min(.5, up - 1) : up < .5 ? .15 : 0;
            Vec3 v = way.scale(speed).add(0, y, 0);
            for (LivingEntity t : FlightMoves.foes(p, at.add(v.scale(.5)).add(0, .9, 0), FlightGeometry.PASS_WIDE)) {
                if (!struck.add(t.getUUID())) continue;
                spin(p, t);
                FlightNodes.passed(p, t, 3);
            }
            return go(v) && age < FlightGeometry.PASS;
        }
    }
    static void spin(ServerPlayer p, LivingEntity t) {
        FlightMoves.strike(p, t, FlightMoves.damage(p, 2), null);
        if (Casts.boss(t)) return;
        float yaw = t.getYRot() + 180;
        if (t instanceof ServerPlayer q) q.connection.teleport(q.getX(), q.getY(), q.getZ(), yaw, q.getXRot());
        else { t.setYRot(yaw); t.setYHeadRot(yaw); t.setYBodyRot(yaw); }
        if (t instanceof Mob mob) { mob.setTarget(null); mob.getNavigation().stop(); }
        t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 24, 5, false, false));
        FlightMoves.show(p, Piece.FLIGHT_GUST, t.position().add(0, .9, 0), t.position().add(0, 1.9, 0), 1, t);
    }

    /** They stop. What they were dragging doesn't. */
    private static boolean brake(ServerPlayer p) {
        Vec3 way = Height.speed(p) > .3 ? Height.heading(p) : p.getLookAngle();
        double blow = Height.blow(p) * .7;
        boolean moving = Height.fallen(p) > 0;
        FlightService.setPlayerVelocity(p, Vec3.ZERO);
        Casts.start(new Stop(p));
        Casts.start(new Shove(p, FlightMoves.centre(p), way, blow));
        if (moving) Height.spend(p);
        FlightMoves.pose(p, ArmPose.FLIGHT_BRAKE, 14);
        FlightMoves.sound(p, p.position(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1.1F, .8F);
        return true;
    }
    private static final class Stop extends FlightMoves.Body {
        Stop(ServerPlayer p) { super(p); }
        @Override protected boolean tick() { FlightService.setPlayerVelocity(p, Vec3.ZERO); return age < 6; }
    }
    /** The air that didn't stop: it goes on, and flattens whoever's there. */
    static final class Shove extends FlightMoves.Wind {
        final Vec3 from, way; final double blow; final java.util.Set<UUID> struck = new java.util.HashSet<>();
        Shove(ServerPlayer p, Vec3 from, Vec3 way, double blow) {
            super(p); this.from = from; this.way = way; this.blow = blow;
            FlightMoves.show(p, Piece.FLIGHT_SHOVE, from, from.add(way.scale(FlightGeometry.BRAKE)), FlightGeometry.BRAKE_WIDE, null);
        }
        @Override protected boolean tick() {
            Vec3 at = from.add(way.scale(FlightGeometry.BRAKE * age / FlightGeometry.BRAKE_TICKS));
            if (!StyleHits.exposed(p, from, at)) return false;
            for (LivingEntity t : FlightMoves.foes(p, at, FlightGeometry.BRAKE_WIDE)) {
                if (!struck.add(t.getUUID())) continue;
                FlightMoves.strike(p, t, blow, way.multiply(1, 0, 1).scale(.9).add(0, .12, 0));
                flatten(t, 30);
            }
            return age < FlightGeometry.BRAKE_TICKS;
        }
    }
    static void flatten(LivingEntity t, int ticks) { if (!Casts.boss(t)) t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 4, false, false)); }

    /** Behind them before they've finished swinging. */
    private static boolean behind(ServerPlayer p) {
        LivingEntity t = FlightMoves.attacker(p, 8);
        if (t == null) return false;
        Vec3 from = p.position(), facing = Vec3.directionFromRotation(0, t.getYRot());
        Vec3 want = t.position().subtract(facing.scale(1.2 + t.getBbWidth())).add(0, .3, 0);
        // Round the side of them, if there's a wall behind.
        if (!p.level().noCollision(p, p.getBoundingBox().move(want.subtract(from)))) want = t.position().add(StyleHits.right(facing).scale(1.2 + t.getBbWidth())).add(0, .3, 0);
        if (!p.level().noCollision(p, p.getBoundingBox().move(want.subtract(from)))) want = SpeedService.swept(p, t.position().subtract(from).scale(.8));
        if (!FlightService.hasActiveSession(p)) FlightService.startFlightSession(p, 0);
        StyleHits.blink(p, want);
        p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Casts.centre(t));
        Height.atLeast(p, 6);
        FlightMoves.show(p, Piece.FLIGHT_BOOM, from.add(0, .9, 0), want.add(0, .9, 0), .9, null);
        FlightMoves.pose(p, ArmPose.FLIGHT_PULL, 8);
        FlightMoves.sound(p, want, SoundEvents.BREEZE_JUMP, 1, 1.6F);
        return true;
    }
    static void forget(ServerPlayer p) { KICKED.remove(p.getUUID()); }
    static void clear() { KICKED.clear(); }
}
