package com.jayptucker.heroesevolved.shade;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.shade.ShadeService.Move;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.jayptucker.heroesevolved.shade.ShadeGeometry.*;
import static com.jayptucker.heroesevolved.shade.ShadeService.*;

/**
 * Underhand: your shadow's hand runs out over the ground to a foe's, and where they touch a hand comes up behind them and
 * strikes. Held, it waits there; from the air it comes up under you as you land; on the run it goes ahead and takes their
 * legs; sneaking it only taps a shoulder; after a dodge the two of you strike together.
 */
public final class Underhand {
    private Underhand() {}

    static boolean press(ServerPlayer p, Press how) {
        if (how == Press.AIR) { Casts.start(new Landing(p)); return true; }
        LivingEntity foe = how == Press.DODGE ? Press.evaded(p) : null;
        if (foe == null) foe = aimed(p, DARK);
        if (foe == null) {
            if (HoldThatPose.press(p)) return true;
            Vec3 at = aimedGround(p, 12);
            show(p, Piece.SHADE_SHORT, Shadows.fall(p).foot(), Shadows.toward(p, at, level(p), stretch(p), weight(p), 12).end(), 1, p);
            say(p, "shade.heroesevolved.nobody");
            return false;
        }
        Shadows.Way way = reach(p, foe);
        if (way == null) { short_(p, Shadows.fall(foe).foot()); return false; }
        if (how == Press.DODGE) { both(p, foe); return true; }
        Casts.start(new Hand(p, how, foe, way));
        return true;
    }

    /** Your fist from the front, your shadow from behind. */
    private static void both(ServerPlayer p, LivingEntity foe) {
        pose(p, ArmPose.SHADE_BOTH, 12);
        Vec3 to = foe.position().subtract(p.position()).multiply(1, 0, 1);
        if (to.length() > 2) StyleMotion.push(p, to.normalize().scale(Math.min(1.1, to.length() * .3)));
        Vec3 back = behind(foe.position(), foe.getYHeadRot(), .7);
        show(p, Piece.SHADE_RISE, back, foe.position(), 1, foe);
        Casts.start(later(p, 4, () -> {
            if (!foe.isAlive() || foe.level() != p.level()) return;
            blow(p, foe, damage(p, 3), p.position());
            blow(p, foe, damage(p, 3.5), back);
            sound(p, foe.position(), SoundEvents.PLAYER_ATTACK_STRONG, 1, .8F);
            Captives.hold(p, foe, Captives.How.ROOTED, 14);
        }));
    }

    /** One hand on its way over the ground. */
    static final class Hand extends Casts.Cast {
        private final Press how;
        private final LivingEntity foe;
        private final Shadows.Way way;
        private final int touch;
        private final double bare;
        private final Umbra.Away shadow;
        private boolean waiting, struck;
        private int since, over;

        Hand(ServerPlayer p, Press how, LivingEntity foe, Shadows.Way way) {
            super(p, NewPowers.SHADE);
            this.how = how; this.foe = foe; this.way = way;
            touch = ShadeGeometry.touch(way.total());
            shadow = Umbra.UMBRA.take(p, way.end());
            bare = shadow == null && !Umbra.UMBRA.surging(p) ? Umbra.BARE : 1;
            pose(p, how == Press.SNEAK ? ArmPose.SHADE_TAP : how == Press.SPRINT ? ArmPose.SHADE_TRIP : ArmPose.SHADE_REACH, touch + 6);
            show(p, how == Press.SPRINT ? Piece.SHADE_TRIP : Piece.SHADE_HAND, way.points().getFirst(), way.end(), 1, p, p.getId());
            sound(p, p.position(), SoundEvents.WOOL_STEP, .5F, .6F);
        }

        @Override protected boolean tick() {
            if (over > 0) return --over > 0;
            if (!foe.isAlive() || foe.level() != level) return false;
            if (age < touch) {
                if (age % 4 == 0) sound(p, way.at(crept(age, way.total())), SoundEvents.WOOL_STEP, .16F, .5F);
                return true;
            }
            if (waiting) return waits();
            if (age > touch) return false;
            // Step off the hand and it closes on nothing.
            if (Shadows.fall(foe).off(way.end()) > HALF + 1.15 + foe.getBbWidth() * .4) {
                show(p, Piece.SHADE_SHUT, way.end(), way.end().add(0, 1, 0), .8, null);
                sound(p, way.end(), SoundEvents.WOOL_HIT, .5F, 1.4F);
                return false;
            }
            switch (how) {
                case SNEAK -> { tap(); return false; }
                case SPRINT -> { trip(p, foe, damage(p, 2.5) * bare); return false; }
                default -> {
                    if (Press.held(p, Move.UNDERHAND.key)) {
                        waiting = true; since = age;
                        pose(p, ArmPose.SHADE_WAIT, WAIT + 10);
                        flag(p, WAITING, true);
                        show(p, Piece.SHADE_WAIT, foe.position(), way.points().getFirst(), 1, foe, p.getId());
                        return true;
                    }
                    strikes(1);
                    return true;
                }
            }
        }

        /** It lies in their shadow with its fingers folded, and goes where they go. */
        private boolean waits() {
            int held = age - since;
            boolean lost = Shadows.reach(p, ShadeNodes.own(p), Shadows.fall(foe), ShadeService.level(p), stretch(p) + 3, weight(p), DARK + 8) == null && ShadeNodes.byOwnLight(p, foe) == null;
            if (lost) { flag(p, WAITING, false); say(p, "shade.heroesevolved.let_go"); return false; }
            OverexertionService.drain(p, .1);
            if (Press.held(p, Move.UNDERHAND.key) && held < WAIT) return true;
            flag(p, WAITING, false); waiting = false;
            // The longer it has waited unseen, the harder it lands.
            strikes(unseen(p, foe) ? 1 + (WAITED - 1) * Math.min(1, held / (double) WAIT) : 1);
            return true;
        }

        private void strikes(double waited) {
            struck = true; over = RISE + 1;
            Vec3 back = behind(foe.position(), foe.getYHeadRot(), .55 + foe.getBbWidth() * .5);
            double g = Shadows.ground(level, back.x, foe.getY(), back.z, 1, 3);
            Vec3 at = Double.isNaN(g) ? back : new Vec3(back.x, g, back.z);
            pose(p, ArmPose.SHADE_SNAP, 10);
            show(p, Piece.SHADE_RISE, at, foe.position(), waited, foe);
            HoldThatPose.touched(p, foe.position(), damage(p, 5) * bare, foe);
            Casts.start(later(p, RISE, () -> {
                if (!foe.isAlive() || foe.level() != level) return;
                double hit = damage(p, 5) * bare * waited;
                if (has(p, "knife_in_the_back")) hit *= unseen(p, foe) ? 3 : 1.25;
                blow(p, foe, hit, at);
                Casts.move(foe, foe.position().subtract(at).multiply(1, 0, 1).normalize().scale(.22).add(0, .12, 0));
                if (has(p, "down_the_line")) line(p, foe, hit * .7);
            }));
        }

        /** Only a tap on the shoulder. */
        private void tap() {
            Vec3 back = behind(foe.position(), foe.getYHeadRot(), 1.2);
            show(p, Piece.SHADE_SHOULDER, foe.position(), back, 1, foe);
            for (LivingEntity t : StyleHits.foes(p, foe.position(), 4)) ShadeNodes.turn(p, t, t == foe ? back : foe.position(), 60, t == foe || !Casts.boss(t));
        }

        @Override protected void end() {
            flag(p, WAITING, false);
            Umbra.UMBRA.done(p, shadow, foe.level() == level ? foe.position() : way.end());
        }
        @Override protected boolean loose() { return struck; }
    }

    /** It takes their legs: down they go, and stay down a moment. */
    static void trip(ServerPlayer p, LivingEntity t, double damage) {
        Vec3 from = p.position();
        blow(p, t, damage, from);
        if (Casts.boss(t)) { StayPut.drag(p, t, 16); return; }
        Casts.move(t, from.subtract(t.position()).multiply(1, 0, 1).normalize().scale(.28).add(0, .26, 0));
        Captives.hold(p, t, Captives.How.HELD, 24);
        sound(p, t.position(), SoundEvents.PLAYER_BIG_FALL, .6F, 1.2F);
    }

    /** Down the Line: on from shadow to shadow for as long as they touch. */
    private static void line(ServerPlayer p, LivingEntity first, double damage) {
        Set<LivingEntity> done = new HashSet<>(Set.of(first, p));
        LivingEntity from = first;
        for (int i = 1; i < 8; i++) {
            Shadows.Fall a = Shadows.fall(from);
            LivingEntity at = from, next = StyleHits.foes(p, from.position(), 12).stream().filter(t -> !done.contains(t) && touch(p.level(), a, Shadows.fall(t)))
                    .min(Comparator.comparingDouble(t -> t.distanceToSqr(at))).orElse(null);
            if (next == null) return;
            done.add(next);
            LivingEntity to = next;
            Vec3 was = from.position();
            Casts.start(later(p, i * 4, () -> {
                if (!to.isAlive() || to.level() != p.level()) return;
                Vec3 back = behind(to.position(), to.getYHeadRot(), .9);
                show(p, Piece.SHADE_HAND, was, Shadows.fall(to).foot(), .6, null, p.getId());
                show(p, Piece.SHADE_RISE, back, to.position(), .8, to);
                blow(p, to, damage, back);
            }));
            from = next;
        }
    }
    /** Whether one shadow lies on another. In the dark they are all the same one, within reason. */
    public static boolean touch(net.minecraft.world.level.Level level, Shadows.Fall a, Shadows.Fall b) {
        if (!a.lies() && !b.lies()) return a.foot().distanceTo(b.foot()) < 5;
        // By moonlight they lie apart, but the ground between is as dark as they are.
        if (a.foot().distanceTo(b.foot()) < 5 && Shadows.walk(level, a.foot(), b.foot(), 1, 1, 8).lit() <= .8) return true;
        for (double k = 0; k <= 1; k += .125) if (a.off(b.foot().lerp(b.tip(), k)) < HALF * 2 || b.off(a.foot().lerp(a.tip(), k)) < HALF * 2) return true;
        return false;
    }

    /** It comes up under you as you land, fingers first. */
    static final class Landing extends Casts.Cast {
        private Umbra.Away shadow;
        Landing(ServerPlayer p) {
            super(p, NewPowers.SHADE);
            shadow = Umbra.UMBRA.take(p, p.position());
            pose(p, ArmPose.SHADE_POUNCE, 40);
            StyleMotion.cushion(p, 80);
        }
        @Override protected boolean tick() {
            if (age > 100) return false;
            if (!p.onGround() && !p.isInWater()) return true;
            double bare = shadow == null && !Umbra.UMBRA.surging(p) ? Umbra.BARE : 1;
            Vec3 at = p.position();
            pose(p, ArmPose.SHADE_LAND, 14);
            show(p, Piece.SHADE_BURST, at, at.add(0, 1, 0), LANDING, p);
            sound(p, at, SoundEvents.WARDEN_ATTACK_IMPACT, .7F, 1.4F);
            shake(p, at, 10, .3F, 8);
            for (LivingEntity t : StyleHits.foes(p, at, LANDING)) {
                blow(p, t, damage(p, 4) * bare, at);
                Casts.move(t, t.position().subtract(at).multiply(1, 0, 1).normalize().scale(.65).add(0, .5, 0));
            }
            return false;
        }
        @Override protected void end() { Umbra.UMBRA.done(p, shadow, p.position()); }
    }

    /** For the style and the Signatures: foes near {@code at}, nearest first. */
    static List<LivingEntity> near(ServerPlayer p, Vec3 at, double radius, int most) {
        return StyleHits.foes(p, at, radius).stream().sorted(Comparator.comparingDouble(t -> t.position().distanceToSqr(at))).limit(most).toList();
    }
    static boolean hunting(LivingEntity t, ServerPlayer p) { return t instanceof Mob mob && mob.getTarget() == p; }
}
