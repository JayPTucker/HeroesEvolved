package com.jayptucker.heroesevolved.telepathy;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.FlyingAnimal;
import net.minecraft.world.entity.animal.SnowGolem;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.LargeFireball;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * What a body does when a telepath works it with Puppet: how fast it walks, whether it flies or swims where you look,
 * and the trick it is good for on each mouse button (a creeper swells while you hold the attack key, a skeleton looses
 * an arrow where you look, an enderman blinks to the spot you look at). Both sides read it: the controller's client
 * walks the body with these numbers and names the buttons on screen, and the server runs the tricks.
 */
public final class PuppetBodies {
    /** One thing a body does on a button. {@code label} is what the screen calls it. */
    public enum Trick {
        NONE("", 0),
        STRIKE("strike", 10),
        ARROW("loose an arrow", 20),
        POTION("throw a potion", 30),
        SNOWBALL("throw a snowball", 6),
        EMBER("spit fire", 8),
        FIREBALL("fireball", 40),
        /** Held, not pressed: the creeper swells while the key is down and calms when it is let go. */
        SWELL("hold to swell", 0),
        BLINK("blink where you look", 30);

        public final String label;
        /** Ticks before the same trick can be done again. */
        public final int cooldown;

        Trick(String label, int cooldown) { this.label = label; this.cooldown = cooldown; }
    }

    /** How far an enderman can blink, and how fast shots leave the body. */
    public static final double BLINK_REACH = 24;
    private static final float ARROW_SPEED = 1.6F, THROW_SPEED = 0.75F, SNOWBALL_SPEED = 1.5F;

    private PuppetBodies() {}

    /** The attack key's trick for a body. A player body uses its own hands and powers, so it has none here. */
    public static Trick attack(Entity body) {
        if (!(body instanceof Mob mob)) return Trick.NONE;
        if (mob instanceof Creeper) return Trick.SWELL;
        if (mob instanceof Ghast) return Trick.FIREBALL;
        if (mob instanceof Blaze) return Trick.EMBER;
        if (mob instanceof Witch) return Trick.POTION;
        if (mob instanceof SnowGolem) return Trick.SNOWBALL;
        if ((mob instanceof AbstractSkeleton || mob instanceof Pillager || mob instanceof net.minecraft.world.entity.monster.piglin.Piglin)
                && mob.getMainHandItem().getItem() instanceof ProjectileWeaponItem) return Trick.ARROW;
        return Trick.STRIKE;
    }

    /** The use key's trick for a body. */
    public static Trick use(Entity body) {
        return body instanceof EnderMan ? Trick.BLINK : Trick.NONE;
    }

    /**
     * How hard a body walks for you, as a player's walking speed: about a player's own pace, quicker for quick
     * creatures. (A mob's attribute is meant for its own AI, which walks at a fraction of it; used as it is, a possessed
     * zombie ran at ten blocks a second.) A player body walks at its own speed.
     */
    public static float walkSpeed(LivingEntity body) {
        if (body instanceof Player) return body.getSpeed();
        double attribute = body.getAttribute(Attributes.MOVEMENT_SPEED) == null ? .25 : body.getAttributeValue(Attributes.MOVEMENT_SPEED);
        return (float) Mth.clamp(attribute * .45, .07, .14);
    }

    /** Whether the body goes where you look, up and down too, rather than walking: a flier anywhere, a swimmer in water. */
    public static boolean steersInThreeD(LivingEntity body) {
        return body instanceof FlyingMob || body instanceof FlyingAnimal
                || body.isInWater() && (body instanceof WaterAnimal || body instanceof Guardian);
    }

    /**
     * The body's input for this tick, as {@code (strafe, up, forward)}, from the keys: walking bodies take the keys as
     * they are (slowed while sneaking); a flier or a swimmer goes along the look, with jump to rise and sneak to sink.
     */
    public static Vec3 steering(LivingEntity body, float forward, float strafe, float pitch, boolean jump, boolean sneak) {
        if (!steersInThreeD(body)) {
            float k = sneak ? .3F : 1;
            return new Vec3(strafe * k, 0, forward * k);
        }
        float p = pitch * Mth.DEG_TO_RAD;
        double up = -forward * Mth.sin(p) + (jump ? 1 : 0) - (sneak ? 1 : 0);
        return new Vec3(strafe, Mth.clamp(up, -1, 1), forward * Mth.cos(p));
    }

    /**
     * Does a pressed trick for the body, looking along {@code yaw}/{@code pitch} (already set on it). Returns whether it
     * happened. Strikes are the possession's own melee and the swell is held, so neither is done here.
     */
    static boolean perform(ServerPlayer owner, Mob body, Trick trick) {
        var level = owner.serverLevel();
        Vec3 look = body.getLookAngle();
        Vec3 mouth = body.getEyePosition().add(look.scale(.4));
        switch (trick) {
            case ARROW -> {
                AbstractArrow arrow = ProjectileUtil.getMobArrow(body, new ItemStack(Items.ARROW), 1.0F, body.getMainHandItem());
                arrow.setPos(mouth.x, mouth.y - .1, mouth.z);
                arrow.shootFromRotation(body, body.getXRot(), body.getYRot(), 0, ARROW_SPEED, 1);
                arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
                level.addFreshEntity(arrow);
                body.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                level.playSound(null, body.getX(), body.getY(), body.getZ(), body instanceof Pillager ? SoundEvents.CROSSBOW_SHOOT : SoundEvents.SKELETON_SHOOT,
                        body.getSoundSource(), 1, 1 / (body.getRandom().nextFloat() * .4F + .8F));
            }
            case POTION -> {
                ThrownPotion potion = new ThrownPotion(level, body);
                potion.setItem(PotionContents.createItemStack(Items.SPLASH_POTION, Potions.HARMING));
                potion.setPos(mouth.x, mouth.y - .1, mouth.z);
                potion.shootFromRotation(body, body.getXRot() - 20, body.getYRot(), 0, THROW_SPEED, 2);
                level.addFreshEntity(potion);
                level.playSound(null, body.getX(), body.getY(), body.getZ(), SoundEvents.WITCH_THROW, body.getSoundSource(), 1, .8F + body.getRandom().nextFloat() * .4F);
            }
            case SNOWBALL -> {
                Snowball ball = new Snowball(level, body);
                ball.setPos(mouth.x, mouth.y - .1, mouth.z);
                ball.shootFromRotation(body, body.getXRot(), body.getYRot(), 0, SNOWBALL_SPEED, 1);
                level.addFreshEntity(ball);
                level.playSound(null, body.getX(), body.getY(), body.getZ(), SoundEvents.SNOW_GOLEM_SHOOT, body.getSoundSource(), 1, .4F / (body.getRandom().nextFloat() * .4F + .8F));
            }
            case EMBER -> {
                SmallFireball ember = new SmallFireball(level, body, look.normalize());
                ember.setPos(mouth.x, mouth.y - .1, mouth.z);
                level.addFreshEntity(ember);
                level.levelEvent(null, 1018, body.blockPosition(), 0);
            }
            case FIREBALL -> {
                LargeFireball ball = new LargeFireball(level, body, look.normalize(), 1);
                Vec3 out = body.getEyePosition().add(look.scale(body.getBbWidth()));
                ball.setPos(out.x, out.y - .5, out.z);
                level.addFreshEntity(ball);
                level.levelEvent(null, 1016, body.blockPosition(), 0);
            }
            case BLINK -> {
                return blink(body);
            }
            default -> { return false; }
        }
        return true;
    }

    /** An enderman goes to the spot it looks at (the top of the block, or the floor below it), within reach. */
    private static boolean blink(Mob body) {
        var level = body.level();
        Vec3 eye = body.getEyePosition();
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(body.getLookAngle().scale(BLINK_REACH)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, body));
        if (hit.getType() == HitResult.Type.MISS) return false;
        BlockPos stand = hit.getBlockPos().relative(hit.getDirection());
        Vec3 from = body.position();
        if (!body.randomTeleport(stand.getX() + .5, stand.getY(), stand.getZ() + .5, true)) return false;
        level.playSound(null, from.x, from.y, from.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1, 1);
        body.playSound(SoundEvents.ENDERMAN_TELEPORT, 1, 1);
        return true;
    }
}
