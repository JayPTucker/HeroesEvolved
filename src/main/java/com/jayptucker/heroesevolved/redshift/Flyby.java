package com.jayptucker.heroesevolved.redshift;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.PowerBalance;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.redshift.LateImages.IMAGES;
import static com.jayptucker.heroesevolved.redshift.RedshiftGeometry.*;
import static com.jayptucker.heroesevolved.redshift.RedshiftService.*;

/**
 * Flyby: straight past whoever they look at and out the far side, the palm turning them round on the way. Held, it goes on
 * foe to foe; in the air it comes down past them; at a sprint it goes through a whole line; crouched it is there and back;
 * after a dodge, under the blow and out behind.
 */
final class Flyby {
    private static final double TURNS = 2.4;
    /** A first pass takes at least this many ticks, and a key still down at the end of it is held: past somebody close it is over before {@link Press#HOLD}. */
    private static final int KEEPS = 5;

    private Flyby() {}

    static boolean press(ServerPlayer p, Press how) {
        Casts.stop(p, Pass.class);
        LivingEntity foe = how == Press.DODGE ? Press.evaded(p) : StyleHits.aimed(p, FLYBY + .5, 1.1);
        if (foe == null && how == Press.DODGE) foe = StyleHits.aimed(p, FLYBY + .5, 1.6);
        if (foe == null && how == Press.AIR) foe = Orbit.below(p);
        boolean straight = has(p, "straight_line");
        if (how == Press.SPRINT || straight && (how == Press.TAP || how == Press.DODGE)) return line(p, straight ? FLYBY_STRAIGHT : FLYBY_LINE, straight);
        Casts.start(new Past(p, how, foe));
        return true;
    }

    /** The way past {@code foe}, on the side with room for it, and {@code out} blocks beyond. */
    static List<Vec3> beside(ServerPlayer p, Vec3 from, LivingEntity foe, double out, int side) {
        Vec3 to = foe.position(), way = to.subtract(from).multiply(1, 0, 1);
        way = way.lengthSqr() < .04 ? StyleHits.level(p) : way.normalize();
        Vec3 off = StyleHits.right(way).scale(side * (BESIDE + foe.getBbWidth() * .5));
        List<Vec3> via = new ArrayList<>();
        double far = to.subtract(from).horizontalDistance();
        if (far > 2.4) via.add(to.add(off).subtract(way.scale(Math.min(far * .5, 1.8))));
        via.add(to.add(off));
        via.add(to.add(off.scale(.45)).add(way.scale(out)));
        return via;
    }
    private static Paths.Path best(ServerPlayer p, Vec3 from, LivingEntity foe, double out, int first) {
        Paths.Path a = Paths.walk(p, from, beside(p, from, foe, out, first), false, .4);
        if (!a.blocked) return a;
        Paths.Path b = Paths.walk(p, from, beside(p, from, foe, out, -first), false, .4);
        return b.length() > a.length() + .5 ? b : a;
    }

    /** Past one foe, or on past the next and the next while the key is down. */
    private static final class Past extends Pass {
        private final Press how;
        private final Set<UUID> been = new HashSet<>();
        private LivingEntity foe;
        private int passes, touchAt, legs;
        private boolean back;

        Past(ServerPlayer p, Press how, LivingEntity foe) {
            super(p);
            this.how = how;
            legs = how == Press.SNEAK || how == Press.TAP && has(p, "both_ways") ? 2 : 1;
            go(foe);
        }
        private void go(LivingEntity to) {
            foe = to;
            Vec3 from = here();
            Paths.Path path;
            if (to == null) {
                Vec3 way = StyleHits.level(p);
                // Nobody there: past where they would have been. From the air, down along the look.
                if (how == Press.AIR) {
                    Vec3 end = StyleHits.reach(p, p.getEyePosition(), p.getLookAngle(), 12).subtract(p.getLookAngle().scale(.6));
                    path = Paths.walk(p, List.of(end), true, .5);
                } else path = Paths.walk(p, from, List.of(from.add(way.scale(7))), false, .4);
            } else if (how == Press.AIR && passes == 0) path = slant(from, to);
            else path = best(p, from, to, how == Press.DODGE ? 3.4 : 2.9, passes % 2 == 0 ? hand() : -hand());
            if (path.length() < .8) { this.path = null; return; }
            double pace = FLYBY_PACE * (1 + .25 * Run.share(p));
            run(path, passes == 0 ? Math.min(pace, path.length() / KEEPS) : pace, passes == 0 && !Run.running(p));
            touchAt = to == null ? -1 : Math.max(1, when(path.nearest(to.position())));
            pose(p, back ? ArmPose.RS_ELBOW : how == Press.DODGE ? ArmPose.RS_UNDER : how == Press.AIR ? ArmPose.RS_OVER : ArmPose.RS_FLYBY, ticks + 7);
            sound(p, from, RedshiftSounds.PASS, .9F, .95F + passes * .06F);
            passes++;
            back = !back;
        }
        /** The side that puts the foe under the main hand. */
        private int hand() { return p.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? -1 : 1; }
        private Paths.Path slant(Vec3 from, LivingEntity to) {
            List<Vec3> via = beside(p, from, to, 3.2, hand());
            Vec3 by = via.get(via.size() - 2), out = via.getLast();
            Paths.Path down = Paths.walk(p, List.of(by), true, .4);
            Vec3 at = down.at(down.length());
            Paths.Path on = Paths.walk(p, at, List.of(out), false, .4);
            for (int i = 1; i < on.points.size(); i++) down.add(on.points.get(i));
            return down;
        }

        @Override protected void went(int t, double a, double b) {
            if (t != touchAt || foe == null || !foe.isAlive()) return;
            if (foe.position().distanceToSqr(p.position()) > 16 + foe.getBbWidth() * foe.getBbWidth()) return;
            touch(p, foe, damage(p, how == Press.DODGE ? TURNS * 1.4 : TURNS), path.way(b));
            been.add(foe.getUUID());
        }

        @Override protected boolean arrived() {
            Vec3 way = out();
            if (--legs > 0 && foe != null) {
                // There and back: the light goes through them twice.
                LivingEntity same = foe;
                Run.extra(p);
                go(same.isAlive() ? same : null);
                return path != null;
            }
            boolean keep = (how == Press.TAP || how == Press.AIR) && Press.held(p, Move.FLYBY.key) && age >= KEEPS && passes < 4 + level(p) / 5;
            if (keep) {
                LivingEntity next = next();
                if (next != null && OverexertionService.drain(p, IMAGES.surging(p) ? 0 : PowerBalance.drain("redshift_flyby", 4))) {
                    Run.extra(p);
                    go(next);
                    if (path != null) return true;
                }
            }
            Run.extra(p);
            if (how == Press.SNEAK || how == Press.DODGE) { Run.halt(p); pose(p, ArmPose.RS_STOP, 10); }
            else { Run.gain(p, .3); leave(way, Math.min(1.4, .5 + Run.share(p))); }
            return false;
        }
        /** Whoever is nearest and hasn't been passed yet; when all have, whoever was longest ago. */
        private LivingEntity next() {
            List<LivingEntity> near = StyleHits.foes(p, p.position().add(0, 1, 0), FLYBY).stream().filter(t -> t != foe && StyleHits.exposed(p, p.getEyePosition(), Casts.centre(t))).toList();
            if (near.stream().allMatch(t -> been.contains(t.getUUID()))) been.clear();
            return near.stream().filter(t -> !been.contains(t.getUUID())).min(java.util.Comparator.comparingDouble(t -> t.distanceToSqr(p))).orElse(near.isEmpty() ? null : near.getFirst());
        }
    }

    /** The palm as they go by: it hurts a little and turns them round, slowly if their light runs slow. */
    static void touch(ServerPlayer p, LivingEntity t, double damage, Vec3 way) {
        Vec3 from = hand(p, true);
        strike(p, t, damage, from);
        show(p, Piece.RS_TURN, Casts.centre(t), Casts.centre(t).add(way), Math.clamp(t.getBbWidth(), .6, 1.8), t);
        sound(p, t.position(), RedshiftSounds.THROUGH, .5F, 1.3F);
        SlowLight.passed(p, t);
        RedshiftNodes.passed(p, t);
        if (!Casts.boss(t)) RedshiftNodes.turn(p, t, SlowLight.holds(p) ? 60 : has(p, "look_back") ? 20 : 6);
    }

    /** Straight through a whole line of them, without slowing. */
    private static boolean line(ServerPlayer p, double reach, boolean armour) {
        Vec3 way = StyleHits.level(p);
        Paths.Path path = Paths.walk(p, List.of(p.position().add(way.scale(reach))), false, .4);
        if (path.length() < 1) return false;
        Casts.start(new Line(p, path, armour));
        return true;
    }
    private static final class Line extends Pass {
        private final boolean armour;
        private final Set<UUID> struck = new HashSet<>();
        private LivingEntity last;
        Line(ServerPlayer p, Paths.Path path, boolean armour) {
            super(p);
            this.armour = armour;
            run(path, FLYBY_PACE * (1.15 + .4 * Run.share(p)), !Run.running(p));
            pose(p, ArmPose.RS_LINE, ticks + 6);
            sound(p, p.position(), RedshiftSounds.PASS, 1.1F, .8F);
            show(p, Piece.RS_LINE, path.at(0).add(0, 1, 0), path.at(path.length()).add(0, 1, 0), 1, p, ticks);
        }
        @Override protected void went(int t, double a, double b) {
            Vec3 from = path.at(a).add(0, .9, 0), to = path.at(b).add(0, .9, 0), way = path.way(b);
            for (LivingEntity f : StyleHits.foes(p, from.lerp(to, .5), to.distanceTo(from) * .5 + 1.5)) {
                if (!struck.add(f.getUUID())) continue;
                Vec3 side = f.position().subtract(to).multiply(1, 0, 1);
                side = side.subtract(way.scale(side.dot(way)));
                if (armour) com.jayptucker.heroesevolved.styles.StyleOps.magic(p, f, (float) damage(p, 3.4));
                touch(p, f, damage(p, armour ? .4 : TURNS), way);
                Casts.move(f, (side.lengthSqr() < .01 ? StyleHits.right(way) : side.normalize()).scale(.42).add(0, .2, 0));
                last = f;
            }
        }
        @Override protected boolean arrived() {
            Vec3 way = out();
            if (armour && last != null && last.isAlive() && last.distanceToSqr(p) < 40) Casts.hurl(p, last, way.scale(1.5).add(0, .35, 0), damage(p, 4));
            Run.extra(p);
            Run.gain(p, .4);
            leave(way, 1.1 + Run.share(p));
            return false;
        }
    }
}
