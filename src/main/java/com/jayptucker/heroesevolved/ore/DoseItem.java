package com.jayptucker.heroesevolved.ore;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A syringe with something in it, brewed at the Synthesis Station ({@link Brews}). Used, it goes in at once: into whoever you
 * point it at, or into you. The Empty Syringe comes back. One that would do nothing isn't wasted: whoever holds it is told why.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class DoseItem extends Item {
    public enum Dose {
        /** What the others are brewed from; by itself a small help. */
        SALINE,
        HEALING, STAMINA,
        /** Heat stays out: fire hurts half as much, and neither the sun nor boiling water hurts at all ({@link #cooled}). */
        COOLING,
        /** Their own power's Overcharge is ready at once ({@link Reserve#overcharge}). */
        OVERCHARGE,
        /** Everything their power learns, it learns twice ({@link #learns}). */
        PRACTICE,
        /** One blow that would have killed them leaves them half a heart ({@link #spared}); then none does for a while. */
        LAST_BREATH
    }

    /** What each gives: health, and for how long the slow half of it runs; how long the others last; ticks between two. */
    public static final float SALINE_HEALS = 2, HEALS = 10;
    public static final int MENDS = 200, COOLS = 20 * 60 * 8, LEARNS = 20 * 60 * 10, HOLDS = 20 * 60 * 30, WINDED = 20 * 60 * 10, RESTS = 60;

    public final Dose dose;

    public DoseItem(Dose dose, Properties properties) { super(properties); this.dose = dose; }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer giver) give(giver, giver, stack, hand);
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (target instanceof Enemy || target instanceof net.minecraft.world.entity.decoration.ArmorStand || !target.isAlive()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer giver) give(giver, target, player.getItemInHand(hand), hand);
        return InteractionResult.sidedSuccess(player.level().isClientSide);
    }

    private void give(ServerPlayer giver, LivingEntity to, ItemStack stack, InteractionHand hand) {
        String no = refused(to);
        if (no != null) {
            giver.displayClientMessage(Component.translatable("item.heroesevolved.dose." + no).withStyle(ChatFormatting.GRAY), true);
            return;
        }
        giver.getCooldowns().addCooldown(this, RESTS);
        apply(to);
        to.level().playSound(null, to.getX(), to.getY() + 1, to.getZ(), SoundEvents.BOTTLE_EMPTY, SoundSource.PLAYERS, .7F, 1.7F);
        if (to != giver && to instanceof ServerPlayer p)
            p.displayClientMessage(Component.translatable("item.heroesevolved.dose.given", giver.getDisplayName(), stack.getHoverName()), true);
        if (giver.hasInfiniteMaterials()) return;
        stack.shrink(1);
        ItemStack empty = new ItemStack(ModItems.EMPTY_SYRINGE.get());
        if (stack.isEmpty()) giver.setItemInHand(hand, empty); else if (!giver.getInventory().add(empty)) giver.drop(empty, false);
    }

    /** Why this would do nothing for {@code to} (the last part of a lang key), or null. */
    public @Nullable String refused(LivingEntity to) {
        return switch (dose) {
            case OVERCHARGE -> {
                Reserve own = to instanceof ServerPlayer p ? Reserve.awake(p) : null;
                yield own == null ? "no_power" : own.surging((ServerPlayer) to) || own.spent((ServerPlayer) to) || own.ready((ServerPlayer) to) ? "charged" : null;
            }
            case PRACTICE -> to instanceof ServerPlayer p && MasteryService.hasAwakenedPower(p) ? null : "no_power";
            case LAST_BREATH -> to.hasEffect(OreGear.WINDED) ? "winded" : null;
            default -> null;
        };
    }

    /** What it does to {@code to}. */
    public void apply(LivingEntity to) {
        switch (dose) {
            case SALINE -> to.heal(SALINE_HEALS);
            case HEALING -> {
                to.heal(HEALS);
                to.addEffect(new MobEffectInstance(MobEffects.REGENERATION, MENDS, 0));
            }
            case STAMINA -> {
                if (to instanceof ServerPlayer p) {
                    PlayerEnergyService.restore(p, PlayerEnergyService.getMaximumEnergy(p));
                    Reserve.refresh(p, .5);
                } else to.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, MENDS, 0));
            }
            case COOLING -> {
                to.clearFire();
                to.addEffect(new MobEffectInstance(OreGear.COOLED, COOLS));
            }
            case OVERCHARGE -> {
                if (!(to instanceof ServerPlayer p) || Reserve.awake(p) == null) return;
                Reserve.awake(p).overcharge(p);
                p.level().playSound(null, p.getX(), p.getY() + 1, p.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, .7F, 1.5F);
            }
            case PRACTICE -> to.addEffect(new MobEffectInstance(OreGear.PRACTISED, LEARNS));
            case LAST_BREATH -> to.addEffect(new MobEffectInstance(OreGear.LAST_BREATH, HOLDS));
        }
    }

    /** Whether heat stays out of {@code body} ({@code flare/SolarFlare} asks). */
    public static boolean cooled(LivingEntity body) { return body.hasEffect(OreGear.COOLED); }

    /** How many times over {@code p}'s power learns now ({@code progression/MasteryService} asks). */
    public static int learns(LivingEntity p) { return p.hasEffect(OreGear.PRACTISED) ? 2 : 1; }

    @SubscribeEvent
    public static void burnt(LivingIncomingDamageEvent event) {
        if (!event.getSource().is(DamageTypeTags.IS_FIRE) || !cooled(event.getEntity())) return;
        if (event.getSource().is(DamageTypes.HOT_FLOOR)) event.setCanceled(true); else event.setAmount(event.getAmount() / 2);
    }

    /** Before anything counts the death (a fight's lives, a mission, keeping an inventory): there isn't one. As {@link Inheritance}. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void spared(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !p.hasEffect(OreGear.LAST_BREATH)) return;
        event.setCanceled(true);
        p.removeEffect(OreGear.LAST_BREATH);
        p.addEffect(new MobEffectInstance(OreGear.WINDED, WINDED));
        p.setHealth(1);
        p.clearFire();
        p.invulnerableTime = 40;
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 40, 3, false, false, true));
        p.serverLevel().sendParticles(ParticleTypes.CLOUD, p.getX(), p.getEyeY() - .2, p.getZ(), 14, .15, .1, .15, .04);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, .5F, 1.6F);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.PLAYER_BREATH, SoundSource.PLAYERS, 1.4F, .8F);
        p.displayClientMessage(Component.translatable("item.heroesevolved.dose.spared", WINDED / 1200).withStyle(ChatFormatting.GOLD), true);
        BossLocks.lift(p);
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(getDescriptionId() + ".does").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.heroesevolved.dose.how").withStyle(ChatFormatting.DARK_GRAY));
    }
}
