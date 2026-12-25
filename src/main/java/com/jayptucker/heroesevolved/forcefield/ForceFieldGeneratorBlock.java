package com.jayptucker.heroesevolved.forcefield;

import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * The Force Field Generator: it burns Forge Energy to hold a wall round itself that only True Blue breaks (docs/force-field.md).
 * <ul>
 *   <li>Use: its screen. How far out the wall stands, who may walk through it, off and on, and the next level.</li>
 *   <li>Use it with a Field Coil: fit what the next level takes, if you have that many. A coil shows on it for each level.</li>
 *   <li>A redstone signal switches it off while it lasts. A comparator reads how full it is.</li>
 * </ul>
 */
public final class ForceFieldGeneratorBlock extends BaseEntityBlock {
    public static final MapCodec<ForceFieldGeneratorBlock> CODEC = simpleCodec(ForceFieldGeneratorBlock::new);
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    public static final IntegerProperty LEVEL = IntegerProperty.create("level", 1, FieldGeometry.LEVELS);
    private static final VoxelShape SHAPE = net.minecraft.world.phys.shapes.Shapes.or(Block.box(0, 0, 0, 16, 5, 16), Block.box(3, 5, 3, 13, 16, 13));

    public ForceFieldGeneratorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ACTIVE, false).setValue(LEVEL, 1));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(ACTIVE, LEVEL); }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }
    @Override public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new ForceFieldGeneratorBlockEntity(pos, state); }

    @Override public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(LEVEL, FieldGeometry.level(context.getItemInHand().getOrDefault(ModItems.FIELD_LEVEL.get(), 1)));
    }
    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        super.setPlacedBy(level, pos, state, by, stack);
        if (by instanceof ServerPlayer p && level.getBlockEntity(pos) instanceof ForceFieldGeneratorBlockEntity g) g.owned(p.getUUID(), p.getGameProfile().getName());
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!level.mayInteract(player, pos)) return InteractionResult.FAIL;
        if (player instanceof ServerPlayer p && level.getBlockEntity(pos) instanceof ForceFieldGeneratorBlockEntity g) PacketDistributor.sendToPlayer(p, g.screen(p, com.jayptucker.heroesevolved.network.FieldScreenPayload.OPENS));
        return InteractionResult.CONSUME;
    }
    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(ModItems.FIELD_COIL.get())) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        if (!level.mayInteract(player, pos)) return ItemInteractionResult.FAIL;
        if (player instanceof ServerPlayer p && level.getBlockEntity(pos) instanceof ForceFieldGeneratorBlockEntity g) p.displayClientMessage(FieldActions.upgrade(p, g), true);
        return ItemInteractionResult.CONSUME;
    }

    /** Nothing blows it up while its wall stands ({@link Fields#blast}), nor breaks it who may not ({@link Fields#keepsOff}). */
    @Override public float getExplosionResistance(BlockState state, BlockGetter level, BlockPos pos, net.minecraft.world.level.Explosion explosion) {
        return state.getValue(ACTIVE) ? 3_600_000 : super.getExplosionResistance(state, level, pos, explosion);
    }
    /** Gone, so is its wall. */
    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (!state.is(now.getBlock()) && level.getBlockEntity(pos) instanceof ForceFieldGeneratorBlockEntity g && g.field() != null) g.field().stands(false);
        super.onRemove(state, level, pos, now, moved);
    }

    @Override protected boolean hasAnalogOutputSignal(BlockState state) { return true; }
    @Override protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof ForceFieldGeneratorBlockEntity g) || g.stored() <= 0) return 0;
        return 1 + (int) (14L * g.stored() / g.capacity());
    }
}
