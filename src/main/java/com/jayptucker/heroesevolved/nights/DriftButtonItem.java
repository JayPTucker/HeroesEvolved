package com.jayptucker.heroesevolved.nights;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** The button one of the Endborn leaves on the first night they come ({@link NightHunt}): off a coat, off a ship. It is there to be shown to Peter ({@code reborn/OldPeter}). */
public final class DriftButtonItem extends Item {
    public DriftButtonItem() { super(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)); }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.heroesevolved.drift_button.lore").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }
}
