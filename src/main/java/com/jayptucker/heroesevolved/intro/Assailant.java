package com.jayptucker.heroesevolved.intro;

import com.jayptucker.heroesevolved.newpower.Casts;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;

/**
 * Whoever an awakening's blow comes from, played on the scene's own clock: the one who was about to end it steps up and
 * swings, slowly, and it lands on the tick the scene says; one with a bow looses one last arrow that gets there then. Only
 * mobs are moved. A player who was attacking is looked at, and answered, but never made to do anything.
 */
public final class Assailant {
    /** Closer than this it swings; further off, one with a bow shoots. */
    private static final double NEAR = 6;
    /** How long an arrow is in the air, and how long before the blow lands the arm goes. */
    private static final int FLIES = 6, SWINGS = 3;

    /** Who, or null when nobody is there. */
    public final LivingEntity body;
    /** What is about to go off instead of a swing, or null. */
    public final Entity bomb;
    private AbstractArrow arrow;

    private Assailant(LivingEntity body, Entity bomb) { this.body = body; this.bomb = bomb; }

    /** The one to fear most: what is about to go off if that is the danger, else whoever last hurt them, else the nearest. */
    public static Assailant of(AwakeningScene.Who who, double radius) {
        LivingEntity saved = who.saved();
        if (who.peril() == Danger.Peril.BLAST) {
            Entity bomb = Danger.explosives(saved.level(), saved.position(), 10).stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(saved))).orElse(null);
            if (bomb != null) return new Assailant(bomb instanceof LivingEntity t ? t : null, bomb);
        }
        List<LivingEntity> threats = who.threats(radius);
        LivingEntity last = saved.getLastHurtByMob();
        if (last != null && threats.contains(last)) return new Assailant(last, null);
        return new Assailant(threats.stream().filter(t -> who.danger() || t instanceof Mob m && m.getTarget() == saved)
                .min(Comparator.comparingDouble(t -> t.distanceToSqr(saved))).orElse(null), null);
    }

    public boolean here() { return body != null && body.isAlive() && !body.isRemoved(); }
    /** Where it is coming from: its eyes, the bomb's middle, or null. */
    public Vec3 from() { return here() ? body.getEyePosition() : bomb != null && bomb.isAlive() ? bomb.getBoundingBox().getCenter() : null; }
    /** Whether it is far enough off that what comes is a shot. */
    public boolean shoots(LivingEntity at) { return here() && body.distanceTo(at) > NEAR && body.getMainHandItem().getItem() instanceof ProjectileWeaponItem; }
    /** The arrow it loosed, while that is still in the air, or null. */
    public AbstractArrow arrow() { return arrow != null && arrow.isAlive() ? arrow : null; }

    /** One tick of its blow at {@code at}, which lands on {@code lands}. */
    public void comes(ServerPlayer owner, LivingEntity at, int age, int lands) { comes(owner, at.position(), at.getBbHeight(), age, lands); }

    public void comes(ServerPlayer owner, Vec3 at, double tall, int age, int lands) {
        if (!here() || !(body instanceof Mob mob) || bomb != null || age > lands) return;
        Vec3 away = mob.position().subtract(at).multiply(1, 0, 1);
        double off = away.length();
        mob.getNavigation().stop();
        mob.getLookControl().setLookAt(at.x, at.y + tall * .8, at.z, 60, 60);
        if (off > NEAR) {
            if (age == lands - FLIES && mob.getMainHandItem().getItem() instanceof ProjectileWeaponItem) shot(owner, mob, at.add(0, tall * .62, 0));
            return;
        }
        // Up to arm's length over the last moments, and no nearer.
        double stands = 1.15 + mob.getBbWidth() / 2;
        if (age >= lands - 16 && off > stands + .1 && !Casts.boss(mob)) {
            Vec3 step = away.scale(-1 / off).scale(Math.min(.3, (off - stands) / Math.max(1, lands - SWINGS - age)));
            mob.setDeltaMovement(step.x, mob.getDeltaMovement().y, step.z);
            mob.hurtMarked = true;
        }
        if (age == lands - SWINGS) mob.swing(InteractionHand.MAIN_HAND, true);
    }

    /** An arrow that can hurt nobody, on its way to {@code at} in {@link #FLIES} ticks. */
    private void shot(ServerPlayer owner, Mob mob, Vec3 at) {
        ServerLevel level = owner.serverLevel();
        Vec3 from = mob.getEyePosition().add(0, -.1, 0);
        // (Theirs, not the archer's: what holds the danger off would hang any other shot in the air.)
        arrow = new Arrow(level, owner, new ItemStack(Items.ARROW), null);
        arrow.setPos(from.x, from.y, from.z);
        arrow.setBaseDamage(0);
        arrow.setNoGravity(true);
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        Vec3 v = at.subtract(from).scale(1.0 / FLIES);
        arrow.shoot(v.x, v.y, v.z, (float) v.length(), 0);
        level.addFreshEntity(arrow);
        mob.swing(InteractionHand.MAIN_HAND, true);
        level.playSound(null, from.x, from.y, from.z, net.minecraft.sounds.SoundEvents.SKELETON_SHOOT, net.minecraft.sounds.SoundSource.HOSTILE, 1, 1);
    }

    /** One tick of a mob backing off from {@code from}, its eyes still on it. */
    public static void backs(LivingEntity t, Vec3 from, double pace) {
        if (!(t instanceof Mob mob) || !t.isAlive() || Casts.boss(t)) return;
        Vec3 away = mob.position().subtract(from).multiply(1, 0, 1);
        away = away.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : away.normalize();
        mob.getNavigation().stop();
        mob.setDeltaMovement(away.x * pace, mob.getDeltaMovement().y, away.z * pace);
        mob.hurtMarked = true;
        mob.getLookControl().setLookAt(from.x, from.y + 1.3, from.z, 60, 60);
    }

    /** One tick of a mob that wants nothing more to do with whoever is at {@code from}. A boss, a player and anything that can't run stay. */
    public static void flees(LivingEntity t, Vec3 from, long now) {
        if (!(t instanceof Mob mob) || !t.isAlive() || Casts.boss(t)) return;
        if (mob.getTarget() != null) mob.setTarget(null);
        if (now % 8 == 0 && mob instanceof PathfinderMob runner) {
            Vec3 away = DefaultRandomPos.getPosAway(runner, 16, 7, from);
            if (away != null) runner.getNavigation().moveTo(away.x, away.y, away.z, 1.35);
        }
    }

    /** Looks down at its own feet. */
    public static void looksDown(LivingEntity t) {
        if (!(t instanceof Mob mob)) return;
        Vec3 feet = t.position().add(AwakeningCamera.facing(t).scale(.25));
        mob.getLookControl().setLookAt(feet.x, feet.y, feet.z, 40, 90);
        mob.setXRot(Math.min(80, mob.getXRot() + 16));
    }
}
