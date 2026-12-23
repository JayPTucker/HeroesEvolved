package com.jayptucker.heroesevolved.reborn;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * Lily's long yellow scarf, thrown to whoever ran for the door she shut ({@link IronDoor}). It does nothing. It is there to be
 * given to her father, whenever he is found.
 */
public final class LilyScarfItem extends Item {
    public LilyScarfItem() { super(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON).fireResistant()); }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.heroesevolved.lily_scarf.lore").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        lines.add(Component.translatable("item.heroesevolved.lily_scarf.how").withStyle(ChatFormatting.DARK_GRAY));
    }
}
