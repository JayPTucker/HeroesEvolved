package com.jayptucker.heroesevolved.cryo;

import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;

import java.util.Iterator;

/**
 * Ice and snow that melt back to exactly what was there before.
 *
 * <p>Walls replace air, plants or water. Domes also frost exposed solid surfaces,
 * preserving original states and avoiding containers, occupied blocks and protected
 * terrain. Thaw restores the original state unless someone changed the ice.
 * Restoration is batched during play and completed when the server stops.</p>
 *
 * <p>None of it is ever anyone's to keep: mined, it drops nothing ({@code events/CryoEvents}).</p>
 */
public final class TemporaryBlocks {
    private record Key(ServerLevel level, BlockPos pos) {}
    private static final java.util.Map<Key, Placed> PLACED = new java.util.LinkedHashMap<>();
    public static final int MAX_MELTS_PER_TICK = 96;
    /** Two holding camps (about 2,500 blocks each with their levelled ground) and the cold powers' walls together. */
    private static final int MAXIMUM_PLACED = 12_000;

    /** Grass with something solid standing on it for a while dies under it, and is green again afterwards: what it was. */
    private static final java.util.Map<Key, BlockState> TURF = new java.util.HashMap<>();

    private TemporaryBlocks() {
    }

    /**
     * Whether {@code now} is still what was put there. A fence changes shape when a neighbour goes, leaves count their
     * distance, and earth greens or dies on its own: none of that is somebody's change, and it must still be taken away.
     */
    private static boolean still(BlockState placed, BlockState now) {
        return now.equals(placed) || !placed.isAir() && now.is(placed.getBlock()) || earth(placed) && earth(now);
    }
    private static boolean earth(BlockState state) { return state.is(Blocks.DIRT) || state.getBlock() instanceof net.minecraft.world.level.block.SpreadingSnowyDirtBlock; }

    /** Whether {@code state}, at {@code pos}, is only standing there for a while: nobody gets anything out of it. */
    public static boolean borrowed(ServerLevel level, BlockPos pos, BlockState state) {
        Placed placed = PLACED.get(new Key(level, pos));
        return placed != null && !state.isAir() && still(placed.placed, state);
    }

    /**
     * @param player whose permissions apply, or null for scripted moments
     * @return true if the block was placed
     */
    public static boolean place(
            ServerLevel level,
            BlockPos pos,
            BlockState state,
            int durationTicks,
            ServerPlayer player
    ) {
        return place(level, pos, state, durationTicks, player, false, false, Block.UPDATE_ALL);
    }

    /**
     * Scenery an event puts up and takes down again (a Company camp): as {@link #place}, but it may also replace the
     * ground (grass, dirt, stone, sand) and water, to level a pad or lay a road. Never a log or leaves (a tree would
     * shed its crown), a block entity, another fluid or anything unbreakable. Restored by {@link #restoreBlock}.
     */
    public static boolean scenery(ServerLevel level, BlockPos pos, BlockState state, int durationTicks) {
        return scenery(level, pos, state, durationTicks, false);
    }

    /**
     * As {@link #scenery(ServerLevel, BlockPos, BlockState, int)}; {@code quiet} tells no neighbour, for clearing a plant:
     * taking one half of a tall plant away with updates takes the other with it, unrecorded, and it never comes back.
     */
    public static boolean scenery(ServerLevel level, BlockPos pos, BlockState state, int durationTicks, boolean quiet) {
        if (!level.isLoaded(pos)) return false;
        BlockState original = level.getBlockState(pos);
        if (original.equals(state) || original.is(net.minecraft.tags.BlockTags.LOGS) || original.is(net.minecraft.tags.BlockTags.LEAVES)
                || original.getDestroySpeed(level, pos) < 0
                || !original.getFluidState().isEmpty() && !original.getFluidState().is(Fluids.WATER)) return false;
        return place(level, pos, state, durationTicks, null, false, true, quiet ? Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE : Block.UPDATE_ALL);
    }

    /**
     * Takes any natural block up for a while and leaves air (a Heavyweight's trees, walls and slabs of ground,
     * {@code heavyweight/Ground}). Unlike {@link #scenery} it takes logs and leaves too, and tells no neighbour, so a
     * crown isn't shed and a plant beside it doesn't pop. Put back like everything here, a crash included, unless
     * {@link #keep} says whoever took it has built with it.
     */
    public static boolean lift(ServerLevel level, BlockPos pos, int durationTicks, ServerPlayer player) {
        if (!level.isLoaded(pos) || PLACED.size() >= MAXIMUM_PLACED) return false;
        Key key = new Key(level, pos.immutable());
        BlockState original = level.getBlockState(pos), air = Blocks.AIR.defaultBlockState();
        Placed previous = PLACED.get(key);
        if (original.isAir() || original.getDestroySpeed(level, pos) < 0 || level.getBlockEntity(pos) != null
                || !original.getFluidState().isEmpty() || previous != null && still(previous.placed, original)
                || !WorldMutationPolicy.canEdit(player, level, pos)) return false;
        long expires = level.getGameTime() + durationTicks;
        remember(level, new FrostRecovery(key.pos, original, air, expires));
        if (!level.setBlock(pos, air, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE)) { forgetRecovery(level, pos); return false; }
        put(key, new Placed(level, key.pos, original, air, expires, false));
        return true;
    }

    /** What stood at {@code pos} is gone for good: whoever took it up has put it down somewhere else. */
    public static void keep(ServerLevel level, BlockPos pos) {
        if (PLACED.remove(new Key(level, pos.immutable())) != null && level.hasChunkAt(pos)) forgetRecovery(level, pos);
    }

    static boolean freezeSolid(ServerLevel level, BlockPos pos, int durationTicks, ServerPlayer player) {
        return freezeSolid(level, pos, FrostConstructBlock.Form.SURFACE, durationTicks, player);
    }

    /** {@code form} keeps a slab's height: a frozen bottom slab is the low half of frost, not a full block. */
    static boolean freezeSolid(ServerLevel level, BlockPos pos, FrostConstructBlock.Form form, int durationTicks,
                               ServerPlayer player) {
        return place(level, pos, CryoBridge.state(form), durationTicks, player, true, false, Block.UPDATE_ALL);
    }

    private static boolean place(ServerLevel level, BlockPos pos, BlockState state, int durationTicks,
                                 ServerPlayer player, boolean freezeSolid, boolean anyGround, int flags) {
        com.jayptucker.heroesevolved.hydro.Waters.iced(level, pos, player);
        Key key = new Key(level, pos.immutable());
        if ((PLACED.size() >= MAXIMUM_PLACED && !PLACED.containsKey(key)) || !level.isLoaded(pos)
                || level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos)) return false;
        BlockState original = level.getBlockState(pos);
        Placed previous = PLACED.get(key);
        boolean replacingTemporary = previous != null && still(previous.placed, original);
        if (freezeSolid && replacingTemporary) return false;
        if (replacingTemporary && original.equals(state)) return refresh(level, pos, durationTicks, player);
        boolean water = original.getFluidState().is(Fluids.WATER) && original.is(Blocks.WATER);
        boolean replaceable = original.isAir() || (original.canBeReplaced() && original.getFluidState().isEmpty());
        AABB occupied = FrostConstructBlock.isFrost(state) ? state.getCollisionShape(level, pos).bounds().move(pos) : new AABB(pos);
        if ((!freezeSolid && !anyGround && !replaceable && !water && !replacingTemporary) || level.getBlockEntity(pos) != null
                || !level.getEntities(null, occupied).isEmpty()) return false;
        if (player != null && !WorldMutationPolicy.canEdit(player, level, pos)) return false;
        // A Sunborn's light goes out by itself: put back afterwards, nothing would ever put it out.
        BlockState saved = replacingTemporary ? previous.original
                : com.jayptucker.heroesevolved.sunborn.SunbornNodes.lights(level, pos) ? Blocks.AIR.defaultBlockState() : original;
        long expires = Math.max(replacingTemporary ? previous.meltAt : 0, level.getGameTime() + durationTicks);
        remember(level, new FrostRecovery(pos.immutable(), saved, state, expires));
        boolean placed;
        placing++;
        try {
            placed = player == null ? level.setBlock(pos, state, flags) : WorldMutationPolicy.place(player, level, pos, state);
        } finally { placing--; }
        if (!placed) {
            if (replacingTemporary) remember(level, new FrostRecovery(pos.immutable(), previous.original, previous.placed, previous.meltAt));
            else forgetRecovery(level, pos);
            return false;
        }
        put(key, new Placed(level, pos.immutable(), saved, state, expires, true));
        BlockPos under = pos.below();
        if (level.getBlockState(under).getBlock() instanceof net.minecraft.world.level.block.SpreadingSnowyDirtBlock && !isTemporary(level, under))
            TURF.putIfAbsent(new Key(level, under), level.getBlockState(under));
        return true;
    }

    /** Above nought while a temporary block is going down: sealed ground lets one stand in open air ({@code dungeon/Sealed}). */
    private static int placing;
    public static boolean placing() { return placing > 0; }

    /**
     * Takes a block out for {@code durationTicks} (Entropy: it fell to powder), leaving air, and tells no neighbour, so what
     * hangs on it stays hanging and what is beside it keeps its shape. Never a block entity, a fluid or anything unbreakable.
     * It comes back exactly as it was, but waits while somebody stands where it was ({@link #blocked}).
     */
    public static boolean hollow(ServerLevel level, BlockPos pos, int durationTicks, ServerPlayer player) {
        Key key = new Key(level, pos.immutable());
        Placed previous = PLACED.get(key);
        if (PLACED.size() >= MAXIMUM_PLACED || !level.hasChunkAt(pos) || level.isOutsideBuildHeight(pos)) return false;
        BlockState original = level.getBlockState(pos);
        if (original.isAir()) return previous != null && previous.placed.isAir() && refresh(level, pos, durationTicks, player);
        if (previous != null && still(previous.placed, original)) return restore(level, pos, null);
        if (level.getBlockEntity(pos) != null || original.getDestroySpeed(level, pos) < 0 || !original.getFluidState().isEmpty()) return false;
        if (player != null && !WorldMutationPolicy.canEdit(player, level, pos)) return false;
        BlockState air = Blocks.AIR.defaultBlockState();
        long expires = level.getGameTime() + durationTicks;
        remember(level, new FrostRecovery(pos.immutable(), original, air, expires));
        if (!level.setBlock(pos, air, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE)) { forgetRecovery(level, pos); return false; }
        put(key, new Placed(level, key.pos, original, air, expires, false));
        return true;
    }

    /** A hole ({@link #hollow}) that a body, or part of one, is in: the block waits rather than closing on them. */
    private static boolean blocked(Placed placed) {
        if (!placed.placed.isAir() || placed.original.isAir()) return false;
        var shape = placed.original.getCollisionShape(placed.level, placed.pos);
        return !shape.isEmpty() && !placed.level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, shape.bounds().move(placed.pos).deflate(.02), e -> !e.isSpectator()).isEmpty();
    }

    public static boolean isTemporary(ServerLevel level, BlockPos pos) {
        Placed placed = PLACED.get(new Key(level, pos));
        return placed != null && level.hasChunkAt(pos) && still(placed.placed, level.getBlockState(pos));
    }

    public static boolean refresh(ServerLevel level, BlockPos pos, int duration, ServerPlayer owner) {
        Key key = new Key(level, pos.immutable());
        Placed placed = PLACED.get(key);
        // Only the melt time moves and no block changes, so probe without a break event (an ice ride refreshes every tick).
        if (placed == null || !level.hasChunkAt(pos) || !still(placed.placed, level.getBlockState(pos))
                || owner != null && !WorldMutationPolicy.mayAffect(owner, level, pos)) return false;
        long expires = Math.max(placed.meltAt, level.getGameTime() + Math.max(1, duration));
        put(key, new Placed(level, key.pos, placed.original, placed.placed, expires, placed.effects));
        remember(level, new FrostRecovery(key.pos, placed.original, placed.placed, expires));
        return true;
    }

    /**
     * Records what is at {@code pos} now as what was placed there, if it is still the same block. Fences, bars and panes
     * change shape as their neighbours go up, so a block placed early would otherwise read as someone's change and be
     * left behind; scenery calls this once it is built ({@code company/Camp}).
     */
    public static void settle(ServerLevel level, BlockPos pos) {
        Key key = new Key(level, pos.immutable());
        Placed placed = PLACED.get(key);
        if (placed == null || !level.hasChunkAt(pos)) return;
        BlockState now = level.getBlockState(pos);
        if (now.equals(placed.placed) || !now.is(placed.placed.getBlock())) return;
        put(key, new Placed(level, key.pos, placed.original, now, placed.meltAt, placed.effects));
        remember(level, new FrostRecovery(key.pos, placed.original, now, placed.meltAt));
    }

    /**
     * As {@link #restore}, but puts back what was there whenever the same block is still in place, whatever its state
     * now (a gate opened, bars that lost a neighbour): for scenery an event takes down. Anything else there is left alone.
     */
    public static boolean restoreBlock(ServerLevel level, BlockPos pos) {
        Key key = new Key(level, pos.immutable());
        Placed placed = PLACED.get(key);
        if (placed == null || !level.hasChunkAt(pos)) return false;
        BlockState now = level.getBlockState(pos);
        if (!now.equals(placed.placed) && now.is(placed.placed.getBlock()))
            placed = new Placed(level, key.pos, placed.original, now, placed.meltAt, placed.effects);
        PLACED.remove(key);
        melt(placed, false);
        return true;
    }

    /** Reshaping only restores still-owned temporary material; a player's subsequent edits are preserved. */
    public static boolean restore(ServerLevel level, BlockPos pos, ServerPlayer owner) {
        Key key = new Key(level, pos.immutable());
        Placed placed = PLACED.get(key);
        if (placed == null || !level.hasChunkAt(pos) || owner != null && !WorldMutationPolicy.canEdit(owner, level, pos)) return false;
        PLACED.remove(key);
        melt(placed, false);
        return true;
    }

    public static boolean freezeWater(ServerLevel level, BlockPos pos, ServerPlayer owner) {
        BlockState original = level.getBlockState(pos);
        if (!original.is(Blocks.WATER) || !original.getFluidState().isSource() || !level.getBlockState(pos.above()).isAir()) return false;
        return place(level, pos, Blocks.FROSTED_ICE.defaultBlockState(), 120, owner);
    }

    /**
     * Freezes still water into frosted ice, which Minecraft melts back to
     * water on its own (the same ice Frost Walker makes).
     */
    public static boolean freezeWater(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!state.is(Blocks.WATER) || !state.getFluidState().isSource()
                || !level.getBlockState(pos.above()).isAir()) {
            return false;
        }
        level.setBlockAndUpdate(pos, Blocks.FROSTED_ICE.defaultBlockState());
        level.scheduleTick(pos, Blocks.FROSTED_ICE,
                Mth.nextInt(level.getRandom(), 60, 120));
        return true;
    }

    /** Coat exposed terrain in reversible ice; containers and player changes remain intact. */
    public static boolean frostSurface(ServerLevel level, BlockPos pos, int duration, ServerPlayer owner) {
        return frostSurface(level, pos, duration, owner, Blocks.PACKED_ICE.defaultBlockState());
    }

    static boolean frostSurface(ServerLevel level, BlockPos pos, int duration, ServerPlayer owner, BlockState ice) {
        if (!level.hasChunkAt(pos) || level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos)
                || !owner.mayBuild() || !level.mayInteract(owner, pos)) return false;
        com.jayptucker.heroesevolved.hydro.Waters.iced(level, pos, owner);
        Key key = new Key(level, pos.immutable());
        Placed previous = PLACED.get(key);
        BlockState original = level.getBlockState(pos);
        if (previous != null && original.equals(previous.placed)) {
            put(key, new Placed(level, key.pos, previous.original, previous.placed,
                    Math.max(previous.meltAt, level.getGameTime() + duration), previous.effects));
            remember(level, new FrostRecovery(key.pos, previous.original, previous.placed,
                    Math.max(previous.meltAt, level.getGameTime() + duration)));
            return true;
        }
        if (PLACED.size() >= MAXIMUM_PLACED || original.isAir() || original.is(Blocks.PACKED_ICE)
                || original.is(Blocks.BLUE_ICE) || original.is(Blocks.ICE) || original.is(Blocks.FROSTED_ICE)
                || original.getDestroySpeed(level, pos) < 0 || level.getBlockEntity(pos) != null
                || (!original.getFluidState().isEmpty() && !original.is(Blocks.WATER))
                || !level.getEntities(null, new AABB(pos)).isEmpty()) return false;
        BlockState above = level.getBlockState(pos.above());
        // Converting a plant's support block would break it through neighbor updates.
        // Leave decorated surfaces intact instead of dropping or losing those plants.
        if (!above.isAir()) return false;
        // WorldMutationPolicy.place below posts the one break event (it was posted here as well until December 2026, so
        // every frosted block was recorded as broken twice).
        remember(level, new FrostRecovery(pos.immutable(), original, ice, level.getGameTime() + duration));
        if (!WorldMutationPolicy.place(owner, level, pos, ice)) { forgetRecovery(level, pos); return false; }
        put(key, new Placed(level, pos.immutable(), original, ice, level.getGameTime() + duration, false));
        return true;
    }

    public static void tick(MinecraftServer server) {
        int tick = server.getTickCount();
        if (PLACED.isEmpty() || tick < nextWalk) return;
        Iterator<Placed> iterator = PLACED.values().iterator();
        int melts = 0, walked = 0;
        long deadline = System.nanoTime() + 2_000_000, soonest = Long.MAX_VALUE;
        boolean finished = true;
        while (iterator.hasNext()) {
            if (melts >= MAX_MELTS_PER_TICK || (++walked & 31) == 0 && System.nanoTime() >= deadline) { finished = false; break; }
            Placed placed = iterator.next();
            if (placed.level.getServer() != server) continue;
            long wait = placed.meltAt - placed.level.getGameTime();
            if (wait <= 0 && placed.level.hasChunkAt(placed.pos) && !blocked(placed)) {
                melt(placed, placed.effects); iterator.remove(); melts++;
            } else soonest = Math.min(soonest, wait <= 0 ? UNLOADED_RETRY_TICKS : wait);
        }
        // A world's clock never runs ahead of the server's ticks, so nothing comes due before then; still, look again at
        // least every ten seconds, in case another mod moves a world's clock on.
        nextWalk = finished ? tick + (int) Math.min(soonest, LONGEST_WAIT_TICKS) : tick + 1;
    }

    /**
     * The server tick before which nothing placed can be due. Thousands of blocks may stand (a holding camp is about
     * 2,500), and walking them all every tick to melt none cost up to a millisecond a tick (December 2026 performance
     * audit). Lowered by every {@link #put}; worked out again by each full walk.
     */
    private static int nextWalk;
    /** How often a block that is due but stands in an unloaded chunk is looked at again. */
    private static final int UNLOADED_RETRY_TICKS = 10, LONGEST_WAIT_TICKS = 200;

    private static void put(Key key, Placed placed) {
        PLACED.put(key, placed);
        long wait = Math.max(0, placed.meltAt - placed.level.getGameTime());
        nextWalk = (int) Math.min(nextWalk, Math.min((long) placed.level.getServer().getTickCount() + wait, Integer.MAX_VALUE));
    }

    /** Restores everything at once; called when the server stops. */
    public static void meltAll() {
        for (Placed placed : java.util.List.copyOf(PLACED.values())) {
            if (placed.level.hasChunkAt(placed.pos)) melt(placed, false);
        }
        PLACED.clear();
        TURF.clear();
        nextWalk = 0;
    }

    /** Nothing solid stands at {@code pos} any more: the grass that died under it is grass again. */
    private static void green(ServerLevel level, BlockPos pos) {
        BlockPos under = pos.below();
        BlockState turf = TURF.remove(new Key(level, under));
        if (turf != null && level.getBlockState(under).is(Blocks.DIRT) && !level.getBlockState(pos).isSolidRender(level, pos)) level.setBlock(under, turf, Block.UPDATE_ALL);
    }

    private static void melt(Placed placed, boolean effects) {
        ServerLevel level = placed.level;
        // Someone mined or replaced it already: leave their change alone. (Water or a plant in a hole is nobody's change.)
        BlockState now = level.getBlockState(placed.pos);
        if (!still(placed.placed, now) && !(placed.placed.isAir() && !placed.original.isAir() && now.canBeReplaced())) {
            forgetRecovery(level, placed.pos);
            green(level, placed.pos);
            return;
        }
        // Half of a pair (a door, tall grass) comes back without reshaping the other half, which has its own record:
        // with neighbour updates the first half back breaks the second before its turn, and what was under it is lost.
        boolean half = placed.placed.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                || placed.original.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF);
        placing++;
        try { level.setBlock(placed.pos, placed.original, half ? Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE : Block.UPDATE_ALL); }
        finally { placing--; }
        green(level, placed.pos);
        forgetRecovery(level, placed.pos);
        if (effects) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, placed.placed),
                    placed.pos.getX() + 0.5D, placed.pos.getY() + 0.5D,
                    placed.pos.getZ() + 0.5D, 6, 0.3D, 0.3D, 0.3D, 0.05D);
            level.sendParticles(ParticleTypes.DRIPPING_WATER,
                    placed.pos.getX() + 0.5D, placed.pos.getY() + 0.2D,
                    placed.pos.getZ() + 0.5D, 2, 0.3D, 0.1D, 0.3D, 0.0D);
            if (level.getRandom().nextFloat() < 0.15F) {
                level.playSound(null, placed.pos, SoundEvents.GLASS_BREAK,
                        SoundSource.BLOCKS, 0.3F, 1.6F);
            }
        }
    }

    private record Placed(
            ServerLevel level,
            BlockPos pos,
            BlockState original,
            BlockState placed,
            long meltAt,
            boolean effects
    ) {
    }

    private static void remember(ServerLevel level, FrostRecovery recovery) {
        var chunk = level.getChunkAt(recovery.pos());
        var entries = new java.util.ArrayList<>(chunk.getData(com.jayptucker.heroesevolved.data.ModDataAttachments.FROST_RECOVERY));
        entries.removeIf(entry -> entry.pos().equals(recovery.pos())); entries.add(recovery);
        chunk.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.FROST_RECOVERY, java.util.List.copyOf(entries));
        chunk.setUnsaved(true);
    }
    private static void forgetRecovery(ServerLevel level, BlockPos pos) {
        var chunk = level.getChunkAt(pos);
        var entries = new java.util.ArrayList<>(chunk.getData(com.jayptucker.heroesevolved.data.ModDataAttachments.FROST_RECOVERY));
        if (entries.removeIf(entry -> entry.pos().equals(pos))) {
            chunk.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.FROST_RECOVERY, java.util.List.copyOf(entries));
            chunk.setUnsaved(true);
        }
    }
    public static void recover(ServerLevel level, net.minecraft.world.level.chunk.LevelChunk chunk) {
        // Asked on every chunk load: getData would attach (and later save) an empty list to every chunk in the world.
        if (!chunk.hasData(com.jayptucker.heroesevolved.data.ModDataAttachments.FROST_RECOVERY)) return;
        for (FrostRecovery entry : chunk.getData(com.jayptucker.heroesevolved.data.ModDataAttachments.FROST_RECOVERY)) {
            if (new net.minecraft.world.level.ChunkPos(entry.pos()).equals(chunk.getPos())
                    && still(entry.placed(), chunk.getBlockState(entry.pos())))
                put(new Key(level, entry.pos()), new Placed(level, entry.pos(), entry.original(), entry.placed(), entry.expires(), false));
        }
    }
}
