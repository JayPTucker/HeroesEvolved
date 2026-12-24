package com.jayptucker.heroesevolved.duplication;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.ComboStyle;
import com.jayptucker.heroesevolved.combat.FightingStyles.Dodge;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.duplication.DuplicationService.guest;
import static com.jayptucker.heroesevolved.duplication.DuplicationService.show;

/**
 * Tag: every blow is handed on. They jab; one of them steps out through their shoulder with a hook; they go over its bent
 * back with a heel. Then there is only one of them again, standing where the last blow landed. The dodge is Either Side:
 * they go round both sides of it. The counter is Caught Between: they come back together a little early.
 */
public final class TagStyle extends ComboStyle {
    public static final TagStyle STYLE = new TagStyle();

    private TagStyle() { super(NewPowers.DUPLICATION, "duplication.heroesevolved.too_tired"); }

    @Override protected boolean canFight(ServerPlayer p) { return super.canFight(p) && Casts.running(p, AllTogether.Lift.class) == null && Casts.running(p, ChangePlaces.Through.class) == null; }

    @Override
    protected void throwMove(ServerPlayer p, Fighter f, Move move, int level, boolean loaded) {
        Selves.of(p).handsAt = now(p);
        LivingEntity foe = loaded && f.marked() != null && f.marked().distanceTo(p) < 6 ? f.marked() : StyleHits.aimed(p, 3.6, .75);
        Vec3 at = p.position(), way = foe == null ? StyleHits.level(p) : foe.position().subtract(at).multiply(1, 0, 1).normalize(), right = StyleHits.right(way);
        double damage = switch (move) { case LEAD -> .75 + .11 * level; case REAR -> .8 + .13 * level; case FINISHER -> 1.35 + .24 * level; case LOW -> 1.2 + .2 * level; };
        if (loaded) damage *= 1.8;
        switch (move) {
            case LEAD -> DuplicationService.pose(p, ArmPose.DUP_JAB, 10);
            // Out through the shoulder, and it is that one's blow. They are already bending for the next.
            case REAR -> { DuplicationService.pose(p, ArmPose.DUP_HAND_ON, 12); guest(p, at.add(way.scale(.2)), at.add(way.scale(.95)).add(right.scale(.6)), 0, ArmPose.DUP_HOOK, 13, 0); }
            case FINISHER -> {
                DuplicationService.pose(p, ArmPose.DUP_HEEL, 16);
                guest(p, at.add(way.scale(.8)), at.add(way.scale(.85)), 0, ArmPose.DUP_BENT, 13, 0);
                StyleMotion.dash(p, way.scale(.34), .3, 3, 8, false, false);
            }
            case LOW -> { DuplicationService.pose(p, ArmPose.DUP_LOW, 14); guest(p, at.add(right.scale(-.4)), at.add(way.scale(.7)).add(right.scale(-.9)), 0, ArmPose.DUP_LOW, 13, 0); }
        }
        StyleHits.sound(p, SoundEvents.PLAYER_ATTACK_WEAK, .7F, move == Move.FINISHER ? .7F : 1.1F);
        StyleHits.sound(p, SoundEvents.BOOK_PAGE_TURN, .5F, 1.6F);
        if (foe == null) return;
        LivingEntity t = foe;
        double hurt = damage;
        Vec3 stood = t.getDeltaMovement();
        int n = Hands.strike(p, t, hurt, move == Move.FINISHER ? 1.05 : .7);
        if (move == Move.FINISHER) Casts.move(t, way.scale(.7).add(0, .24, 0));
        else if (move == Move.LOW) { Casts.move(t, new Vec3(0, .22, 0)); Captives.hold(p, t, Captives.How.ROOTED, 14); }
        else Casts.move(t, new Vec3(stood.x * .5, Math.min(.06, Math.max(0, stood.y)), stood.z * .5));
        StyleHits.sound(p, Casts.centre(t), n > 1 ? SoundEvents.PLAYER_ATTACK_STRONG : SoundEvents.PLAYER_ATTACK_NODAMAGE, 1, .9F);
    }

    /** The blow comes straight down the middle, and they go round both sides of it: one again behind, up to four blocks off. */
    @Override
    protected void dodgeMove(ServerPlayer p, Fighter f, Dodge dodge, Vec3 direction, boolean special, int level) {
        Press.dodge(p, null);
        LivingEntity foe = dodge == Dodge.BACK ? null : ahead(p);
        Vec3 at = p.position(), way = StyleHits.level(p), right = StyleHits.right(way);
        double side = dodge == Dodge.LEFT ? -1 : dodge == Dodge.RIGHT ? 1 : p.getRandom().nextBoolean() ? 1 : -1;
        DuplicationService.mine(p, side > 0 ? ArmPose.DUP_SIDE_RIGHT : ArmPose.DUP_SIDE_LEFT, 12);
        if (foe == null) {
            StyleMotion.dash(p, direction.scale(special ? .64 : .56), .08, 5, 8, false, false);
            Vec3 to = at.add(direction.normalize().scale(3.4));
            guest(p, at.subtract(StyleHits.right(direction.normalize()).scale(.9 * side)), to, 0, side > 0 ? ArmPose.DUP_SIDE_LEFT : ArmPose.DUP_SIDE_RIGHT, 10, 0);
        } else {
            Casts.start(new EitherSide(p, foe, side));
            Vec3 way2 = foe.position().subtract(at).multiply(1, 0, 1).normalize(), wide = StyleHits.right(way2).scale(-side * (foe.getBbWidth() * .5 + .7));
            Vec3 mid = foe.position().add(wide), to = foe.position().add(way2.scale(foe.getBbWidth() * .5 + 1.2));
            guest(p, at, mid, .05, side > 0 ? ArmPose.DUP_SIDE_LEFT : ArmPose.DUP_SIDE_RIGHT, 6, 0);
            guest(p, mid, to, .05, side > 0 ? ArmPose.DUP_SIDE_LEFT : ArmPose.DUP_SIDE_RIGHT, 6, 4);
        }
        StyleHits.sound(p, SoundEvents.BOOK_PAGE_TURN, 1, 1.5F);
        StyleHits.sound(p, SoundEvents.PLAYER_ATTACK_NODAMAGE, .5F, .8F);
    }
    private static LivingEntity ahead(ServerPlayer p) {
        LivingEntity best = null;
        double least = 4.4 * 4.4;
        Vec3 way = StyleHits.level(p);
        for (LivingEntity t : StyleHits.foes(p, p.position().add(0, 1, 0), 4.6)) {
            Vec3 to = t.position().subtract(p.position()).multiply(1, 0, 1);
            if (to.lengthSqr() < least && to.normalize().dot(way) > .4) { least = to.lengthSqr(); best = t; }
        }
        return best;
    }

    static final class EitherSide extends Casts.Cast {
        private static final int TICKS = 7;
        private final Vec3 from, by, to;
        EitherSide(ServerPlayer p, LivingEntity foe, double side) {
            super(p, NewPowers.DUPLICATION);
            from = p.position();
            Vec3 way = foe.position().subtract(from).multiply(1, 0, 1);
            way = way.lengthSqr() < 1e-3 ? StyleHits.level(p) : way.normalize();
            double wide = foe.getBbWidth() * .5;
            by = foe.position().add(StyleHits.right(way).scale(side * (wide + 1.5)));
            to = foe.position().add(way.scale(wide + 1.2));
        }
        private Vec3 along(double t) { double u = 1 - t; return from.scale(u * u).add(by.scale(2 * u * t)).add(to.scale(t * t)); }
        @Override protected boolean tick() {
            Vec3 step = along(age / (double) TICKS).subtract(along((age - 1) / (double) TICKS));
            StyleMotion.push(p, new Vec3(step.x, p.onGround() ? -.08 : Math.min(0, p.getDeltaMovement().y), step.z));
            p.resetFallDistance();
            if (age < TICKS) return true;
            StyleMotion.push(p, step.scale(.3));
            return false;
        }
    }

    @Override protected int evadeTicks(boolean special) { return EVADE_TICKS + 1; }

    /** Caught Between: together again a little early, with whoever swung still in the middle. */
    @Override
    protected void onCounter(ServerPlayer p, Fighter f, DamageSource source) {
        LivingEntity foe = f.marked();
        Press.dodge(p, foe);
        DuplicationService.mine(p, ArmPose.DUP_MEET, 14);
        say(p, "duplication.heroesevolved.counter");
        if (foe == null || foe.distanceTo(p) > 7) return;
        Vec3 way = foe.position().subtract(p.position()).multiply(1, 0, 1).normalize(), far = foe.position().add(way.scale(foe.getBbWidth() * .5 + 1.6));
        guest(p, far, foe.position().add(way.scale(foe.getBbWidth() * .5 + .45)), 0, ArmPose.DUP_MEET, 12, 0);
        DuplicationService.after(p, 4, () -> {
            if (!foe.isAlive()) return;
            Casts.hurt(p, foe, 2 + .35 * DuplicationService.level(p) * .5);
            Hands.fan(p, foe, 2, 2, 1.1, p.position());
            Captives.hold(p, foe, Captives.How.HELD, 16);
            show(p, Piece.DUP_HOME, far, p.position(), .7, p, 0);
            StyleHits.sound(p, Casts.centre(foe), SoundEvents.PLAYER_ATTACK_CRIT, 1, .8F);
        });
    }
}
