package com.jayptucker.heroesevolved.redshift;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.PowerBalance;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.energy.StaminaDrain;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Shots;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.redshift.RedshiftGeometry.*;
import static com.jayptucker.heroesevolved.redshift.RedshiftService.*;

/**
 * Bow Shock: the light squeezed up ahead of a runner, let go of. They stop short and it goes on without them, throwing
 * foes and turning shots; held, it is carried ahead as they run; from the air it is pushed down and bursts where they
 * land; at a sprint it is thrown ahead and they run on behind it; crouched it is left standing; after a dodge it goes off
 * in the attacker's face. It is as wide as they have run straight.
 */
final class BowShock {
    private static final double HIT = 4.6;

    private BowShock() {}

    static boolean press(ServerPlayer p, Press how) {
        switch (how) {
            case AIR -> Casts.start(new Slam(p));
            case SNEAK -> Casts.start(new Stand(p));
            case DODGE -> face(p);
            default -> Casts.start(new Push(p, how == Press.SPRINT));
        }
        return true;
    }

    private static double half(ServerPlayer p) { return has(p, "needle") ? .75 : has(p, "wide_front") ? 4.5 : front(Run.straight(p)); }

    /** The hands go out and the light presses up under them, until the key says which it is. */
    private static final class Push extends Casts.Cast {
        private final boolean running;
        Push(ServerPlayer p, boolean running) {
            super(p, NewPowers.REDSHIFT);
            this.running = running;
            pose(p, ArmPose.RS_PUSH, 18);
            show(p, Piece.RS_GATHER, p.position().add(0, 1, 0), p.position().add(0, 1, 0).add(StyleHits.level(p)), half(p), p, Press.HOLD);
        }
        @Override protected boolean tick() {
            boolean held = Press.held(p, Move.BOW.key);
            if (age < 3 || held && age < Press.HOLD) return true;
            if (held) { Casts.start(new Carry(p)); return false; }
            double wide = half(p);
            if (running) go(p, wide, true, 1); else { DeadStop.still(p); go(p, wide, false, 1); }
            pose(p, running ? ArmPose.RS_THROW : ArmPose.RS_LET_GO, 14);
            return false;
        }
    }

    static void go(ServerPlayer p, double half, boolean thrown, double strength) {
        boolean needle = has(p, "needle");
        Vec3 way = needle ? p.getLookAngle() : StyleHits.level(p), at = p.position().add(0, needle ? 1.3 : 0, 0).add(way.scale(1.2));
        Casts.start(new Front(p, at, way, half, needle ? NEEDLE_PACE : thrown ? FRONT_THROWN : FRONT_PACE, needle ? NEEDLE_REACH : thrown ? FRONT_FAR : FRONT_REACH, needle, strength));
        sound(p, at, RedshiftSounds.FRONT, 1.2F, needle ? 1.5F : thrown ? 1.1F : .9F);
        shake(p, at, 10, .2F, 5);
    }

    /** The front, on its way: it throws whoever it meets once, and turns shots back the way they came. */
    static final class Front extends Casts.Cast {
        private final Vec3 from, way;
        private final double half, pace, reach, strength;
        private final boolean needle;
        private final Set<UUID> met = new HashSet<>();
        private int flown;
        private boolean stood;
        Front(ServerPlayer p, Vec3 from, Vec3 way, double half, double pace, double reach, boolean needle, double strength) {
            super(p, NewPowers.REDSHIFT);
            this.from = from; this.way = way; this.half = half; this.pace = pace; this.needle = needle; this.strength = strength;
            // It stops at the first wall square across its middle.
            Vec3 eye = from.add(0, needle ? 0 : 1.1, 0);
            this.reach = Math.max(1.5, Math.min(reach, StyleHits.reach(p, eye, way, reach).distanceTo(eye)));
            if (!SlowLight.held(p)) drawn();
        }
        private void drawn() { show(p, needle ? Piece.RS_NEEDLE : Piece.RS_FRONT, from, from.add(way.scale(reach)), half, null, (int) Math.round(pace * 100)); }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            // In held light it stands where it was left, and goes when time does.
            if (SlowLight.held(p)) {
                if (!stood) { stood = true; show(p, Piece.RS_STANDS, from.add(way.scale(frontAt(flown, pace, reach))), from.add(way.scale(frontAt(flown, pace, reach) + 1)), Math.min(half, 5), null, 400); stands(Piece.RS_STANDS, from.add(way.scale(frontAt(flown, pace, reach))), 400); }
                return true;
            }
            if (stood && flown == 0) drawn();
            flown++;
            double a = frontAt(flown - 1, pace, reach), b = frontAt(flown, pace, reach);
            Vec3 at = from.add(way.scale(b)), right = StyleHits.right(way.multiply(1, 0, 1).normalize());
            for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, new AABB(from.add(way.scale(a)), at).inflate(half + 1, 3, half + 1), t -> Casts.foe(p, t) && !met.contains(t.getUUID()))) {
                Vec3 d = Casts.centre(t).subtract(from);
                double along = d.dot(way), side = Math.abs(d.subtract(way.scale(along)).dot(right)), up = Casts.centre(t).y - at.y;
                if (along < a - .8 || along > b + .5 + t.getBbWidth() * .5 || side > half + t.getBbWidth() * .5 || (needle ? Math.abs(up) > .8 + t.getBbHeight() * .5 : up < -1.4 || up > 3.4)) continue;
                met.add(t.getUUID());
                if (needle) { StyleOps.magic(p, t, (float) (damage(p, HIT * 1.35) * strength)); strike(p, t, .1, at); }
                else strike(p, t, damage(p, HIT) * strength, at.subtract(way.scale(1.5)).add(0, 1, 0));
                Casts.hurl(p, t, way.multiply(1, 0, 1).normalize().scale(needle ? .8 : 1.25).add(0, .36, 0), damage(p, 3) * strength);
            }
            for (Projectile s : Shots.near(p, at.add(0, 1, 0), half + 2.5)) {
                Vec3 d = s.position().subtract(from);
                double along = d.dot(way);
                if (along < a - 1 || along > b + 2 || Math.abs(d.dot(right)) > half + .4 || s.getDeltaMovement().dot(way) > 0 || !met.add(s.getUUID())) continue;
                Shots.turn(s, s.getDeltaMovement().scale(-1), p);
                show(p, Piece.RS_TURN, s.position(), s.position().add(way), .6, null);
                sound(p, s.position(), RedshiftSounds.LATE, .7F, 1.4F);
            }
            return flown < frontTicks(pace, reach);
        }
    }

    /** Carried ahead of them: foes are shoved aside and shots flatten on it. Let go of the key and it goes on without them. */
    private static final class Carry extends Casts.Cast {
        private static final String DRAIN = "redshift_bow_shock";
        private final Map<UUID, Integer> shoved = new HashMap<>();
        Carry(ServerPlayer p) {
            super(p, NewPowers.REDSHIFT);
            flag(p, CARRYING, true);
            StaminaDrain.start(p, DRAIN, PowerBalance.drain(DRAIN, 4), false, this::stop);
        }
        @Override protected boolean tick() {
            if (!Press.held(p, Move.BOW.key)) { go(p, half(p), true, .7); pose(p, ArmPose.RS_THROW, 12); return false; }
            if (age % 14 == 1) pose(p, ArmPose.RS_CARRY, 18);
            Vec3 way = Run.running(p) ? Run.way(p) : StyleHits.level(p), at = p.position().add(way.scale(1.5)).add(0, 1, 0), right = StyleHits.right(way);
            double half = Math.min(4.5, half(p) < 1 ? 1.5 : half(p));
            for (LivingEntity t : StyleHits.foes(p, at, half + .8)) {
                Vec3 d = t.position().subtract(p.position());
                double along = d.dot(way), side = d.dot(right);
                if (along < -.4 || along > 2.9 || Math.abs(side) > half + t.getBbWidth() * .5) continue;
                Casts.move(t, right.scale(side >= 0 ? .62 : -.62).add(way.scale(.35 + Run.speed(p) * .4)).add(0, .2, 0));
                if (age - shoved.getOrDefault(t.getUUID(), -100) > 14) { shoved.put(t.getUUID(), age); strike(p, t, damage(p, 2), p.position().add(0, 1, 0)); }
            }
            for (Projectile s : Shots.near(p, at, half + 2)) {
                Vec3 d = s.position().subtract(p.position());
                if (d.dot(way) < .2 || Math.abs(d.dot(right)) > half + .3 || s.getDeltaMovement().dot(way) > 0 || d.dot(way) > 2.2 + s.getDeltaMovement().length()) continue;
                Vec3 flat = p.position().add(way.scale(1.6)).add(right.scale(d.dot(right))).add(0, Math.clamp(d.y, .2, 2), 0);
                show(p, Piece.RS_FLAT, flat, flat.add(way), .7, p);
                sound(p, flat, RedshiftSounds.LATE, .8F, 1.1F);
                s.discard();
                counted(p);
            }
            return true;
        }
        @Override protected void end() { flag(p, CARRYING, false); StaminaDrain.stop(p, DRAIN); }
    }

    /** Pushed down: rings bunch up on the ground beneath, and it bursts where they land. */
    private static final class Slam extends Casts.Cast {
        private final Vec3 spot;
        private int landed = -1;
        Slam(ServerPlayer p) {
            super(p, NewPowers.REDSHIFT);
            Vec3 aim = StyleHits.level(p).scale(1.5), g = StyleOps.ground(level, p.position().add(aim));
            spot = Math.abs(g.y - p.getY()) < 40 ? g : StyleOps.ground(level, p.position());
            PowerCombos.hover(p, true);
            PowerCombos.still(p);
            pose(p, ArmPose.RS_SLAM, 34);
            show(p, Piece.RS_SLAM_WARN, spot, spot.add(0, 1, 0), SLAM, null, SLAM_WARNS);
            sound(p, p.position(), RedshiftSounds.COMING, .8F, 1.5F);
        }
        @Override protected boolean tick() {
            StyleMotion.cushion(p, 40);
            if (age == 5) PowerCombos.hover(p, false);
            if (age >= 5) {
                Vec3 d = spot.subtract(p.position());
                if (d.length() > 1.2 && !p.onGround()) StyleMotion.push(p, d.normalize().scale(Math.min(2.6, Math.max(.6, d.length() * .55))));
            }
            if (landed < 0 && (p.onGround() || p.position().distanceToSqr(spot) < 2)) landed = age;
            if (landed < 0) return age < 60;
            if (age < SLAM_WARNS) return true;
            Vec3 at = p.position();
            show(p, Piece.RS_SLAM, at, at.add(StyleHits.level(p)), SLAM, p);
            sound(p, at, RedshiftSounds.HOME, 1.4F, .55F);
            sound(p, at, RedshiftSounds.FRONT, 1.2F, .8F);
            shake(p, at, 18, .5F, 9);
            for (LivingEntity t : StyleHits.foes(p, at.add(0, .5, 0), SLAM)) {
                Vec3 out = t.position().subtract(at).multiply(1, 0, 1);
                strike(p, t, damage(p, 5.5) * (1 - .4 * Math.min(1, out.length() / SLAM)), at.add(0, .5, 0));
                Casts.hurl(p, t, (out.lengthSqr() < .01 ? Run.way(p) : out.normalize()).scale(.95).add(0, .48, 0), damage(p, 2.5));
            }
            Run.halt(p);
            return false;
        }
        @Override protected void end() { PowerCombos.hover(p, false); StyleMotion.cushion(p, 60); }
    }

    /** Left standing: a friend's shot leaves it twice as fast, and one coming the other way slows to a walk and drops. */
    static final class Stand extends Casts.Cast {
        private final Vec3 at, way, right;
        private final double half;
        private final Set<UUID> through = new HashSet<>();
        Stand(ServerPlayer p) {
            super(p, NewPowers.REDSHIFT);
            for (Stand s : Casts.all(Stand.class)) if (s.p == p) s.stop();
            way = StyleHits.level(p); right = StyleHits.right(way);
            at = p.position().add(way.scale(1.8));
            half = Math.max(2, Math.min(4.5, half(p)));
            pose(p, ArmPose.RS_STAND, 16);
            show(p, Piece.RS_STANDS, at, at.add(way), half, null, FRONT_STANDS);
            stands(Piece.RS_STANDS, at, FRONT_STANDS);
            sound(p, at, RedshiftSounds.FRONT, 1, .7F);
        }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            for (Projectile s : level.getEntitiesOfClass(Projectile.class, new AABB(at, at).inflate(half + 5, 5, half + 5), s -> !s.isRemoved())) {
                Vec3 d = s.position().subtract(at), v = s.getDeltaMovement();
                double along = d.dot(way), next = along + v.dot(way), side = Math.abs(d.add(v.scale(along == next ? 0 : Math.clamp(-along / (next - along), 0, 1))).dot(right));
                if (Math.abs(along) > .6 && Math.signum(along) == Math.signum(next) || side > half || d.y < -.6 || d.y > 3.2 || !through.add(s.getUUID())) continue;
                boolean ours = s.getOwner() == p || s.getOwner() instanceof LivingEntity o && Allies.allied(p, o);
                if (v.dot(way) > 0 && ours) s.setDeltaMovement(v.scale(2));
                else if (!ours) s.setDeltaMovement(v.scale(.1).add(0, -.12, 0));
                else continue;
                s.hurtMarked = true; s.hasImpulse = true;
                com.jayptucker.heroesevolved.time.ProjectileTimeService.deflected(s);
                show(p, Piece.RS_FLAT, s.position(), s.position().add(way.scale(ours ? 1 : -1)), .8, null);
                sound(p, s.position(), ours ? RedshiftSounds.FRONT : RedshiftSounds.LATE, .7F, ours ? 1.8F : .7F);
            }
            // Whoever walks into it wades.
            for (LivingEntity t : StyleHits.foes(p, at.add(0, 1, 0), half + .5)) if (Math.abs(t.position().subtract(at).dot(way)) < .8 && !Casts.boss(t) && age % 2 == 0) Casts.move(t, t.getDeltaMovement().multiply(.4, 1, .4));
            return age < FRONT_STANDS;
        }
    }

    /** Point blank, into the face. */
    private static void face(ServerPlayer p) {
        LivingEntity foe = Press.evaded(p);
        if (foe == null) foe = StyleHits.aimed(p, DODGED, 1.8);
        // A dodge has just carried them out of reach of whoever it was: back in first, faster than it can turn.
        if (foe != null && foe.distanceTo(p) > 3) Casts.start(new StepIn(p, foe)); else blast(p, foe);
    }
    private static final class StepIn extends Pass {
        private final LivingEntity foe;
        StepIn(ServerPlayer p, LivingEntity foe) {
            super(p);
            this.foe = foe;
            Vec3 d = foe.position().subtract(p.position()).multiply(1, 0, 1);
            run(Paths.walk(p, java.util.List.of(p.position().add(d.normalize().scale(Math.max(.1, d.length() - 1.7 - foe.getBbWidth() * .5)))), !p.onGround(), .5), 2.1, false);
        }
        @Override protected boolean arrived() { blast(p, foe); return false; }
    }
    private static void blast(ServerPlayer p, LivingEntity foe) {
        Vec3 way = foe == null ? StyleHits.level(p) : foe.position().subtract(p.position()).multiply(1, 0, 1).normalize(), at = p.position().add(0, 1.1, 0);
        pose(p, ArmPose.RS_LET_GO, 14);
        show(p, Piece.RS_BLAST, at.add(way.scale(.8)), at.add(way.scale(4.2)), 1.9, p);
        sound(p, at, RedshiftSounds.FRONT, 1.3F, .8F);
        shake(p, at, 10, .35F, 6);
        for (LivingEntity t : StyleHits.foes(p, at.add(way.scale(2)), 3)) {
            Vec3 d = Casts.centre(t).subtract(at);
            if (d.length() > 1.4 && d.normalize().dot(way) < .4) continue;
            strike(p, t, damage(p, t == foe ? 6.5 : 4), at);
            Casts.hurl(p, t, way.scale(1.5).add(0, .4, 0), damage(p, 4));
        }
    }
}
