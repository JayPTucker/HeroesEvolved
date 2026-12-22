package com.jayptucker.heroesevolved.redshift;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.ComboStyle;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.redshift.RedshiftService.*;

/**
 * Passing style: every strike goes past. A palm to the ribs going by, the heel turned and an elbow on the way back, a
 * shoulder straight through and dead still, with the first two images arriving right behind it. They never stand in front
 * of anybody. The dodge is Late: they were already a step away, and the blow lands on their light, which turns teal and
 * runs through whoever threw it.
 */
public final class PassingStyle extends ComboStyle {
    public static final PassingStyle STYLE = new PassingStyle();
    private static final double REACH = 4.2;
    /** Whoever they are passing back and forth across, and which way the first pass went. */
    private record Across(LivingEntity foe, Vec3 way, long until) {}
    private static final Map<UUID, Across> ACROSS = new HashMap<>();

    private PassingStyle() { super(NewPowers.REDSHIFT, "redshift.heroesevolved.too_tired"); }

    @Override protected boolean canFight(ServerPlayer p) { return super.canFight(p) && !LateImages.IMAGES.spent(p) && Casts.running(p, Horizon.class) == null; }

    @Override
    protected void throwMove(ServerPlayer p, Fighter f, Move move, int level, boolean loaded) {
        double damage = (move == Move.FINISHER ? 1.3 + .2 * level : move == Move.LOW ? .9 + .15 * level : .75 + .12 * level) * (loaded ? 2 : 1);
        long now = Reserve.now(p);
        Across was = ACROSS.get(p.getUUID());
        boolean on = was != null && now < was.until && was.foe.isAlive() && was.foe.distanceToSqr(p) < 30 && move != Move.LOW;
        LivingEntity foe = on ? was.foe : StyleHits.aimed(p, REACH, 1.1);
        if (move == Move.LOW) { low(p, foe, damage); return; }
        Vec3 way = StyleHits.level(p);
        if (foe != null) {
            // First past them, then back the way they came, then through again: the line they fight along stays where it was.
            Vec3 line = on ? was.way : foe.position().subtract(p.position()).multiply(1, 0, 1);
            line = line.lengthSqr() < .01 ? way : line.normalize();
            Vec3 d = foe.position().subtract(p.position());
            way = d.dot(line) >= 0 ? line : line.scale(-1);
            ACROSS.put(p.getUUID(), new Across(foe, line, now + 30));
        }
        Casts.stop(p, Strike.class);
        Casts.start(new Strike(p, move, foe, way, damage, loaded));
    }

    /** One pass of the three. */
    private static final class Strike extends Pass {
        private final Move move;
        private final LivingEntity foe;
        private final Vec3 way;
        private final double damage;
        private final boolean loaded;
        private int at;

        Strike(ServerPlayer p, Move move, LivingEntity foe, Vec3 way, double damage, boolean loaded) {
            super(p);
            this.move = move; this.foe = foe; this.way = way; this.damage = damage; this.loaded = loaded;
            java.util.List<Vec3> via = new java.util.ArrayList<>();
            if (foe == null) via.add(p.position().add(way.scale(1.7)));
            else {
                double side = (move == Move.FINISHER ? .62 : .72) + foe.getBbWidth() * .5;
                Vec3 off = StyleHits.right(way).scale(move == Move.REAR ? side : -side).scale(p.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? 1 : -1);
                via.add(foe.position().add(off));
                via.add(foe.position().add(off.scale(.7)).add(way.scale(1.5 + foe.getBbWidth() * .4)));
            }
            Paths.Path path = Paths.walk(p, via, false, .4);
            if (path.length() < .3) path = Paths.walk(p, java.util.List.of(p.position().add(0, .01, 0)), true, .4);
            run(path, Math.max(.7, path.length() / 4.5), true);
            at = foe == null ? 2 : Math.clamp(when(path.nearest(foe.position())), 1, ticks);
            pose(p, move == Move.LEAD ? ArmPose.RS_PALM : move == Move.REAR ? ArmPose.RS_ELBOW : ArmPose.RS_SHOULDER, move == Move.FINISHER ? 15 : 11);
            sound(p, p.position(), RedshiftSounds.PASS, .6F, move == Move.LEAD ? 1.25F : move == Move.REAR ? 1.4F : 1.05F);
            show(p, Piece.RS_GUST, p.position().add(0, 1, 0), path.at(path.length()).add(0, 1, 0), 1, p, ticks);
        }
        @Override protected void went(int t, double a, double b) {
            if (t != at || foe == null || !foe.isAlive() || foe.distanceToSqr(p) > 12 + foe.getBbWidth()) return;
            // Dealt whole: a style's strike isn't grown by Level the way a move is.
            RedshiftService.strike(p, foe, damage, hand(p, move != Move.REAR));
            SlowLight.passed(p, foe); RedshiftNodes.passed(p, foe);
            if (!Casts.boss(foe) && move != Move.FINISHER) RedshiftNodes.turn(p, foe, has(p, "look_back") ? 20 : 5);
            if (move == Move.FINISHER || loaded) Casts.move(foe, way.scale(.55).add(0, .2, 0));
        }
        @Override protected boolean arrived() {
            Run.extra(p);
            if (move == Move.FINISHER) {
                DeadStop.still(p);
                Arrival.start(p, Arrival.Kind.STOP, .6, 2, null);
            } else com.jayptucker.heroesevolved.combat.PowerCombos.still(p);
            return false;
        }
    }

    /** Low: the hand down, a heel round, and their feet are gone. */
    private void low(ServerPlayer p, LivingEntity foe, double damage) {
        pose(p, ArmPose.RS_LOW, 14);
        Vec3 way = StyleHits.level(p), at = p.position().add(0, .4, 0).add(way.scale(1.2));
        show(p, Piece.RS_SWEEP, p.position(), p.position().add(way), 2.3, p, p.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? 1 : -1);
        sound(p, at, RedshiftSounds.SWING, .7F, 1.4F);
        // The heel is there when it is drawn there: down, then round.
        RedshiftService.later(p, RedshiftGeometry.SWEEP_HITS, () -> {
            for (LivingEntity t : StyleHits.foes(p, at, 2.3)) {
                RedshiftService.strike(p, t, damage, p.position().add(0, .4, 0));
                Casts.move(t, way.scale(.2).add(0, .38, 0));
                RedshiftNodes.daze(p, t, 12);
            }
        });
    }

    /** Late: they were already a step away. The one who is hit is the one who was here. */
    @Override
    protected void dodgeMove(ServerPlayer p, Fighter f, com.jayptucker.heroesevolved.combat.FightingStyles.Dodge dodge, Vec3 direction, boolean special, int level) {
        Vec3 from = p.position(), way = direction.normalize(), to = SpeedService.swept(p, way.scale(special ? 5 : 4), at -> true, true);
        Run.extra(p);
        pose(p, ArmPose.RS_LATE, 11);
        flag(p, LATE, true);
        Casts.start(later(p, 6, () -> flag(p, LATE, false)));
        show(p, Piece.RS_GUST, from.add(0, 1, 0), to.add(0, 1, 0), 1.2, p, 4);
        StyleHits.blink(p, to);
        Run.Runner r = Run.of(p);
        for (int i = 1; i <= 4; i++) r.road.step(from.lerp(to, i / 4.0), RedshiftGeometry.yaw(way), (float) (r.phase += .5), 1, false);
        r.last = to;
        StyleMotion.push(p, way.scale(.22).add(0, p.onGround() ? 0 : .1, 0));
        sound(p, to, RedshiftSounds.PASS, .8F, 1.5F);
        Press.dodge(p, null);
    }

    /** The image they hit turns teal, and runs through them to its runner. */
    @Override
    protected void onCounter(ServerPlayer p, Fighter f, DamageSource source) {
        LivingEntity foe = f.marked();
        Press.dodge(p, foe);
        Road road = Run.road(p);
        if (road != null && foe != null && !road.images.isEmpty()) {
            Road.Image hit = road.images.stream().min(java.util.Comparator.comparingDouble(i -> road.at(i.s).distanceToSqr(foe.position()))).orElseThrow();
            Vec3 at = road.at(hit.s);
            hit.struck = true;
            show(p, Piece.RS_LATE, at.add(0, 1, 0), at.add(0, 1, 0).add(at.subtract(foe.position()).multiply(1, 0, 1).normalize()), 1, null);
            if (road.images.size() > 1) road.images.remove(hit);
            Arrival.counter(p, at, 1, foe, .65, 3);
        }
        sound(p, p.position(), RedshiftSounds.LATE, .9F, 1);
        pose(p, ArmPose.RS_COUNTER, 12);
        say(p, "redshift.heroesevolved.counter");
    }

    static void letGo(ServerPlayer p) { ACROSS.remove(p.getUUID()); }
}
