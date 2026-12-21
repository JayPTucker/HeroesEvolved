package com.jayptucker.heroesevolved.aerolite;

import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.time.SpaceTimeService;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Aerolite blades knock foes up: a full-strength hit ({@link #FULL}) with the sword or the axe that lands (so PvP,
 * allies and shields are already obeyed by the damage) lifts the target {@link #KNOCK_UP} blocks a tick, less its
 * knockback resistance. Bosses never rise: vanilla's three, anything tagged {@code c:bosses} ({@link Signatures#boss}),
 * a gifted boss ({@link MasteryService#boss}), and anything held in stopped time ({@link SpaceTimeService#holder}).
 *
 * <p>NeoForge resets the attack-strength ticker at the end of {@code Player.attack}, not the start, so
 * {@code hurtEnemy} still reads the swing's real strength.</p>
 */
public final class AeroliteWeapons {
    /** The least attack strength (the cooldown bar) that knocks a foe up. */
    public static final float FULL = 0.9F;
    /** The upward speed a hit gives, in blocks a tick, before knockback resistance. */
    public static final double KNOCK_UP = 0.5;

    private AeroliteWeapons() {}

    /** Whether this hit would knock the target up: the attacker is a player swinging at full strength. */
    public static boolean fullSwing(LivingEntity attacker) {
        return attacker instanceof Player player && player.getAttackStrengthScale(0.5F) >= FULL;
    }

    /** Whether Aerolite may lift this creature at all. */
    public static boolean liftable(LivingEntity target) {
        return target.isAlive() && !Signatures.boss(target) && !MasteryService.boss(target) && SpaceTimeService.holder(target) == null;
    }

    /** The lift itself, after a hit has landed. Returns whether the target rose. */
    public static boolean knockUp(LivingEntity target, LivingEntity attacker) {
        if (target.level().isClientSide || !fullSwing(attacker) || !liftable(target)) return false;
        double resist = Math.clamp(target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0, 1);
        double lift = KNOCK_UP * (1 - resist);
        if (lift < 0.05) return false;
        Vec3 v = target.getDeltaMovement();
        target.setDeltaMovement(v.x, Math.max(v.y, lift), v.z);
        target.hasImpulse = true;
        // Players move on their own client, and every creature's new motion goes out with it this tick.
        target.hurtMarked = true;
        return true;
    }

    private static void hover(List<Component> tooltip) {
        tooltip.add(Component.translatable("item.heroesevolved.aerolite_weapon.knock_up").withStyle(ChatFormatting.GRAY));
    }

    /** The Aerolite Sword. */
    public static class Sword extends SwordItem {
        public Sword(Tier tier, Properties properties) {
            super(tier, properties);
        }

        @Override
        public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
            knockUp(target, attacker);
            return super.hurtEnemy(stack, target, attacker);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
            hover(tooltip);
        }
    }

    /** The Aerolite Axe: it knocks up like the sword, and strips and scrapes like any axe. */
    public static class Axe extends AxeItem {
        public Axe(Tier tier, Properties properties) {
            super(tier, properties);
        }

        @Override
        public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
            knockUp(target, attacker);
            return super.hurtEnemy(stack, target, attacker);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
            hover(tooltip);
        }
    }
}
