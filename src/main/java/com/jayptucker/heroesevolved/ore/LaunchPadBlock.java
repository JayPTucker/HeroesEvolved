package com.jayptucker.heroesevolved.ore;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.Airborne;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.PlayerFlyableFallEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * A Launch Pad: two rails of Polarite, one of each pole, that throw whatever steps on them the way they point. Up to
 * {@link #MOST} in a row, pointing the same way, throw harder: the last one counts those behind it ({@link #row}). Whoever is thrown
 * keeps their speed until they come down ({@link #glide}) and that landing doesn't hurt. Hold Sneak to walk over one; a redstone
 * signal switches it off.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class LaunchPadBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<LaunchPadBlock> CODEC = simpleCodec(LaunchPadBlock::new);
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 2, 16);
    /** The most pads that add up, what one gives and what each more adds: along, then up, in blocks a tick. */
    public static final int MOST = 4;
    static final double ALONG = 1.05, ALONG_MORE = .5, UP = .72, UP_MORE = .13;
    /** How much of their speed they keep each tick in the air (air alone keeps .91 of it), and for how long at most. */
    static final double KEEPS = .992;
    static final int LONGEST = 160;
    /** How high over a pad's floor feet are still on it: its rails, and a little for whoever is just coming down. */
    private static final double ON = .25;

    /** Who is in the air off one, which way, and since when: a map for each side, since a player is moved by their own client. */
    private record Thrown(Vec3 along, long at) {}
    private static final Map<Entity, Thrown> THROWN = new WeakHashMap<>(), THROWN_HERE = new WeakHashMap<>();
    private static Map<Entity, Thrown> thrown(Level level) { return level.isClientSide ? THROWN_HERE : THROWN; }

    public LaunchPadBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POWERED, false));
    }

    @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, POWERED); }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }
    @Override protected boolean isPathfindable(BlockState state, PathComputationType type) { return false; }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState().setValue(FACING, context.getHorizontalDirection()).setValue(POWERED, context.getLevel().hasNeighborSignal(context.getClickedPos()));
        return state.canSurvive(context.getLevel(), context.getClickedPos()) ? state : null;
    }
    @Override protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) { return Block.canSupportRigidBlock(level, pos.below()); }

    @Override protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block by, BlockPos from, boolean moved) {
        if (level.isClientSide) return;
        if (!state.canSurvive(level, pos)) { level.destroyBlock(pos, true); return; }
        boolean powered = level.hasNeighborSignal(pos);
        if (powered != state.getValue(POWERED)) {
            level.setBlock(pos, state.setValue(POWERED, powered), Block.UPDATE_CLIENTS);
            level.playSound(null, pos, powered ? SoundEvents.COPPER_BULB_TURN_OFF : SoundEvents.COPPER_BULB_TURN_ON, SoundSource.BLOCKS, .6F, 1.2F);
        }
    }

    /** How many pads in a row end at {@code pos}, itself included. */
    public static int row(BlockGetter level, BlockPos pos, Direction way) {
        int n = 1;
        for (BlockPos at = pos.relative(way.getOpposite()); n < MOST; at = at.relative(way.getOpposite()), n++) {
            BlockState behind = level.getBlockState(at);
            if (!(behind.getBlock() instanceof LaunchPadBlock) || behind.getValue(FACING) != way || behind.getValue(POWERED)) break;
        }
        return n;
    }

    /** The push of {@code n} pads, one way and up. */
    public static Vec3 push(Direction way, int n) {
        return Vec3.atLowerCornerOf(way.getNormal()).scale(ALONG + ALONG_MORE * (n - 1)).add(0, UP + UP_MORE * (n - 1), 0);
    }

    /**
     * It is too thin to be stepped on (the game asks the block a fifth of a block under the feet): it is what stands in it. Only
     * whoever's middle is over this pad, with their feet on it; holding Sneak they walk over it.
     */
    @Override protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (state.getValue(POWERED) || !entity.blockPosition().equals(pos) || entity.getY() > pos.getY() + ON || entity.getDeltaMovement().y > .05
                || entity.isPassenger() || entity.isSteppingCarefully() || entity.isSpectator() || entity instanceof Player p && p.getAbilities().flying) return;
        Thrown last = thrown(level).get(entity);
        if (last != null && level.getGameTime() - last.at < 4) return;
        Direction way = state.getValue(FACING);
        // The last of a row does it: standing on an earlier one, its rails only carry you on to the next.
        BlockState next = level.getBlockState(pos.relative(way));
        if (next.getBlock() instanceof LaunchPadBlock && next.getValue(FACING) == way && !next.getValue(POWERED)) {
            if (moves(entity)) { Vec3 on = Vec3.atLowerCornerOf(way.getNormal()).scale(.45); entity.setDeltaMovement(on.x, entity.getDeltaMovement().y, on.z); }
            return;
        }
        int n = row(level, pos, way);
        Vec3 push = push(way, n);
        thrown(level).put(entity, new Thrown(push.multiply(1, 0, 1), level.getGameTime()));
        if (moves(entity)) {
            // Off the middle of the pad, so a row of landing pads can be hit again and again.
            entity.setDeltaMovement(push);
            entity.hasImpulse = true;
            entity.setOnGround(false);
        }
        entity.resetFallDistance();
        if (!(level instanceof ServerLevel server)) return;
        if (entity instanceof ServerPlayer p) Airborne.moved(p);
        Vec3 from = Vec3.atBottomCenterOf(pos).add(0, .15, 0);
        SetPiecePayload.send(server, Piece.PAD_THROW, from, from.add(Vec3.atLowerCornerOf(way.getNormal())), n, null);
        level.playSound(null, pos, SoundEvents.BREEZE_JUMP, SoundSource.BLOCKS, .9F, .7F + .12F * n);
        level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, .8F, .6F + .1F * n);
    }

    /** Whether this side moves {@code entity}: a player's own client does, and what they ride; the server everything else. */
    private static boolean moves(Entity entity) { return entity instanceof Player p ? p.isLocalPlayer() : entity.isControlledByLocalInstance(); }

    /** Whatever the server moves flies as a player does ({@link #glide}). */
    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (!THROWN.isEmpty()) for (Entity e : List.copyOf(THROWN.keySet())) if (!(e instanceof Player)) glide(e);
    }

    /** One tick in the air off a pad, for whatever this side moves (a player's own client calls it for them): they keep their speed until they come down. */
    public static void glide(Entity entity) {
        Thrown t = thrown(entity.level()).get(entity);
        if (t == null) return;
        long since = entity.level().getGameTime() - t.at;
        if (since < 2) return;
        if (since > LONGEST || entity.onGround() || entity.isInWater() || entity.isPassenger() || entity.horizontalCollision || entity.isShiftKeyDown()
                || entity instanceof Player p && (p.getAbilities().flying || p.isFallFlying())) {
            thrown(entity.level()).remove(entity);
            return;
        }
        // (Travelling through air loses 9% of it straight after.)
        Vec3 v = entity.getDeltaMovement(), keep = t.along.scale(Math.pow(KEEPS, since));
        entity.setDeltaMovement(keep.x, v.y, keep.z);
    }

    /** Coming down off one hurts nobody. */
    @SubscribeEvent
    public static void landed(LivingFallEvent event) { if (!event.getEntity().level().isClientSide && soft(event.getEntity())) event.setDamageMultiplier(0); }
    @SubscribeEvent
    public static void flyer(PlayerFlyableFallEvent event) { THROWN.remove(event.getEntity()); }

    private static boolean soft(Entity e) {
        Thrown t = THROWN.remove(e);
        return t != null && e.level().getGameTime() - t.at <= LONGEST;
    }
}
