package com.jayptucker.heroesevolved.ore;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** A Helixite Lamp with Dayglass set in it: it burns as real sunlight, underground or at midnight ({@link Sunglass}). */
public final class DaylightLampBlock extends Block {
    /** Ticks between one look round and the next. */
    static final int EVERY = 20;

    public DaylightLampBlock(Properties properties) { super(properties); }

    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) { level.scheduleTick(pos, this, EVERY); }

    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.scheduleTick(pos, this, EVERY);
        Sunglass.shine(level, pos, random);
    }
}
