package com.jayptucker.heroesevolved.ore;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/**
 * One-Way Glass: the side turned to whoever placed it ({@code FACING}) is a dark mirror nobody sees through, and from every
 * other side it is clear. Nothing is worked out for that: a face is only drawn from in front, so looking out through the
 * back of the dark one there is nothing there. Light passes it as it does any glass.
 */
public final class OneWayGlassBlock extends DirectionalBlock {
    public static final MapCodec<OneWayGlassBlock> CODEC = simpleCodec(OneWayGlassBlock::new);

    public OneWayGlassBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override protected MapCodec<? extends DirectionalBlock> codec() { return CODEC; }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING); }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        // Beside another pane, it faces the same way, so a wall of it is dark on one side only.
        BlockState beside = context.getLevel().getBlockState(context.getClickedPos().relative(context.getClickedFace().getOpposite()));
        if (beside.is(this) && beside.getValue(FACING).getAxis() != context.getClickedFace().getAxis() && !context.isSecondaryUseActive()) return beside;
        return defaultBlockState().setValue(FACING, context.getNearestLookingDirection().getOpposite());
    }

    @Override protected boolean skipRendering(BlockState state, BlockState beside, Direction side) {
        return beside.is(this) && beside.getValue(FACING) == state.getValue(FACING) && side.getAxis() != state.getValue(FACING).getAxis() || super.skipRendering(state, beside, side);
    }

    @Override protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) { return 1; }

    @Override protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) { return true; }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) { return state.setValue(FACING, rotation.rotate(state.getValue(FACING))); }
    @Override protected BlockState mirror(BlockState state, Mirror mirror) { return state.setValue(FACING, mirror.mirror(state.getValue(FACING))); }
}
