package com.jayptucker.heroesevolved.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.Unbreakable;

import java.util.List;

/**
 * Hiro Nakamura's sword: the katana Sylar carries out of nowhere at the end of the Last Day and runs Peter through with
 * (story/prologue/LastDayFinale). One of a kind: there is one in a world, and it is never worn down. Our own design (a
 * black lacquered katana, a black wrap, a small gold mark of our own on the grip), drawn by its own model.
 */
public final class HiroSwordItem extends SwordItem {
    public HiroSwordItem() {
        super(Tiers.NETHERITE, new Item.Properties()
                .attributes(SwordItem.createAttributes(Tiers.NETHERITE, 4, -2.2F))
                .stacksTo(1).rarity(Rarity.EPIC).fireResistant()
                .component(DataComponents.UNBREAKABLE, new Unbreakable(true)));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.heroesevolved.hiro_sword.lore").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        lines.add(Component.translatable("item.heroesevolved.hiro_sword.one").withStyle(ChatFormatting.DARK_GRAY));
    }
}
