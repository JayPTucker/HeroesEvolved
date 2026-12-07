package com.jayptucker.heroesevolved.formula;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

import java.util.List;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The cure for the Shanti strain, brewed from regenerating blood. Drink it, or use it on someone (a player or a
 * villager) to give it to them: the strain leaves, a silenced power answers again as it was, and the body can't catch
 * it again for a while ({@link ShantiService#cure}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class ShantiCureItem extends Item {
    public ShantiCureItem(Properties properties) { super(properties); }

    /** A villager trades before an item is used on it, so the cure is given here first (crouched or not). */
    @SubscribeEvent public static void interact(PlayerInteractEvent.EntityInteract event) {
        if (!event.getItemStack().is(ModItems.SHANTI_CURE.get()) || event.getTarget() instanceof Player
                || !(event.getTarget() instanceof LivingEntity target)) return;
        if (event.getEntity() instanceof ServerPlayer giver) give(giver, target, event.getItemStack());
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.DRINK; }

    @Override public int getUseDuration(ItemStack stack, LivingEntity entity) { return 32; }

    @Override public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity drinker) {
        if (!level.isClientSide) ShantiService.cure(drinker);
        if (!(drinker instanceof Player player) || !player.getAbilities().instabuild) stack.shrink(1);
        return stack;
    }

    @Override public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(player instanceof ServerPlayer giver)) return InteractionResult.SUCCESS;
        return give(giver, target, stack);
    }

    /** {@code giver} gives the cure in {@code stack} to {@code target}. Villagers come here through an interact event, before trading opens. */
    public static InteractionResult give(ServerPlayer giver, LivingEntity target, ItemStack stack) {
        if (!ShantiService.infected(target)) {
            giver.displayClientMessage(Component.translatable("shanti.heroesevolved.cure_not_needed", target.getDisplayName())
                    .withStyle(ChatFormatting.GRAY), true);
            return InteractionResult.FAIL;
        }
        ShantiService.cure(target);
        giver.level().playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.BOTTLE_EMPTY, SoundSource.PLAYERS, 0.8F, 1.2F);
        giver.sendSystemMessage(Component.translatable("shanti.heroesevolved.cured_other", target.getDisplayName()).withStyle(ChatFormatting.GREEN));
        if (!giver.getAbilities().instabuild) stack.shrink(1);
        return InteractionResult.CONSUME;
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(com.jayptucker.heroesevolved.ability.ConfiguredText.translatable("item.heroesevolved.shanti_cure.tooltip").withStyle(ChatFormatting.GRAY));
    }
}
