package com.jayptucker.heroesevolved.phasing;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;

/** A stone stood up by a friend, for other powers' tests. */
public final class StoneFixtures {
    private StoneFixtures() {}
    public static void pillar(ServerPlayer p, BlockPos base, int height) { Earthworks.pillarAt(p, base, Direction.UP, height, Blocks.STONE.defaultBlockState(), 0); }
}
