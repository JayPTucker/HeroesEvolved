package com.jayptucker.heroesevolved.events;

import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * The Eclipse Calendar (Trello #294): a page that hangs on a wall like a painting and keeps the Eclipse's cycle. Its
 * block entity asks the server's own answer ({@link EclipseService#daysToNext}) and sends it to clients, whose
 * renderer prints the day, the cycle's grid with the Eclipse day ringed, the moon and the countdown on the page. Use
 * it to read the same in words; a comparator reads how close the Eclipse is (15 while one is under way, 14 on its day,
 * one less for each day before). Only a wall holds it.
 */
public final class EclipseCalendarBlock extends BaseEntityBlock {
    public static final MapCodec<EclipseCalendarBlock> CODEC = simpleCodec(EclipseCalendarBlock::new);
    /** The way the page faces, away from the wall it hangs on. */
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    private static final VoxelShape NORTH = box(1, 1, 15, 15, 15, 16), SOUTH = box(1, 1, 0, 15, 15, 1),
            EAST = box(0, 1, 1, 1, 15, 15), WEST = box(15, 1, 1, 16, 15, 15);

    public EclipseCalendarBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING); }
    /** It turns with the building it stands in. */
    @Override protected BlockState rotate(BlockState state, Rotation rotation) { return state.setValue(FACING, rotation.rotate(state.getValue(FACING))); }
    @Override protected BlockState mirror(BlockState state, Mirror mirror) { return state.rotate(mirror.getRotation(state.getValue(FACING))); }

    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case SOUTH -> SOUTH;
            case EAST -> EAST;
            case WEST -> WEST;
            default -> NORTH;
        };
    }

    /** Only on the side of a wall: clicking the floor or a ceiling places nothing. */
    @Override public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        if (!face.getAxis().isHorizontal()) return null;
        BlockState state = defaultBlockState().setValue(FACING, face);
        return state.canSurvive(context.getLevel(), context.getClickedPos()) ? state : null;
    }

    @Override protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        BlockPos wall = pos.relative(facing.getOpposite());
        return level.getBlockState(wall).isFaceSturdy(level, wall, facing);
    }

    /** It falls with its wall. */
    @Override protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level,
                                               BlockPos pos, BlockPos neighborPos) {
        return direction == state.getValue(FACING).getOpposite() && !state.canSurvive(level, pos)
                ? net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()
                : super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (player instanceof ServerPlayer server) server.displayClientMessage(read(server), true);
        return InteractionResult.CONSUME;
    }

    /** The page in words: "Day 23. The next Eclipse is day 30: in 7 days, at noon." */
    public static Component read(ServerPlayer player) {
        var server = player.getServer();
        long today = com.jayptucker.heroesevolved.data.EclipseCalendar.day(server.overworld().getDayTime());
        var sky = com.jayptucker.heroesevolved.data.EclipseSky.of(player.level());
        long days = EclipseService.daysToNext(server, sky);
        // Shortcut: with Eclipses switched off the page still draws the next date; draw it blank if admins ask for it.
        if (days >= 0 && !WorldEvent.ECLIPSE.on(player.level()))
            return Component.literal("Day " + (today + 1) + ". No Eclipse is coming.");
        boolean ring = days < 0 ? EclipseService.isRing(server, sky) : EclipseService.nextIsRing(server, sky);
        String text = days < 0 ? "Day " + (today + 1) + (ring ? ". The ring of fire is today, and it has begun." : ". The Eclipse is happening now.")
                : days == 0 ? "Day " + (today + 1) + ". The Eclipse is today, at noon."
                : "Day " + (today + 1) + ". The next Eclipse is day " + (today + days + 1) + ": in " + days
                + (days == 1 ? " day" : " days") + ", at noon.";
        if (ring && days >= 0) text += " It will be a ring of fire.";
        return Component.literal(text).withStyle(days <= 0 ? ChatFormatting.GOLD : ChatFormatting.WHITE);
    }

    @Override protected boolean hasAnalogOutputSignal(BlockState state) { return true; }

    @Override protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof EclipseCalendarBlockEntity calendar ? calendar.signal() : 0;
    }

    @Override public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new EclipseCalendarBlockEntity(pos, state);
    }

    @Override public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, ModBlocks.ECLIPSE_CALENDAR_ENTITY.get(), EclipseCalendarBlockEntity::serverTick);
    }
}
