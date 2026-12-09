package com.jayptucker.heroesevolved.helix;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * Eclipse light in a sealed cell. Every machine of ours burns a little of it beside its RF ({@link MachinePower});
 * a crafted cell starts full (no charge recorded means full), and a spent one is refilled by crafting it with Eclipsed Helixite. Its charge shows as a
 * bar and in the tooltip, and its core goes dark when it is spent (the {@code charge} item property).
 */
public final class CoronaCellItem extends Item {
    /** A full cell's charge. A Centrifuge spin takes 5; see {@link MachinePower} for each machine. */
    public static final int MAX = 100;
    private static final int GOLD = 0xFFD86A;

    public CoronaCellItem(Properties properties) { super(properties); }

    public static ItemStack full() { return new ItemStack(HelixItems.CORONA_CELL.get()); }

    public static ItemStack empty() {
        ItemStack stack = full();
        stack.set(HelixItems.CORONA.get(), 0);
        return stack;
    }

    public static boolean is(ItemStack stack) { return stack.is(HelixItems.CORONA_CELL.get()); }

    public static int charge(ItemStack stack) {
        return is(stack) ? stack.getOrDefault(HelixItems.CORONA.get(), MAX) : 0; // a crafted cell has no charge set: full
    }

    public static void set(ItemStack stack, int charge) {
        if (is(stack)) stack.set(HelixItems.CORONA.get(), Mth.clamp(charge, 0, MAX));
    }

    /** Takes {@code amount} from the cell if it holds that much; false (and nothing taken) if it doesn't. */
    public static boolean spend(ItemStack stack, int amount) {
        int have = charge(stack);
        if (have < amount) return false;
        set(stack, have - amount);
        return true;
    }

    /** Used while wearing the Eclipse armour, the cell pours its charge into the armour's seams. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!EclipseArmour.wearing(player) || charge(stack) <= 0 || EclipseArmour.charge(player) >= EclipseArmour.capacity(player))
            return InteractionResultHolder.pass(stack);
        if (player instanceof ServerPlayer server) EclipseArmour.feed(server, stack);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override public boolean isBarVisible(ItemStack stack) { return true; }
    @Override public int getBarWidth(ItemStack stack) { return Math.round(13F * charge(stack) / MAX); }
    @Override public int getBarColor(ItemStack stack) { return GOLD; }
    @Override public boolean isFoil(ItemStack stack) { return charge(stack) >= MAX; }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        int charge = charge(stack);
        tooltip.add(Component.translatable("item.heroesevolved.corona_cell.charge", charge, MAX)
                .withStyle(charge > 0 ? ChatFormatting.GOLD : ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable(charge > 0 ? "item.heroesevolved.corona_cell.line1"
                : "item.heroesevolved.corona_cell.spent").withStyle(ChatFormatting.GRAY));
    }
}
