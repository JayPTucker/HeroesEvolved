package com.jayptucker.heroesevolved.landfalls;

import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * The Navigator's wall of photographs and string ({@link Landfalls}): fifteen of these make one board, {@link ChartLayout#WIDE} by
 * {@link ChartLayout#TALL}, flat against the wall behind it. Only the middle one knows anything ({@link ChartBlockEntity}) and draws the
 * whole of it; using any of them looks at it close up. It has no item: she made the only one.
 */
public final class ChartBlock extends BaseEntityBlock {
    public static final MapCodec<ChartBlock> CODEC = simpleCodec(ChartBlock::new);
    /** The way the board faces, away from its wall. */
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    /** Which of the fifteen, as you read: along the top from the left, then the next row down. */
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, ChartLayout.WIDE * ChartLayout.TALL - 1);
    public static final int MIDDLE = ChartLayout.WIDE * ChartLayout.TALL / 2;
    private static final VoxelShape NORTH = box(0, 0, 14, 16, 16, 16), SOUTH = box(0, 0, 0, 16, 16, 2), EAST = box(0, 0, 0, 2, 16, 16), WEST = box(14, 0, 0, 16, 16, 16);

    public ChartBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(PART, MIDDLE));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, PART); }
    @Override protected BlockState rotate(BlockState state, Rotation rotation) { return state.setValue(FACING, rotation.rotate(state.getValue(FACING))); }
    /** (A mirrored board would read backwards: its parts change places, and it still reads.) */
    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        int part = state.getValue(PART), col = part % ChartLayout.WIDE;
        return mirror == Mirror.NONE ? state : state.rotate(mirror.getRotation(state.getValue(FACING))).setValue(PART, part - col + ChartLayout.WIDE - 1 - col);
    }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.ENTITYBLOCK_ANIMATED; }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) { case SOUTH -> SOUTH; case EAST -> EAST; case WEST -> WEST; default -> NORTH; };
    }

    /** The whole board, its middle at {@code middle}, facing {@code facing}. */
    public static void hang(LevelAccessor level, BlockPos middle, Direction facing, int flags) {
        BlockState state = ModBlocks.LANDING_CHART.get().defaultBlockState().setValue(FACING, facing);
        for (int part = 0; part < ChartLayout.WIDE * ChartLayout.TALL; part++) level.setBlock(at(middle, facing, part), state.setValue(PART, part), flags | Block.UPDATE_KNOWN_SHAPE);
    }
    /** Where part {@code part} of the board with its middle at {@code middle} is. */
    private static BlockPos at(BlockPos middle, Direction facing, int part) {
        return middle.relative(facing.getCounterClockWise(), part % ChartLayout.WIDE - ChartLayout.WIDE / 2).above(ChartLayout.TALL / 2 - part / ChartLayout.WIDE);
    }
    private static BlockPos middle(BlockPos pos, BlockState state) {
        int part = state.getValue(PART);
        return pos.relative(state.getValue(FACING).getClockWise(), part % ChartLayout.WIDE - ChartLayout.WIDE / 2).below(ChartLayout.TALL / 2 - part / ChartLayout.WIDE);
    }

    /** It comes down whole. */
    @Override protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        Direction facing = state.getValue(FACING);
        int part = state.getValue(PART), col = part % ChartLayout.WIDE, row = part / ChartLayout.WIDE;
        if (direction == facing.getCounterClockWise()) col++;
        else if (direction == facing.getClockWise()) col--;
        else if (direction == Direction.DOWN) row++;
        else if (direction == Direction.UP) row--;
        else return state;
        if (col < 0 || col >= ChartLayout.WIDE || row < 0 || row >= ChartLayout.TALL) return state;
        return neighbor.is(this) && neighbor.getValue(FACING) == facing && neighbor.getValue(PART) == row * ChartLayout.WIDE + col ? state : Blocks.AIR.defaultBlockState();
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(middle(pos, state)) instanceof ChartBlockEntity board)) return InteractionResult.PASS;
        if (level.isClientSide) com.jayptucker.heroesevolved.client.landfalls.ChartScreen.open(board);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return state.getValue(PART) == MIDDLE ? new ChartBlockEntity(pos, state) : null; }
    @Override public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || state.getValue(PART) != MIDDLE ? null : createTickerHelper(type, ModBlocks.LANDING_CHART_ENTITY.get(), ChartBlockEntity::serverTick);
    }
}
