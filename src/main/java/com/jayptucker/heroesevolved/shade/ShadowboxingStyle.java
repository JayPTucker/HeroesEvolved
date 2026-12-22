package com.jayptucker.heroesevolved.shade;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.ComboStyle;
import com.jayptucker.heroesevolved.combat.FightingStyles.Dodge;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;

/**
 * Shadowboxing: you box with their shadow. The jab stops a hand's width short of the face and the head snaps round all the
 * same; the cross goes low, at the shadow lying at their feet; and at the third your open hand lifts, and their own shadow
 * gets up behind them and hits them with it. The dodge is Duck: flat into your own shadow, and up to one side of the blow.
 */
public final class ShadowboxingStyle extends ComboStyle {
    public static final ShadowboxingStyle STYLE = new ShadowboxingStyle();
    public static final double REACH = 3.4;

    private ShadowboxingStyle() { super(NewPowers.SHADE, "shade.heroesevolved.too_tired"); }

    @Override protected boolean canFight(ServerPlayer p) { return super.canFight(p) && !Umbra.UMBRA.spent(p) && !Under.is(p) && !Scout.out(p); }

    /** Twice as far with the shadow standing up. */
    static double reach(ServerPlayer p) { return REACH * (Umbra.UMBRA.surging(p) ? 2 : 1); }

    /** Whoever stands in front, or whose shadow does. */
    private static LivingEntity target(ServerPlayer p) {
        double reach = reach(p);
        LivingEntity foe = StyleHits.aimed(p, reach + 1, .9);
        if (foe != null) return foe;
        Vec3 look = StyleHits.level(p), at = p.position().add(look.scale(reach * .6));
        return StyleHits.foes(p, p.position(), reach + 4).stream().filter(t -> {
            Vec3 to = t.position().subtract(p.position()).multiply(1, 0, 1);
            return to.length() < reach + t.getBbWidth() && to.normalize().dot(look) > .55 || Shadows.fall(t).lies() && Shadows.fall(t).off(at) < .9;
        }).filter(t -> StyleHits.exposed(p, p.getEyePosition(), Casts.centre(t))).min(Comparator.comparingDouble(t -> t.distanceToSqr(p))).orElse(null);
    }

    @Override
    protected void throwMove(ServerPlayer p, Fighter f, Move move, int level, boolean loaded) {
        pose(p, switch (move) { case LEAD -> ArmPose.SHADE_JAB; case REAR -> ArmPose.SHADE_CROSS; case FINISHER -> ArmPose.SHADE_LIFT; case LOW -> ArmPose.SHADE_SCYTHE; }, move == Move.FINISHER ? 15 : 10);
        LivingEntity foe = target(p);
        Vec3 look = StyleHits.level(p), fist = StyleHits.hand(p, 1, move != Move.LEAD);
        double strength = (loaded ? 2 : 1) * (Umbra.UMBRA.surging(p) ? 1.35 : 1);
        ShadeService.show(p, Piece.SHADE_PUNCH, fist, foe == null ? fist.add(look.scale(1.6)) : Casts.centre(foe), 1, foe == null ? p : foe, move.ordinal());
        StyleHits.sound(p, SoundEvents.PLAYER_ATTACK_WEAK, .6F, move == Move.LEAD ? 1.3F : 1);
        if (foe == null) return;
        Vec3 back = ShadeGeometry.behind(foe.position(), foe.getYHeadRot(), .8 + foe.getBbWidth() * .4);
        switch (move) {
            case LEAD, REAR -> {
                hit(p, foe, (.75 + .12 * level) * strength, p.position());
                if (move == Move.REAR) Casts.move(foe, look.scale(.08));
            }
            case FINISHER -> {
                // Their shadow gets up behind them, and the blow comes from there: always toward you.
                ShadeService.show(p, Piece.SHADE_RISE, back, foe.position(), 1.2, foe);
                Casts.start(ShadeService.later(p, 4, () -> {
                    if (!foe.isAlive() || foe.level() != p.level()) return;
                    hit(p, foe, (1.4 + .22 * level) * strength, back);
                    Casts.move(foe, foe.position().subtract(back).multiply(1, 0, 1).normalize().scale(.34).add(0, .2, 0));
                    StyleHits.sound(p, foe.position(), SoundEvents.PLAYER_ATTACK_STRONG, .9F, .7F);
                }));
            }
            case LOW -> {
                for (LivingEntity t : StyleHits.foes(p, p.position().add(look.scale(1.4)), 2.6)) {
                    hit(p, t, (.9 + .15 * level) * strength, p.position());
                    Casts.move(t, look.scale(.12).add(0, .36, 0));
                }
            }
        }
    }

    /** Dealt whole: a style's strike isn't grown by Level the way a move is. */
    private static void hit(ServerPlayer p, LivingEntity t, double damage, Vec3 from) {
        boolean unseen = ShadeService.unseen(p, t);
        ShadeNodes.before(p, t, unseen);
        StyleHits.hurt(p, t, (float) damage);
        Vec3 out = from.subtract(t.position()).multiply(1, 0, 1).normalize();
        ShadeService.answer(p, Casts.centre(t).add(out.scale(t.getBbWidth() * .5)).add(0, t.getBbHeight() * .25, 0), out, .5);
        ShadeNodes.after(p, t, unseen);
    }

    /** Duck: flat, and up to one side of it. */
    @Override
    protected void dodgeMove(ServerPlayer p, Fighter f, Dodge dodge, Vec3 direction, boolean special, int level) {
        Vec3 from = p.position(), to = SpeedService.swept(p, direction.normalize().scale(special ? 4.6 : 4), at -> true, true);
        pose(p, ArmPose.SHADE_DUCK, 12);
        ShadeService.show(p, Piece.SHADE_DUCK, from, to, 1, p);
        StyleHits.blink(p, to);
        StyleMotion.push(p, direction.normalize().scale(.16).add(0, p.onGround() ? 0 : .08, 0));
        StyleHits.sound(p, SoundEvents.WOOL_BREAK, .8F, .6F);
        Press.dodge(p, null);
    }

    /** They lean over the shadow, looking for you: a hand comes up out of it, under the chin. */
    @Override
    protected void onCounter(ServerPlayer p, Fighter f, DamageSource source) {
        LivingEntity foe = f.marked();
        Press.dodge(p, foe);
        pose(p, ArmPose.SHADE_UPPERCUT, 13);
        if (foe != null) {
            ShadeService.show(p, Piece.SHADE_UPPERCUT, foe.position(), Casts.centre(foe), 1, foe);
            hit(p, foe, 2.5 + .3 * ShadeService.level(p) / 6.0, foe.position().add(0, -1, 0));
            Casts.move(foe, new Vec3(0, .42, 0));
            Captives.hold(p, foe, Captives.How.ROOTED, 12);
        }
        say(p, "shade.heroesevolved.counter");
    }
}
