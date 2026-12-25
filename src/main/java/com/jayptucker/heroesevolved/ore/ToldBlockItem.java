package com.jayptucker.heroesevolved.ore;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

import java.util.List;

/** A block that says what it does: one line under its name, {@code <its name's key>.does}. */
public class ToldBlockItem extends BlockItem {
    public ToldBlockItem(Block block, Properties properties) { super(block, properties); }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(getDescriptionId() + ".does").withStyle(ChatFormatting.GRAY));
    }
}
