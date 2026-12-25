package com.jayptucker.heroesevolved.ore;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.List;

/**
 * A syringe with something in it, brewed at the Synthesis Station ({@code formula/SynthesisStationBlockEntity#result}). Used, it goes in
 * at once: into whoever you point it at, or into you. The Empty Syringe comes back.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class DoseItem extends Item {
    public enum Dose {
        /** What the others are brewed from; by itself a small help. */
        SALINE,
        HEALING, STAMINA,
        /** Heat stays out: fire hurts half as much, and neither the sun nor boiling water hurts at all ({@link #cooled}). */
        COOLING
    }

    /** What each gives: health, and for how long the slow half of it runs; how long the cooling lasts; ticks between two. */
    public static final float SALINE_HEALS = 2, HEALS = 10;
    public static final int MENDS = 200, COOLS = 20 * 60 * 8, RESTS = 60;

    public final Dose dose;

    public DoseItem(Dose dose, Properties properties) { super(properties); this.dose = dose; }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer giver) give(giver, giver, stack, hand);
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (target instanceof Enemy || !target.isAlive()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer giver) give(giver, target, player.getItemInHand(hand), hand);
        return InteractionResult.sidedSuccess(player.level().isClientSide);
    }

    private void give(ServerPlayer giver, LivingEntity to, ItemStack stack, InteractionHand hand) {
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
        }
    }

    /** Whether heat stays out of {@code body} ({@code flare/SolarFlare} asks). */
    public static boolean cooled(LivingEntity body) { return body.hasEffect(OreGear.COOLED); }

    @SubscribeEvent
    public static void burnt(LivingIncomingDamageEvent event) {
        if (!event.getSource().is(DamageTypeTags.IS_FIRE) || !cooled(event.getEntity())) return;
        if (event.getSource().is(DamageTypes.HOT_FLOOR)) event.setCanceled(true); else event.setAmount(event.getAmount() / 2);
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(getDescriptionId() + ".does").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.heroesevolved.dose.how").withStyle(ChatFormatting.DARK_GRAY));
    }
}
