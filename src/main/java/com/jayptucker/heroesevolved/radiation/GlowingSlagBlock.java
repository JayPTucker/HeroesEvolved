package com.jayptucker.heroesevolved.radiation;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Slag: a block of stone somebody has let it down into five times. It never cools, so it lights a room for good, and whatever is left
 * lying on it cooks or smelts, one at a time, about as fast as a furnace. It's hot underfoot, unless they tread carefully.
 */
public final class GlowingSlagBlock extends Block {
    /** An item lying still asks once every four ticks: one in fifty of those is ten seconds. */
    private static final int ODDS = 50;
    public GlowingSlagBlock(Properties properties) { super(properties); }

    @Override public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (level instanceof ServerLevel server) {
            if (entity instanceof ItemEntity item) { if (server.random.nextInt(ODDS) == 0) Melting.cook(server, item, 1); }
            else if (entity instanceof LivingEntity body && !body.isSteppingCarefully() && !RadiationSickness.immune(body)) body.hurt(level.damageSources().hotFloor(), 1);
        }
        super.stepOn(level, pos, state, entity);
    }
    /** There's no such thing to hold: it goes back to being stone. */
    @Override public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) { return new ItemStack(Blocks.COBBLESTONE); }
}
