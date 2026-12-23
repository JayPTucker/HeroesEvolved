package com.jayptucker.heroesevolved.formula;

import com.jayptucker.heroesevolved.registry.ModItems;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * The Formula drawn up into a syringe (Trello #254): the only way it goes in. Hold an Empty Syringe and the vial, one in
 * each hand, and use either to draw it up ({@link #load}); then use the loaded syringe on yourself, or on a crouching
 * player. It keeps the vial's blood purity, so the odds are the vial's.
 */
public final class FormulaSyringeItem extends PurityItem {
    public FormulaSyringeItem(Properties properties) {
        super(properties);
    }

    public static boolean is(ItemStack stack) { return stack.is(ModItems.FORMULA_SYRINGE.get()); }

    /**
     * Draws the vial in one of {@code player}'s hands into the Empty Syringe in the other: true if it did. The loaded
     * syringe goes where the empty one was (or into the inventory if more syringes were stacked there).
     */
    public static boolean load(Player player) {
        ItemStack main = player.getMainHandItem(), off = player.getOffhandItem();
        InteractionHand syringeHand;
        if (main.is(ModItems.EMPTY_SYRINGE.get()) && off.is(ModItems.FORMULA_VIAL.get())) syringeHand = InteractionHand.MAIN_HAND;
        else if (off.is(ModItems.EMPTY_SYRINGE.get()) && main.is(ModItems.FORMULA_VIAL.get())) syringeHand = InteractionHand.OFF_HAND;
        else return false;
        if (player.level().isClientSide) return true;
        ItemStack syringe = player.getItemInHand(syringeHand);
        ItemStack vial = player.getItemInHand(syringeHand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        ItemStack loaded = new ItemStack(ModItems.FORMULA_SYRINGE.get());
        BloodPurity purity = vial.get(ModItems.BLOOD_PURITY.get());
        if (purity != null) loaded.set(ModItems.BLOOD_PURITY.get(), purity);
        vial.shrink(1);
        syringe.shrink(1);
        if (syringe.isEmpty()) player.setItemInHand(syringeHand, loaded);
        else if (!player.getInventory().add(loaded)) player.drop(loaded, false);
        player.level().playSound(null, player.blockPosition(), SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 0.6F, 1.6F);
        player.displayClientMessage(Component.translatable("formula.heroesevolved.inject.loaded"), true);
        return true;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer injector)) return InteractionResultHolder.sidedSuccess(stack, true);
        return inject(injector, injector, stack) ? InteractionResultHolder.consume(stack) : InteractionResultHolder.fail(stack);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof Player)) return InteractionResult.PASS;
        if (!(player instanceof ServerPlayer injector) || !(target instanceof ServerPlayer recipient)) return InteractionResult.SUCCESS;
        return inject(injector, recipient, stack) ? InteractionResult.CONSUME : InteractionResult.FAIL;
    }

    private static boolean inject(ServerPlayer injector, ServerPlayer recipient, ItemStack stack) {
        var result = FormulaService.inject(injector, recipient, stack, injector.getRandom().nextDouble());
        if (result == FormulaService.Injection.NOT_CONSENTING)
            injector.displayClientMessage(Component.translatable("formula.heroesevolved.inject.consent", recipient.getName()), true);
        return result != FormulaService.Injection.NOT_CONSENTING && result != FormulaService.Injection.NOTHING_LEFT
                && result != FormulaService.Injection.ECLIPSE && result != FormulaService.Injection.TOO_SOON;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        BloodPurity purity = stack.get(ModItems.BLOOD_PURITY.get());
        if (nowhere(context)) tooltip.add(Component.translatable("formula.heroesevolved.new_world").withStyle(ChatFormatting.GRAY));
        else if (purity != null) tooltip.add(Component.translatable("formula.heroesevolved.success_odds",
                Math.round(FormulaService.successChance(purity) * 100)).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.heroesevolved.formula_syringe.tooltip").withStyle(ChatFormatting.DARK_GRAY));
    }
}
