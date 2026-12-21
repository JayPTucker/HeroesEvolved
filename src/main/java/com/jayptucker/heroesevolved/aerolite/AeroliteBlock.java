package com.jayptucker.heroesevolved.aerolite;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A Block of Aerolite: the lift. Anyone standing in open air above it is carried gently up, six blocks for each block
 * of Aerolite stacked in the column, to {@link AeroliteLift#MAX_REACH}; Sneak sinks instead. The motion itself lives in
 * {@link AeroliteLift}; this class only draws the faint motes over an active column.
 */
public class AeroliteBlock extends Block {
    public AeroliteBlock(Properties properties) {
        super(properties);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        AeroliteMotes.liftColumn(level, pos, random);
    }
}
