package com.jayptucker.heroesevolved.redshift;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Shots;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.redshift.RedshiftGeometry.*;
import static com.jayptucker.heroesevolved.redshift.RedshiftService.*;

/**
 * Wake: things ride along the road. Foes beside it are dragged along behind, and fly off the outside of a hard turn; held,
 * the road is left open for friends ({@link OpenRoads}); from the air it keeps the arc of the jump; at a sprint one foe is
 * towed, and goes on alone when its runner stops; crouched the road curls round them; after a dodge the attacker is pulled
 * past by its own lunge.
 */
final class Wake {
    private Wake() {}

    static boolean press(ServerPlayer p, Press how) {
        return switch (how) {
            case AIR -> open(p, ArmPose.RS_OPEN);
            case SNEAK -> { Casts.start(new Curl(p)); yield true; }
            case SPRINT -> {
                LivingEntity foe = StyleHits.aimed(p, 7, 1.4);
                if (foe == null) foe = StyleHits.foes(p, p.position().add(0, 1, 0), 4.5).stream().min(Comparator.comparingDouble(t -> t.distanceToSqr(p))).orElse(null);
                if (foe != null && !Casts.boss(foe)) { Casts.start(new Drag(p, foe)); yield true; }
                Casts.start(new Drag(p, null));
                yield true;
            }
            case DODGE -> lunge(p);
            case TAP -> { Casts.start(new Drag(p, null)); yield true; }
        };
    }

    static boolean open(ServerPlayer p, ArmPose pose) {
        Road road = Run.road(p);
        if (road == null || road.length() - road.tail() < 4) { say(p, "redshift.heroesevolved.no_road"); return false; }
        pose(p, pose, 16);
        OpenRoads.open(p, Run.take(p), has(p, "open_road") ? OPEN_LONG : OPEN_TICKS);
        sound(p, p.position(), RedshiftSounds.WAKE, 1, 1.2F);
        return true;
    }

    /** A second press lets go of what is dragged. */
    static boolean letGo(ServerPlayer p) {
        Drag d = Casts.running(p, Drag.class);
        if (d == null || d.age < 10) return false;
        d.release(Run.way(p).scale(.7), 0);
        d.stop();
        return true;
    }
    /** A sharp corner: whatever is behind flies off the outside of it. */
    static void turned(ServerPlayer p, Vec3 was) {
        Drag d = Casts.running(p, Drag.class);
        if (d == null || d.behind.isEmpty()) return;
        double far = has(p, "crack_the_whip") ? 2.3 : 1.35;
        d.release(was.scale(far), has(p, "crack_the_whip") ? 7 : 4);
        sound(p, p.position(), RedshiftSounds.FRONT, .9F, 1.4F);
        shake(p, p.position(), 10, .25F, 5);
        d.stop();
    }

    /** Dragged along the road behind them, one after another. */
    static final class Drag extends Casts.Cast {
        private static final int MOST = 8;
        private final LivingEntity towed;
        final List<Entity> behind = new ArrayList<>();
        private int slow;
        private double pace;

        Drag(ServerPlayer p, LivingEntity towed) {
            super(p, NewPowers.REDSHIFT);
            this.towed = towed;
            pose(p, ArmPose.RS_WAKE, 14);
            sound(p, p.position(), RedshiftSounds.WAKE, 1, towed == null ? 1 : .8F);
            flag(p, WAKING, true);
            if (towed != null) take(towed);
            else gather();
        }
        private void take(Entity e) {
            if (behind.size() >= MOST || behind.contains(e)) return;
            behind.add(e);
            show(p, Piece.RS_CAUGHT, e.position().add(0, e.getBbHeight() * .5, 0), p.position().add(0, 1, 0), Math.clamp(e.getBbWidth(), .4, 1.8), e, WAKE_TICKS);
            if (e instanceof LivingEntity t) { strike(p, t, damage(p, 1.8), p.position()); SlowLight.passed(p, t); }
        }
        /** Whatever is beside the last of the road: foes, and what lies loose or hangs there. */
        private void gather() {
            Road road = Run.road(p);
            boolean slowed = SlowLight.holds(p);
            Vec3 at = p.position();
            for (Entity e : level.getEntities(p, p.getBoundingBox().inflate(26, 6, 26), e -> e instanceof LivingEntity t ? Casts.foe(p, t) && !Casts.boss(t)
                    : e instanceof PrimedTnt || e instanceof ItemEntity || e instanceof FallingBlockEntity || slowed && e instanceof Projectile)) {
                double off = e.position().distanceTo(at);
                if (road != null && !road.empty()) {
                    double[] far = new double[1];
                    double s = road.near(e.position(), Math.max(road.tail(), road.length() - 26), far);
                    if (road.length() - s < 26) off = Math.min(off, far[0]);
                }
                if (off < WAKE + e.getBbWidth() * .5) take(e);
            }
        }

        @Override protected boolean tick() {
            if (towed == null && age == Press.HOLD && Press.held(p, Move.WAKE.key)) {
                release(Vec3.ZERO, 0);
                Wake.open(p, ArmPose.RS_OPEN);
                return false;
            }
            Road road = Run.road(p);
            if (towed == null && age % 4 == 0 && Run.running(p)) gather();
            double speed = Casts.running(p, Pass.class) != null ? 1.4 : Run.speed(p);
            pace = Math.max(speed, pace * .8);
            slow = speed < .1 ? slow + 1 : 0;
            if (road == null || road.empty() || slow > 3 && age > 8) { release(Run.way(p).scale(Math.clamp(pace * 1.6 + .5, .5, 2)), towed == null ? 2 : 6); return false; }
            for (int i = 0; i < behind.size(); i++) {
                Entity e = behind.get(i);
                Vec3 to = road.at(Math.max(road.tail(), road.length() - WAKE_LAG - i * WAKE_GAP - e.getBbWidth() * .5)), d = to.subtract(e.position());
                if (!e.isAlive() || d.lengthSqr() > 300) { behind.remove(i--); continue; }
                Vec3 v = d.scale(.42);
                if (v.length() > 2.8) v = v.normalize().scale(2.8);
                v = v.add(0, .07, 0);
                if (!(e instanceof Projectile)) v = SpeedService.swept(e, v).subtract(e.position());
                if (e instanceof LivingEntity t) StyleHits.shove(t, v); else StyleMotion.push(e, v);
                e.resetFallDistance();
                // It can't go off in their wake: its own light is as far behind it as theirs is.
                if (e instanceof Creeper c && (c.isIgnited() || c.getSwellDir() > 0)) {
                    // Held where it is, as a lit block's is, and it goes on from here once it is let go. One that was lit by hand is
                    // asked for by name: with nobody to chase, its own mind turns the swelling round again after every tick of it.
                    var fuse = (com.jayptucker.heroesevolved.mixin.CreeperSwellAccess) c;
                    int left = Math.max(0, fuse.heroesEvolved$swell() - 1);
                    fuse.heroesEvolved$setSwell(left); fuse.heroesEvolved$setOldSwell(left);
                    RedshiftNodes.find(p, "hot_potato");
                }
                if (e instanceof PrimedTnt tnt) { tnt.setFuse(tnt.getFuse() + 1); RedshiftNodes.find(p, "hot_potato"); }
            }
            return age < (towed == null ? WAKE_TICKS : WAKE_TICKS * 2);
        }

        void release(Vec3 way, double damage) {
            for (Entity e : List.copyOf(behind)) {
                if (!e.isAlive()) continue;
                if (e instanceof LivingEntity t) {
                    if (damage > 0) Casts.hurl(p, t, way.add(0, .32, 0), damage(p, damage)); else Casts.move(t, way.add(0, .1, 0));
                } else StyleMotion.push(e, e instanceof ItemEntity ? Vec3.ZERO : way.add(0, .15, 0));
            }
            behind.clear();
        }
        @Override protected void end() { release(Run.way(p).scale(.5), 0); flag(p, WAKING, false); }
    }

    /** The road curls round them: what comes at them goes round and out again. */
    private static final class Curl extends Casts.Cast {
        private final Map<UUID, Integer> in = new HashMap<>();
        Curl(ServerPlayer p) {
            super(p, NewPowers.REDSHIFT);
            pose(p, ArmPose.RS_CURL, 18);
            flag(p, CURLED, true);
            sound(p, p.position(), RedshiftSounds.WAKE, 1, 1.35F);
            Run.extra(p);
        }
        @Override protected boolean tick() {
            Vec3 c = p.position().add(0, 1, 0);
            for (Projectile s : Shots.near(p, c, CURL + 2.5)) {
                int n = in.getOrDefault(s.getUUID(), 0);
                if (n == 0 && Shots.meets(s, c, CURL + .4) == null) continue;
                in.put(s.getUUID(), n + 1);
                Vec3 out = s.position().subtract(c).multiply(1, 0, 1).normalize();
                if (n > 7) { Shots.turn(s, out.add(StyleHits.right(out).scale(.35)), p); continue; }
                Vec3 round = StyleHits.right(out).scale(-1), to = c.add(out.scale(CURL)).add(0, .1, 0).subtract(s.position());
                Shots.turn(s, round.add(to.scale(.5)), null);
                if (n == 0) { sound(p, s.position(), RedshiftSounds.LATE, .6F, 1.5F); show(p, Piece.RS_TURN, s.position(), s.position().add(round), .5, null); }
            }
            for (LivingEntity t : StyleHits.foes(p, c, CURL + .6)) {
                Vec3 out = t.position().subtract(p.position()).multiply(1, 0, 1);
                out = out.lengthSqr() < .01 ? StyleHits.level(p) : out.normalize();
                Casts.move(t, StyleHits.right(out).scale(-.5).add(out.scale(.24)).add(0, t.onGround() ? .06 : t.getDeltaMovement().y, 0));
                if (in.merge(t.getUUID(), 1, Integer::sum) == 1) strike(p, t, damage(p, 1.5), c);
            }
            return age < CURL_TICKS;
        }
        @Override protected void end() { flag(p, CURLED, false); }
    }

    /** Past them by its own lunge: it meant to arrive, and it does, three blocks too far on. */
    private static boolean lunge(ServerPlayer p) {
        LivingEntity foe = Press.evaded(p);
        if (foe == null) foe = StyleHits.aimed(p, DODGED, 1.8);
        if (foe == null) { say(p, "redshift.heroesevolved.no_foe"); return false; }
        Vec3 way = p.position().subtract(foe.position()).multiply(1, 0, 1);
        way = way.lengthSqr() < .01 ? foe.getLookAngle().multiply(1, 0, 1).normalize() : way.normalize();
        pose(p, ArmPose.RS_LUNGE, 14);
        strike(p, foe, damage(p, 3.5), foe.position().subtract(way).add(0, 1, 0));
        // Round them, not through them.
        Casts.hurl(p, foe, way.scale(1.35).add(StyleHits.right(way).scale(.18)).add(0, .3, 0), damage(p, 4));
        RedshiftNodes.daze(p, foe, 26);
        show(p, Piece.RS_LINE, foe.position().add(0, 1, 0), p.position().add(way.scale(3.5)).add(0, 1, 0), .8, null, 8);
        sound(p, p.position(), RedshiftSounds.WAKE, 1, 1.5F);
        return true;
    }
}
