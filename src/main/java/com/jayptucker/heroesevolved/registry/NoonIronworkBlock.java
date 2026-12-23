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
 * blocks wide and four high, the button on the inside of the wall that shuts it, and the gauges by it. {@link #FACING} is its
 * outside. The door's cells are parts 0 to 11, three to a row from the edge that shuts, from the floor up; and the same from
 * {@link #BENT} on as the blast left them, bowed out of their frame; and from {@link #MARKED} on still straight, with the mark
 * Sunborn leaves on it when they can't get her out.
 */
public final class NoonIronworkBlock extends HorizontalDirectionalBlock {
    public static final com.mojang.serialization.MapCodec<NoonIronworkBlock> CODEC = simpleCodec(NoonIronworkBlock::new);
    public static final int WIDE = 3, HIGH = 4;
    /** The button, and the same pushed in; a gauge at rest and past the red; and the first cell of the door bowed out, and of the door marked. */
    public static final int BUTTON = 12, PRESSED = 13, GAUGE = 14, GAUGE_RED = 15, BENT = 16, MARKED = BENT + WIDE * HIGH;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, MARKED + WIDE * HIGH - 1);
    private static final VoxelShape NORTH = Block.box(0, 0, 0, 16, 16, 8), SOUTH = Block.box(0, 0, 8, 16, 16, 16), WEST = Block.box(0, 0, 0, 8, 16, 16), EAST = Block.box(8, 0, 0, 16, 16, 16);
    private static final VoxelShape[] PUSHES = {Block.box(2, 1, 10, 14, 15, 16), Block.box(0, 1, 2, 6, 15, 14), Block.box(2, 1, 0, 14, 15, 6), Block.box(10, 1, 2, 16, 15, 14)};

    public NoonIronworkBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.WEST).setValue(PART, 1));
    }

    /** Column {@code c} from the edge that shuts and row {@code r} from the floor of a door whose outside looks {@code out}. */
    public static BlockState leaf(Direction out, int c, int r) { return ModBlocks.NOON_IRONWORK.get().defaultBlockState().setValue(FACING, out).setValue(PART, r * WIDE + c); }
    /** The same cell with Sunborn's mark on it. */
    public static BlockState marked(Direction out, int c, int r) { return part(out, MARKED + r * WIDE + c); }
    public static BlockState part(Direction out, int part) { return ModBlocks.NOON_IRONWORK.get().defaultBlockState().setValue(FACING, out).setValue(PART, part); }

    @Override protected com.mojang.serialization.MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, PART); }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int part = state.getValue(PART);
        if (part == GAUGE || part == GAUGE_RED) return Shapes.block();
        // (Kept by the way its back is: south, west, north, east, as the game counts them.)
        if (part == BUTTON || part == PRESSED) return PUSHES[state.getValue(FACING).get2DDataValue()];
        return switch (state.getValue(FACING)) { case NORTH -> NORTH; case SOUTH -> SOUTH; case WEST -> WEST; default -> EAST; };
    }
    @Override protected BlockState rotate(BlockState state, Rotation rotation) { return state.setValue(FACING, rotation.rotate(state.getValue(FACING))); }
    @Override protected BlockState mirror(BlockState state, Mirror mirror) { return state.rotate(mirror.getRotation(state.getValue(FACING))); }
    @Override protected boolean isPathfindable(BlockState state, PathComputationType type) { return false; }
}
