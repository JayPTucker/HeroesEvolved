package com.jayptucker.heroesevolved.redshift;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.PowerBalance;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Shots;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.redshift.LateImages.IMAGES;
import static com.jayptucker.heroesevolved.redshift.RedshiftGeometry.*;
import static com.jayptucker.heroesevolved.redshift.RedshiftService.*;

/**
 * Orbit: once round whatever they look at (a foe, a tree, a post, a corner) and off where they aim, faster than they
 * came. Held, lap on lap, each tighter and quicker and each leaving an image; over the top from the air; a hairpin back
 * along their own road at a sprint; a low sweep crouched; round an attacker who turns on the spot looking for them. Held
 * at ground far off (Level 20) it is Horizon ({@link Horizon}).
 */
final class Orbit {
    /** Second Orbit: swings in a row, each faster. */
    private record Chain(int swings, long until, LivingEntity last) {}
    private static final Map<UUID, Chain> CHAINS = new HashMap<>();

    private Orbit() {}

    /** What is swung round: a creature, a shot hanging in slowed light, or something solid. */
    private record Anchor(LivingEntity foe, Projectile shot, Vec3 at, double radius) {
        Vec3 centre() { return foe != null ? foe.position() : at; }
    }

    static boolean press(ServerPlayer p, Press how) {
        Casts.stop(p, Pass.class);
        switch (how) {
            case SNEAK -> { Casts.start(new Sweep(p)); return true; }
            case SPRINT -> { if (hairpin(p)) return true; }
            case DODGE -> {
                LivingEntity by = Press.evaded(p);
                // A step aside from nothing in particular still goes round whoever is nearest.
                if (by == null) by = StyleHits.foes(p, p.position().add(0, 1, 0), DODGED).stream().min(java.util.Comparator.comparingDouble(t -> t.distanceToSqr(p))).orElse(null);
                if (by != null) { Casts.start(new Swing(p, how, anchor(by))); return true; } }
            default -> {}
        }
        Anchor a = anchor(p);
        if (a == null) {
            Vec3 far = level(p) >= 20 ? Horizon.spot(p) : null;
            if (far != null) { Casts.start(new Far(p, far)); return true; }
            say(p, level(p) >= 20 ? "redshift.heroesevolved.nothing_near" : "redshift.heroesevolved.nothing_to_round");
            return false;
        }
        if (a.foe != null && has(p, "let_fly") && how == Press.TAP && !Casts.boss(a.foe) && a.foe.getBbWidth() < 2.2 && a.foe.distanceToSqr(p) < 30) { Casts.start(new Fling(p, a.foe)); return true; }
        Casts.start(new Swing(p, how, a));
        return true;
    }

    private static Anchor anchor(LivingEntity t) { return new Anchor(t, null, t.position(), t.getBbWidth() * .5 + 1.15); }
    private static Anchor anchor(ServerPlayer p) {
        if (SlowLight.holds(p)) {
            Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
            for (Projectile s : Shots.near(p, eye, ORBIT)) {
                Vec3 d = s.position().subtract(eye);
                if (d.normalize().dot(look) > .95) return new Anchor(null, s, s.position().multiply(1, 0, 1).add(0, p.getY(), 0), 1.1);
            }
        }
        LivingEntity foe = StyleHits.aimed(p, ORBIT + .5, 1);
        if (foe == null && !p.onGround()) foe = below(p);
        if (foe != null) return anchor(foe);
        BlockHitResult hit = p.serverLevel().clip(new ClipContext(p.getEyePosition(), p.getEyePosition().add(p.getLookAngle().scale(ORBIT)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (hit.getType() == HitResult.Type.MISS) return post(p);
        BlockPos at = hit.getBlockPos();
        // Flat ground is nothing to swing round.
        if (hit.getDirection().getAxis().isVertical() && at.getY() < p.getY()) return post(p);
        return new Anchor(null, null, new Vec3(at.getX() + .5, p.getY(), at.getZ() + .5), 1.25);
    }
    /** From the air the look goes over a foe's head: whoever is nearest ahead and lower will do. */
    static LivingEntity below(ServerPlayer p) {
        Vec3 look = StyleHits.level(p);
        LivingEntity best = null;
        double near = ORBIT + .5;
        for (LivingEntity t : StyleHits.foes(p, p.position(), ORBIT + .5)) {
            Vec3 d = t.position().subtract(p.position()).multiply(1, 0, 1);
            double far = d.length();
            if (far < near && far > .3 && d.dot(look) / far > .8 && StyleHits.exposed(p, p.getEyePosition(), t.getBoundingBox().getCenter())) { best = t; near = far; }
        }
        return best;
    }
    /** A trunk, a post or a corner near where they look, when the look itself just misses it. */
    private static Anchor post(ServerPlayer p) {
        Vec3 look = StyleHits.level(p);
        BlockPos best = null;
        double score = .8;
        for (BlockPos b : BlockPos.betweenClosed(p.blockPosition().offset(-7, 1, -7), p.blockPosition().offset(7, 1, 7))) {
            Vec3 d = new Vec3(b.getX() + .5 - p.getX(), 0, b.getZ() + .5 - p.getZ());
            double far = d.length();
            if (far < 1.2 || far > ORBIT || d.dot(look) / far < score || p.level().getBlockState(b).getCollisionShape(p.level(), b).isEmpty()) continue;
            best = b.immutable(); score = d.dot(look) / far;
        }
        return best == null ? null : new Anchor(null, null, new Vec3(best.getX() + .5, p.getY(), best.getZ() + .5), 1.25);
    }

    // ---- Round it

    private static final class Swing extends Pass {
        private static final double TOUCH = 2;
        private final Press how;
        private final Anchor on;
        private final int sign;
        private int laps, most;
        private double radius, exit;

        Swing(ServerPlayer p, Press how, Anchor on) {
            super(p);
            this.how = how; this.on = on;
            radius = on.radius;
            most = how != Press.TAP ? 1 : has(p, "long_orbit") ? 60 : 5;
            Vec3 aim = StyleHits.level(p), to = on.centre().subtract(p.position()).multiply(1, 0, 1);
            // Whichever way round comes off nearer the aim; the other if that way is walled up.
            int s = StyleHits.right(to).dot(aim) > 0 ? 1 : -1;
            Paths.Path a = lap(s), b = null;
            if (a.blocked) b = lap(-s);
            sign = b != null && b.length() > a.length() + 1 ? -s : s;
            begin(sign == s ? a : b);
        }
        private Paths.Path lap(int s) {
            Vec3 c = on.centre(), from = here();
            if (how == Press.AIR) {
                // Over the top of it and down behind.
                Vec3 way = c.subtract(from).multiply(1, 0, 1);
                way = way.lengthSqr() < .01 ? StyleHits.level(p) : way.normalize();
                double high = c.y + (on.foe == null ? 2.2 : on.foe.getBbHeight() + .9);
                List<Vec3> over = new ArrayList<>();
                double back = from.subtract(c).horizontalDistance();
                for (int i = 1; i <= 8; i++) {
                    double k = i / 8.0, x = -back + (back + radius + 1.1) * k;
                    over.add(c.add(way.scale(x)).multiply(1, 0, 1).add(0, k < .55 ? from.y + (high - from.y) * Math.sin(k / .55 * Math.PI / 2) : high - (high - c.y) * (1 - Math.cos((k - .55) / .45 * Math.PI / 2)), 0));
                }
                return Paths.walk(p, over, true, .5);
            }
            Vec3 d = from.subtract(c).multiply(1, 0, 1);
            double far = Math.max(d.length(), .2), a = Math.atan2(d.z, d.x), out = Math.atan2(p.getLookAngle().z, p.getLookAngle().x) - s * Math.PI / 2;
            // Round until the way they are going is the way they aim, a whole turn at least from close by.
            double turn = s * net.minecraft.util.Mth.positiveModulo(s * (out - a), Math.PI * 2);
            if (Math.abs(turn) < Math.PI * 1.1 || laps > 0) turn += s * Math.PI * 2;
            if (on.foe == null && laps == 0 && Math.abs(turn) > Math.PI * 2) turn -= s * Math.PI * 2;
            if (Math.abs(turn) < .7) turn = s * .7;
            List<Vec3> via = Paths.arc(c, from, Math.max(far, radius), radius, turn);
            return Paths.walk(p, from, via, false, .4);
        }
        private void begin(Paths.Path way) {
            if (way == null || way.length() < .8) { path = null; return; }
            Chain c = CHAINS.get(p.getUUID());
            int swings = has(p, "second_orbit") && c != null && now(p) < c.until && c.last != on.foe ? Math.min(5, c.swings + 1) : laps > 0 ? c == null ? 0 : c.swings : 0;
            CHAINS.put(p.getUUID(), new Chain(swings, now(p) + 60, on.foe));
            if (laps == 0 && c != null && on.foe != null && c.last != null && c.last != on.foe && now(p) < c.until) RedshiftNodes.eight(p, c.last, on.foe);
            run(way, ORBIT_PACE * (1 + .14 * Math.min(6, laps) + .12 * swings + .2 * Run.share(p)), laps == 0 && !Run.running(p));
            exit = .7 + .1 * swings + .5 * Run.share(p);
            pose(p, how == Press.AIR ? ArmPose.RS_OVER : RedshiftService.swing(p, sign), ticks + 6);
            sound(p, p.position(), RedshiftSounds.SWING, .9F, .95F + .07F * Math.min(8, laps + swings));
            if (on.foe != null) show(p, Piece.RS_ORBIT, on.centre(), on.centre().add(0, 1, 0), radius, on.foe, ticks * sign);
        }

        @Override protected void went(int t, double a, double b) {
            if (on.foe != null) {
                if (!on.foe.isAlive()) return;
                // It turns on the spot, looking for them, always a little late.
                if (!Casts.boss(on.foe)) face(on.foe, path.at(Math.max(0, a - 2.4)));
                if (t == Math.max(1, ticks / 2)) {
                    strike(p, on.foe, damage(p, TOUCH) * (1 + .15 * Math.min(4, laps)), p.position().add(0, 1, 0));
                    SlowLight.passed(p, on.foe); RedshiftNodes.passed(p, on.foe);
                    if (how == Press.DODGE || laps >= 1) RedshiftNodes.daze(p, on.foe, how == Press.DODGE ? 30 : 14);
                }
            }
            if (p.isShiftKeyDown() && t > 4) stop();
        }

        @Override protected boolean arrived() {
            laps++;
            Run.extra(p);
            if (on.foe != null && laps >= 3 && has(p, "long_orbit") && on.foe.isAlive() && laps % 2 == 1) RedshiftNodes.fell(p, on.foe, 40);
            boolean more = laps < most && how == Press.TAP && Press.held(p, Move.ORBIT.key) && (on.foe == null || on.foe.isAlive());
            if (more && OverexertionService.drain(p, IMAGES.surging(p) ? 0 : PowerBalance.drain("redshift_orbit", 2))) {
                radius = Math.max(on.radius * .72, radius * .93);
                begin(lap(sign));
                if (path != null) return true;
            }
            if (on.shot != null) back(on.shot);
            Vec3 way = StyleHits.level(p);
            if (how == Press.DODGE) { Run.gain(p, .2); return false; }
            Run.gain(p, .28 + .1 * Math.min(4, laps));
            leave(way, exit + .12 * Math.min(5, laps));
            return false;
        }
        /** A shot hung in the red, swung round: it leaves the way it came, half as fast again. */
        private void back(Projectile shot) {
            if (shot.isRemoved()) return;
            shot.setDeltaMovement(shot.getDeltaMovement().scale(-1.5));
            shot.setOwner(p);
            shot.hurtMarked = true;
            com.jayptucker.heroesevolved.time.ProjectileTimeService.deflected(shot);
            show(p, Piece.RS_TURN, shot.position(), shot.position().add(shot.getDeltaMovement()), .6, null);
        }
    }
    private static long now(ServerPlayer p) { return com.jayptucker.heroesevolved.newpower.Reserve.now(p); }

    /** A hairpin: planted foot, round, and back along their own road at full speed. */
    private static boolean hairpin(ServerPlayer p) {
        Road road = Run.road(p);
        if (road == null || road.length() - road.tail() < 5) return false;
        List<Vec3> via = new ArrayList<>();
        Vec3 way = Run.way(p), right = StyleHits.right(way);
        int s = right.dot(StyleHits.level(p)) >= 0 ? 1 : -1;
        Vec3 c = p.position().add(right.scale(s * .8));
        for (int i = 1; i <= 5; i++) { double a = Math.PI * i / 5; via.add(c.subtract(right.scale(s * .8 * Math.cos(a))).add(way.scale(.8 * Math.sin(a)))); }
        double back = Math.min(16, road.length() - road.tail() - 1);
        for (double s2 = 1; s2 <= back; s2 += 1) via.add(road.at(road.length() - s2).add(right.scale(s * .8 * Math.max(0, 1 - s2 / 5))));
        Paths.Path path = Paths.walk(p, via, false, .4);
        if (path.length() < 4) return false;
        Casts.start(new Back(p, path, s));
        return true;
    }
    private static final class Back extends Pass {
        private final java.util.Set<UUID> struck = new java.util.HashSet<>();
        Back(ServerPlayer p, Paths.Path path, int side) {
            super(p);
            run(path, ORBIT_PACE * (1 + .5 * Run.share(p)), false);
            pose(p, RedshiftService.swing(p, side), Math.min(ticks + 4, 14));
            sound(p, p.position(), RedshiftSounds.SWING, 1, .85F);
            sound(p, p.position(), RedshiftSounds.SCUFF, .8F, .7F);
        }
        @Override protected void went(int t, double a, double b) {
            for (LivingEntity f : StyleHits.foes(p, path.at(b).add(0, .9, 0), 1.5)) if (struck.add(f.getUUID())) Flyby.touch(p, f, damage(p, 1.6), path.way(b));
        }
        @Override protected boolean arrived() { Run.extra(p); Run.gain(p, .35); leave(out(), .9 + Run.share(p)); return false; }
    }

    /** One hand down, one low sweep: everything within three blocks loses its feet. */
    private static final class Sweep extends Casts.Cast {
        private final Vec3 at;
        private final java.util.Set<UUID> struck = new java.util.HashSet<>();
        Sweep(ServerPlayer p) {
            super(p, NewPowers.REDSHIFT);
            at = p.position();
            com.jayptucker.heroesevolved.combat.PowerCombos.still(p);
            pose(p, ArmPose.RS_SWEEP, SWEEP_TICKS + 9);
            show(p, Piece.RS_SWEEP, at, at.add(StyleHits.level(p)), SWEEP, p, p.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? 1 : -1);
            sound(p, at, RedshiftSounds.SWING, 1, 1.25F);
            Run.extra(p);
        }
        @Override protected boolean tick() {
            // The leg goes right round once: each is swept as it comes by.
            double far = Math.PI * 2 * (age - SWEEP_HITS + 1.0) / (SWEEP_TICKS - SWEEP_HITS);
            Vec3 way = StyleHits.level(p);
            int side = p.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? 1 : -1;
            double from = Math.atan2(way.z, way.x);
            if (age >= SWEEP_HITS) for (LivingEntity t : StyleHits.foes(p, at.add(0, .5, 0), SWEEP)) {
                Vec3 d = t.position().subtract(at);
                double a = net.minecraft.util.Mth.positiveModulo(side * (Math.atan2(d.z, d.x) - from), Math.PI * 2);
                if (a > far || Math.abs(d.y) > 1.6 || !struck.add(t.getUUID())) continue;
                strike(p, t, damage(p, 2.6), at.add(0, .4, 0));
                RedshiftNodes.fell(p, t, 34);
                Casts.move(t, d.multiply(1, 0, 1).normalize().scale(.16).add(0, .34, 0));
            }
            return age < SWEEP_TICKS;
        }
    }

    /** Let Fly: they keep their place, and it is the foe that is swung, and thrown where they look. */
    private static final class Fling extends Casts.Cast {
        private static final int ROUND = 13;
        private final LivingEntity foe;
        private final double start;
        private final int sign = p.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? 1 : -1;
        Fling(ServerPlayer p, LivingEntity foe) {
            super(p, NewPowers.REDSHIFT);
            this.foe = foe;
            Vec3 d = foe.position().subtract(p.position());
            start = Math.atan2(d.z, d.x);
            Run.halt(p);
            pose(p, sign > 0 ? ArmPose.RS_FLING_RIGHT : ArmPose.RS_FLING_LEFT, ROUND + 9);
            show(p, Piece.RS_FLING, p.position(), foe.position(), 2.1 + foe.getBbWidth() * .5, foe, ROUND * sign);
            sound(p, p.position(), RedshiftSounds.SWING, 1, .8F);
            Captives.hold(p, foe, Captives.How.HELD, ROUND + 10);
            Run.extra(p);
        }
        @Override protected boolean tick() {
            if (!foe.isAlive()) return false;
            double k = age / (double) ROUND, aim = Math.atan2(p.getLookAngle().z, p.getLookAngle().x);
            double turn = net.minecraft.util.Mth.positiveModulo(sign * (aim - start), Math.PI * 2) + Math.PI * 2, a = start + sign * turn * k * k * (1.6 - .6 * k);
            Vec3 want = round(p.position().add(0, .25 + .35 * Math.sin(k * Math.PI), 0), 2.1 + foe.getBbWidth() * .5, a);
            if (age < ROUND) { com.jayptucker.heroesevolved.combat.StyleMotion.push(foe, com.jayptucker.heroesevolved.speed.SpeedService.swept(foe, want.subtract(foe.position())).subtract(foe.position())); foe.resetFallDistance(); return true; }
            Captives.free(foe);
            Vec3 look = p.getLookAngle();
            strike(p, foe, damage(p, 3), p.position().add(0, 1, 0));
            Casts.hurl(p, foe, new Vec3(look.x, 0, look.z).normalize().scale(1.75).add(0, Math.clamp(look.y * 1.4 + .3, .2, 1.1), 0), damage(p, 5));
            sound(p, foe.position(), RedshiftSounds.FRONT, .9F, 1.3F);
            shake(p, p.position(), 8, .2F, 5);
            return false;
        }
        @Override protected void end() { if (foe.isAlive()) Captives.free(foe, p); }
    }

    /** Ground far off, and the key still down: they are there. Let go sooner and nothing has happened. */
    private static final class Far extends Casts.Cast {
        private final Vec3 to;
        Far(ServerPlayer p, Vec3 to) { super(p, NewPowers.REDSHIFT); this.to = to; pose(p, ArmPose.RS_BRACE, 14); show(p, Piece.RS_AIM, to, to.add(0, 1, 0), 1.4, p); }
        @Override protected boolean tick() {
            if (!Press.held(p, Move.ORBIT.key)) { say(p, "redshift.heroesevolved.hold_for_horizon"); return false; }
            if (age < Press.HOLD + 2) return true;
            Horizon.go(p, to);
            return false;
        }
    }

    static void forget(ServerPlayer p) { CHAINS.remove(p.getUUID()); }
}
