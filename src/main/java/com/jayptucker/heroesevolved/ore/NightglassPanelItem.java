package com.jayptucker.heroesevolved.ore;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.TrappedChestBlock;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * A sheet of Nightglass for the front of a chest. Used on a chest or a barrel, that chest looks like the wall it stands in
 * ({@link HiddenCacheBlock}), with everything still in it; used on one it already hides, it takes a fresh look at the wall.
 */
public final class NightglassPanelItem extends Item {
    public NightglassPanelItem(Properties properties) { super(properties); }

    @Override public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player p = context.getPlayer();
        BlockState state = level.getBlockState(pos);
        if (p == null || !level.mayInteract(p, pos) || !p.mayUseItemAt(pos, context.getClickedFace(), stack)) return InteractionResult.PASS;
        if (level.getBlockEntity(pos) instanceof HiddenCacheBlock.Entity cache) {
            if (!cache.opens(p)) return InteractionResult.PASS;
            if (level instanceof ServerLevel server) {
                cache.look(HiddenCacheBlock.wall(server, pos));
                level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_PLACE, SoundSource.BLOCKS, .7F, .8F);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        boolean chest = state.getBlock() instanceof ChestBlock && !(state.getBlock() instanceof TrappedChestBlock) || state.getBlock() instanceof BarrelBlock;
        if (!chest || !(level.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity box) || box.getContainerSize() != HiddenCacheBlock.SIZE) return InteractionResult.PASS;
        if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
        if (!box.canOpen(p)) return InteractionResult.CONSUME;
        // What a sealed one was going to hold is rolled now, as if it had been opened.
        box.unpackLootTable(p);
        NonNullList<ItemStack> held = NonNullList.withSize(HiddenCacheBlock.SIZE, ItemStack.EMPTY);
        for (int i = 0; i < held.size(); i++) held.set(i, box.removeItemNoUpdate(i));
        BlockState wall = HiddenCacheBlock.wall(server, pos);
        level.setBlock(pos, OreGear.HIDDEN_CACHE.get().defaultBlockState(), Block.UPDATE_ALL);
        if (!(level.getBlockEntity(pos) instanceof HiddenCacheBlock.Entity cache)) return InteractionResult.CONSUME;
        cache.hide(p, state.getBlock(), held, wall);
        stack.consume(1, p);
        level.playSound(null, pos, SoundEvents.AMETHYST_CLUSTER_PLACE, SoundSource.BLOCKS, 1, .6F);
        p.displayClientMessage(Component.translatable("item.heroesevolved.nightglass_panel.hidden", wall.getBlock().getName()), true);
        return InteractionResult.CONSUME;
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.heroesevolved.nightglass_panel.does").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.heroesevolved.nightglass_panel.who").withStyle(ChatFormatting.DARK_GRAY));
    }
}
