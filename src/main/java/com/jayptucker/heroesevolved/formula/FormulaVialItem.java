package com.jayptucker.heroesevolved.formula;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * The finished Formula. It goes in only by syringe (Trello #254): with an Empty Syringe in the other hand, use it to draw
 * the dose up into a {@link FormulaSyringeItem}, which injects. What it wakes follows the body's blood order
 * ({@link FormulaService}).
 */
public final class FormulaVialItem extends PurityItem {
    public FormulaVialItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (FormulaSyringeItem.load(player)) return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        if (!level.isClientSide) player.displayClientMessage(Component.translatable("formula.heroesevolved.inject.no_needle"), true);
        return InteractionResultHolder.fail(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        BloodPurity purity = stack.get(com.jayptucker.heroesevolved.registry.ModItems.BLOOD_PURITY.get());
        if (nowhere(context)) tooltip.add(Component.translatable("formula.heroesevolved.new_world").withStyle(net.minecraft.ChatFormatting.GRAY));
        else if (purity != null) tooltip.add(Component.translatable("formula.heroesevolved.success_odds",
                Math.round(FormulaService.successChance(purity) * 100)).withStyle(net.minecraft.ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.heroesevolved.formula_vial.tooltip").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
    }
}
