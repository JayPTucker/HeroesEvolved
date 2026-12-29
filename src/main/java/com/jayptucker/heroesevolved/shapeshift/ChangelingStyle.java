package com.jayptucker.heroesevolved.shapeshift;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.ComboStyle;
import com.jayptucker.heroesevolved.combat.FightingStyles.Dodge;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.shapeshift.PartKind.Slot;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import com.jayptucker.heroesevolved.time.SpaceTimeService;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * Changeling: every strike's a different animal. The <b>paw</b>, a fast slap that turns their head; the <b>claw</b>, down across them; the
 * <b>hoof</b>, which puts them on their back; and low, the <b>tail</b>, which takes their feet away. If they've got a real arm or real legs
 * on already, it's those. The dodge is <b>Go Small</b>: a cat, for half a second, straight between their legs. The counter's <b>Come Up
 * Big</b>: they were small, right behind them, and now they're a bear.
 */
public final class ChangelingStyle extends ComboStyle {
    public static final ChangelingStyle STYLE = new ChangelingStyle();
    public static final double REACH = 3.6, TAIL = 3.2, BEAR = 4;
    public static final int SMALL = 10;
    private static final ShapeshiftForm CAT = ShapeshiftForm.of(EntityType.CAT), WOLF = ShapeshiftForm.of(EntityType.WOLF), HORSE = ShapeshiftForm.of(EntityType.HORSE), BEAR_FORM = ShapeshiftForm.of(EntityType.POLAR_BEAR);

    private ChangelingStyle() { super(ModAbilities.SHAPESHIFTING_ID, "shapeshift.heroesevolved.too_tired"); }

    /** A beast without hands has its own way of fighting: this is for whoever's still mostly themselves. */
    @Override protected boolean canFight(ServerPlayer p) { return super.canFight(p) && ShapeshiftService.hands(p) && !Parts.PARTS.spent(p) && Casts.running(p, ShapeMoves.Hands.class) == null; }

    @Override protected void throwMove(ServerPlayer p, Fighter f, Move move, int level, boolean loaded) {
        if (loaded) { bear(p, level); return; }
        switch (move) {
            case LEAD -> paw(p, level);
            case REAR -> claw(p, level);
            case FINISHER -> hoof(p, level);
            case LOW -> tail(p, level);
        }
    }
    /** With what they've got on there, if it's anything; or this, for a moment, and it doesn't count as one of the few they can wear. */
    private static void land(ServerPlayer p, LivingEntity t, Slot slot, PartKind kind, double damage, Vec3 way) {
        Parts.Worn real = Parts.PARTS.worn(p, slot);
        if (real != null && !real.lent) { ShapeMoves.blow(p, t, real, damage, way); return; }
        StyleHits.hurt(p, t, (float) damage);
        // A slap, not a shove: they stay near enough for the next one.
        if (!Casts.boss(t) && t.isAlive()) StyleHits.shove(t, way.scale(1.5).add(0, .08, 0));
        Vec3 at = PartGeometry.on(t, p.position());
        ShapeMoves.show(p, Piece.SHIFT_BLOW, at, at.add(way), .6 + damage / 14, null, kind.ordinal());
        ShapeMoves.herd(p, t);
    }
    private static void wear(ServerPlayer p, Slot slot, ShapeshiftForm form, PartKind kind) { Parts.PARTS.flash(p, slot, form, kind, 12); }

    /** In after them, unless they're near enough already. */
    private static void step(ServerPlayer p) {
        LivingEntity t = StyleHits.aimed(p, REACH + 1.4, .7);
        if (t != null && t.distanceTo(p) > 1.9 && p.onGround()) StyleMotion.push(p, StyleHits.level(p).scale(.24).add(0, p.getDeltaMovement().y, 0));
    }
    private void paw(ServerPlayer p, int level) {
        wear(p, Slot.ARM, CAT, PartKind.CLAW);
        pose(p, ArmPose.SHIFT_PAW, 9);
        step(p);
        LivingEntity t = StyleHits.aimed(p, REACH, .6);
        StyleHits.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, .7F, 1.6F);
        if (t == null) return;
        Vec3 way = StyleHits.level(p), side = StyleHits.right(way);
        land(p, t, Slot.ARM, PartKind.CLAW, .8 + .2 * level, way.scale(.12).add(side.scale(-.1)));
        if (t instanceof Mob mob && !Casts.boss(mob)) { mob.setYRot(mob.getYRot() + 50); mob.setYHeadRot(mob.getYHeadRot() + 70); mob.getNavigation().stop(); }
    }
    private void claw(ServerPlayer p, int level) {
        wear(p, Slot.ARM, WOLF, PartKind.CLAW);
        pose(p, ArmPose.SHIFT_RAKE, 10);
        step(p);
        LivingEntity t = StyleHits.aimed(p, REACH, .7);
        StyleHits.sound(p, SoundEvents.PLAYER_ATTACK_STRONG, .8F, 1.2F);
        if (t == null) return;
        land(p, t, Slot.ARM, PartKind.CLAW, 1 + .3 * level, StyleHits.level(p).scale(.2));
        ShapeMoves.Cut.on(p, t, Math.max(1, level / 2));
    }
    private void hoof(ServerPlayer p, int level) {
        wear(p, Slot.LEGS, HORSE, PartKind.HOOVES);
        pose(p, ArmPose.SHIFT_HOOF, 14);
        StyleMotion.push(p, StyleHits.level(p).scale(.3).add(0, Math.min(0, p.getDeltaMovement().y), 0));
        LivingEntity t = StyleHits.aimed(p, REACH + .6, .8);
        StyleHits.sound(p, SoundEvents.HORSE_LAND, 1, .8F);
        if (t == null) return;
        Vec3 way = StyleHits.level(p);
        land(p, t, Slot.LEGS, PartKind.HOOVES, 1.6 + .5 * level, way.scale(.8));
        if (!Casts.boss(t) && t.isAlive()) { Casts.hurl(p, t, way.scale(.95).add(0, .36, 0), 1 + .3 * level); if (t instanceof Mob) ShapeshiftTricks.hush(t, 16); }
        CameraShakePayload.sendAround(p.serverLevel(), t.position(), 8, .2F, 5);
    }
    private void tail(ServerPlayer p, int level) {
        pose(p, ArmPose.SHIFT_TAIL, 14);
        StyleHits.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1, .7F);
        for (LivingEntity t : StyleHits.foes(p, p.position().add(0, .4, 0), TAIL)) {
            StyleHits.hurt(p, t, .8F + .25F * level);
            if (Casts.boss(t)) continue;
            StyleHits.shove(t, ShapeMoves.away(p.position(), t.position(), StyleHits.level(p)).scale(.25).add(0, .34, 0));
            t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 24, 3, false, false), p);
        }
        ShapeMoves.show(p, Piece.SHIFT_SWISH, p.position().add(0, .35, 0), p.position().add(StyleHits.level(p)), TAIL, p);
    }
    /** Come Up Big. */
    private void bear(ServerPlayer p, int level) {
        Parts.PARTS.grown(p);
        Parts.PARTS.flash(p, Slot.ARM, BEAR_FORM, PartKind.CLAW, 16);
        Parts.PARTS.both(p, 16);
        Parts.PARTS.size(p, .32, 14);
        pose(p, ArmPose.SHIFT_BEAR, 16);
        StyleHits.sound(p, SoundEvents.POLAR_BEAR_WARNING, 1.2F, .8F);
        LivingEntity t = ShapeMoves.ahead(p, BEAR, 1);
        if (t == null) return;
        Vec3 way = ShapeMoves.away(p.position(), t.position(), StyleHits.level(p));
        land(p, t, Slot.ARM, PartKind.CLAW, 2 + .5 * level, way.scale(.6));
        ShapeMoves.Cut.on(p, t, level);
        if (!Casts.boss(t) && t.isAlive()) Casts.hurl(p, t, way.scale(1.05).add(0, .3, 0), 1.5);
        CameraShakePayload.sendAround(p.serverLevel(), t.position(), 12, .35F, 7);
    }

    /** Go Small: down, through, and out the other side. */
    @Override protected void dodgeMove(ServerPlayer p, Fighter f, Dodge dodge, Vec3 direction, boolean special, int level) {
        Parts.PARTS.small(p, SMALL);
        Parts.PARTS.size(p, -.55, SMALL);
        StyleMotion.dash(p, direction.scale(special ? 1.15 : .95), .04, 5, 8, false, false);
        Press.dodge(p, null);
        pose(p, switch (dodge) { case LEFT -> ArmPose.SHIFT_SMALL_LEFT; case RIGHT -> ArmPose.SHIFT_SMALL_RIGHT; default -> ArmPose.SHIFT_SMALL; }, SMALL + 2);
        StyleHits.sound(p, SoundEvents.CAT_STRAY_AMBIENT, .5F, 1.5F);
        StyleHits.sound(p, SoundEvents.ARMOR_EQUIP_LEATHER.value(), .7F, 1.6F);
    }
    /** Between their legs, and round behind them, if there's anywhere to stand. */
    @Override protected void onCounter(ServerPlayer p, Fighter f, DamageSource source) {
        LivingEntity foe = source.getEntity() instanceof LivingEntity t && t != p ? t : null;
        Press.dodge(p, foe);
        if (foe != null && foe.distanceToSqr(p) < 20 && source.getDirectEntity() == foe) {
            Vec3 facing = Vec3.directionFromRotation(0, foe.getYRot());
            for (Vec3 way : List.of(facing.scale(-1), StyleHits.right(facing), StyleHits.right(facing).scale(-1))) {
                Vec3 at = StyleOps.ground(p.serverLevel(), foe.position().add(way.scale((foe.getBbWidth() + p.getBbWidth()) * .5 + .8)).add(0, .6, 0));
                if (Math.abs(at.y - foe.getY()) > 1.2 || !SpaceTimeService.safe(p, at)) continue;
                StyleMotion.push(p, Vec3.ZERO);
                Vec3 look = foe.getBoundingBox().getCenter().subtract(at.add(0, 1.6, 0));
                float yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
                p.teleportTo(p.serverLevel(), at.x, at.y, at.z, yaw, 5);
                p.absMoveTo(at.x, at.y, at.z, yaw, 5);
                break;
            }
        }
        ShapeMoves.say(p, "shapeshift.heroesevolved.come_up_big");
    }
}
