package com.jayptucker.heroesevolved.registry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The reactor room's ironwork at Noonday (tools/generate-noon-ironwork.py), which nothing can break: the sliding door, three
 * blocks wide and four high, and the gauges by it. {@link #FACING} is its outside. The door's cells are parts 0 to 11, three
 * to a row from the edge that shuts, from the floor up; the wheel is on part 0, on the inside only.
 */
public final class NoonIronworkBlock extends HorizontalDirectionalBlock {
    public static final com.mojang.serialization.MapCodec<NoonIronworkBlock> CODEC = simpleCodec(NoonIronworkBlock::new);
    public static final int WIDE = 3, HIGH = 4;
    /** The cell with the wheel, without it; the wheel by itself; and a gauge at rest and past the red. */
    public static final int NO_WHEEL = 12, WHEEL = 13, GAUGE = 14, GAUGE_RED = 15;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 15);
    private static final VoxelShape NORTH = Block.box(0, 0, 0, 16, 16, 8), SOUTH = Block.box(0, 0, 8, 16, 16, 16), WEST = Block.box(0, 0, 0, 8, 16, 16), EAST = Block.box(8, 0, 0, 16, 16, 16);

    public NoonIronworkBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.WEST).setValue(PART, 1));
    }

    /** Column {@code c} from the edge that shuts and row {@code r} from the floor of a door whose outside looks {@code out}. */
    public static BlockState leaf(Direction out, int c, int r) { return ModBlocks.NOON_IRONWORK.get().defaultBlockState().setValue(FACING, out).setValue(PART, r * WIDE + c); }
    public static BlockState part(Direction out, int part) { return ModBlocks.NOON_IRONWORK.get().defaultBlockState().setValue(FACING, out).setValue(PART, part); }

    @Override protected com.mojang.serialization.MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, PART); }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.getValue(PART) >= GAUGE) return Shapes.block();
        return switch (state.getValue(FACING)) { case NORTH -> NORTH; case SOUTH -> SOUTH; case WEST -> WEST; default -> EAST; };
    }
    @Override protected BlockState rotate(BlockState state, Rotation rotation) { return state.setValue(FACING, rotation.rotate(state.getValue(FACING))); }
    @Override protected BlockState mirror(BlockState state, Mirror mirror) { return state.rotate(mirror.getRotation(state.getValue(FACING))); }
    @Override protected boolean isPathfindable(BlockState state, PathComputationType type) { return false; }
}
