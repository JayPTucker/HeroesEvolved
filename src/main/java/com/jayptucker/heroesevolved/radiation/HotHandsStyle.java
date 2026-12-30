package com.jayptucker.heroesevolved.radiation;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.ComboStyle;
import com.jayptucker.heroesevolved.combat.FightingStyles.Dodge;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.radiation.RadiationMoves.*;

/**
 * Hot Hands: every blow gets rid of a little of it, and now it's theirs. The push is one flat hand to the chest; the slap is the other,
 * back across; and then both, with their whole weight behind them. Low, it's a hand on a shin. Each leaves its print. The dodge is the
 * Side Vent: it goes out of one side of them, and they go the other way. The counter is Hold This: they take the fist in an open hand,
 * and whoever threw it has had all five.
 */
public final class HotHandsStyle extends ComboStyle {
    public static final HotHandsStyle STYLE = new HotHandsStyle();
    private static final int STRIKE = 3, SIDE = 5;
    private HotHandsStyle() { super(ModAbilities.RADIATION_ID, "radiation.heroesevolved.too_tired"); }

    @Override protected boolean canFight(ServerPlayer p) { return super.canFight(p) && !Core.kneeling(p) && !RadiationService.voluntary(p); }

    @Override protected void throwMove(ServerPlayer p, Fighter f, Move move, int level, boolean loaded) {
        LivingEntity t = loaded && f.marked() != null && f.marked().distanceTo(p) < 5 ? f.marked() : StyleHits.aimed(p, 3.3, .7);
        Vents.Vent v = new Vents.Vent(p, STRIKE);
        pose(p, switch (move) { case LEAD -> ArmPose.RAD_PUSH; case REAR -> ArmPose.RAD_SLAP; case FINISHER -> ArmPose.RAD_BOTH; case LOW -> ArmPose.RAD_SHIN; }, move == Move.FINISHER ? 14 : 10);
        StyleHits.sound(p, SoundEvents.PLAYER_ATTACK_WEAK, .6F, move == Move.FINISHER ? .7F : 1);
        if (t == null) return;
        if (Core.counts(p, t)) Core.fought(p);
        double hot = 1 + .5 * v.hot(), damage = switch (move) { case LEAD -> .8 + .12 * level; case REAR -> .85 + .13 * level; case FINISHER -> 1.4 + .22 * level; case LOW -> 1.1 + .16 * level; } * hot * (loaded ? 1.6 : 1);
        Vec3 way = StyleHits.level(p), at = t.position().add(0, t.getBbHeight() * (move == Move.LOW ? .2 : .66), 0).subtract(way.scale(t.getBbWidth() * .5));
        StyleHits.hurt(p, t, (float) damage);
        RadiationSickness.add(t, p, move == Move.FINISHER ? 2 : 1);
        if (!Casts.boss(t)) StyleHits.shove(t, switch (move) {
            case LEAD -> way.scale(.16).add(0, .04, 0);
            case REAR -> StyleHits.right(way).scale(-.22).add(0, .05, 0);
            case FINISHER -> way.scale(.85).add(0, .28, 0);
            case LOW -> way.scale(-.1).add(0, .16, 0);
        });
        if (move == Move.LOW) t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 24, 2, false, false));
        show(p, Piece.RAD_PRINT, at, at.add(way), move == Move.FINISHER ? 1.4 : .8, t);
        StyleHits.sound(p, at, SoundEvents.FIRE_EXTINGUISH, .35F, 1.5F);
        StyleHits.sound(p, at, move == Move.FINISHER ? SoundEvents.PLAYER_ATTACK_STRONG : SoundEvents.PLAYER_ATTACK_NODAMAGE, 1, .8F);
    }

    /** Out of one side, and off the other way. */
    @Override protected void dodgeMove(ServerPlayer p, Fighter f, Dodge dodge, Vec3 direction, boolean special, int level) {
        StyleMotion.dash(p, direction.scale(special ? .95 : .8), special ? .3 : .12, 5, special ? 10 : 8, false, false);
        pose(p, dodge == Dodge.LEFT ? ArmPose.RAD_SIDE_LEFT : dodge == Dodge.RIGHT ? ArmPose.RAD_SIDE_RIGHT : ArmPose.RAD_THROW_OPEN, 10);
        Vents.Vent v = new Vents.Vent(p, SIDE);
        Vec3 from = p.position().add(0, 1.1, 0), to = from.subtract(direction.scale(2.6));
        Vents.land(v, Vents.cone(p, from, direction.scale(-1), 2.6, .6), .35, 1, Vents.along(direction.scale(-1), .5, .12));
        show(p, Piece.RAD_CONE, from.subtract(direction.scale(.3)), to, 1.1, null, 4);
        StyleHits.sound(p, SoundEvents.FIRECHARGE_USE, .6F, 1.2F);
        Press.dodge(p, null);
    }
    /** Hold This. */
    @Override protected void onCounter(ServerPlayer p, Fighter f, DamageSource source) {
        LivingEntity t = f.marked();
        Press.dodge(p, t);
        if (t != null && t.distanceToSqr(p) < 36) {
            RadiationSickness.give(t, p, RadiationSickness.DEEPEST);
            show(p, Piece.RAD_PRINT, t.getBoundingBox().getCenter(), RadiationGeometry.palms(p, 1), 1.2, t);
        }
        pose(p, ArmPose.RAD_TAKE, 14);
        StyleHits.sound(p, SoundEvents.FIRE_EXTINGUISH, .8F, .8F);
        say(p, "radiation.heroesevolved.hold_this");
    }
}
