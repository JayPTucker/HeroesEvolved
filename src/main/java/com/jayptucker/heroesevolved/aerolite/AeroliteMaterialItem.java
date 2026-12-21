package com.jayptucker.heroesevolved.aerolite;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * Raw Aerolite and the Aerolite Ingot: dropped, they rise and hover ({@link AeroliteFloat}). {@link Block} is the
 * Block of Aerolite's item, which floats the same way and, placed, is the lift ({@link AeroliteLift}).
 */
public class AeroliteMaterialItem extends Item {
    public AeroliteMaterialItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) {
        AeroliteFloat.hover(entity);
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.heroesevolved.aerolite.floats").withStyle(ChatFormatting.GRAY));
    }

    /** The Block of Aerolite's item: it floats when dropped, and lifts when placed. */
    public static class Block extends BlockItem {
        public Block(net.minecraft.world.level.block.Block block, Properties properties) {
            super(block, properties);
        }

        @Override
        public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) {
            AeroliteFloat.hover(entity);
            return false;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("item.heroesevolved.aerolite_block.lift",
                    AeroliteLift.REACH_PER_BLOCK, AeroliteLift.MAX_REACH).withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("item.heroesevolved.aerolite_block.sneak").withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("item.heroesevolved.aerolite.floats").withStyle(ChatFormatting.GRAY));
        }
    }
}
