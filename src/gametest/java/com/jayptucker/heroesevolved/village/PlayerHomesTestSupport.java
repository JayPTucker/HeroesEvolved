package com.jayptucker.heroesevolved.village;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** A small house for a test to put where one of our own buildings would go: seven by seven, with a door, a bed, a furnace and a chest. */
public final class PlayerHomesTestSupport {
    private PlayerHomesTestSupport() {}

    /** One a player built, its floor at {@code corner}. */
    public static BoundingBox house(ServerLevel level, BlockPos corner) { return house(level, corner, true); }

    /** The same, or if it isn't {@code marked} one from before anything was. */
    public static BoundingBox house(ServerLevel level, BlockPos corner, boolean marked) {
        for (int x = corner.getX() >> 4; x <= corner.getX() + 6 >> 4; x++) for (int z = corner.getZ() >> 4; z <= corner.getZ() + 6 >> 4; z++) level.getChunk(x, z);
        for (int x = 0; x < 7; x++) for (int z = 0; z < 7; z++) for (int y = 0; y < 5; y++) {
            boolean wall = x == 0 || x == 6 || z == 0 || z == 6;
            if (!wall && y > 0 && y < 4) put(level, corner.offset(x, y, z), Blocks.AIR.defaultBlockState(), false);
            else if (x != 3 || z != 0 || y < 1 || y > 2) put(level, corner.offset(x, y, z), Blocks.OAK_PLANKS.defaultBlockState(), marked);
        }
        put(level, corner.offset(3, 1, 0), Blocks.OAK_DOOR.defaultBlockState(), marked);
        put(level, corner.offset(3, 2, 0), Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), marked);
        put(level, corner.offset(1, 1, 4), Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH), marked);
        put(level, corner.offset(1, 1, 5), Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH).setValue(BedBlock.PART, BedPart.HEAD), marked);
        put(level, corner.offset(5, 1, 5), Blocks.FURNACE.defaultBlockState(), marked);
        put(level, corner.offset(5, 1, 3), Blocks.CHEST.defaultBlockState(), marked);
        return new BoundingBox(corner.getX(), corner.getY(), corner.getZ(), corner.getX() + 6, corner.getY() + 4, corner.getZ() + 6);
    }

    static void put(ServerLevel level, BlockPos at, BlockState state, boolean marked) {
        level.setBlock(at, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        if (marked) PlayerBuilt.mark(level, at);
    }

    /** Takes one down again, marks and all. */
    public static void clear(ServerLevel level, BoundingBox house) {
        BlockPos a = new BlockPos(house.minX(), house.minY(), house.minZ()), b = new BlockPos(house.maxX(), house.maxY(), house.maxZ());
        for (BlockPos p : BlockPos.betweenClosed(a, b)) if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        PlayerBuilt.clear(level, a, b);
    }
}
