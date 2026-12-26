package com.jayptucker.heroesevolved.builds;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.village.PlayerBuilt;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Sets a {@link Wreck} down where it struck, as much of it in a tick as there is time for ({@link #step}), so nobody's game
 * stops however big it is. A great one a chunk at a time from its middle outwards: its ground first ({@link BuildGround#shape}),
 * its cellars, then its blocks from the bottom up. Then the pieces and loose blocks round it, on whatever they find there.
 * Once it all stands: what is in its chests, a prop for whatever lost its wall, the edges joined as blocks do, and all of it
 * a player's.
 */
final class SetDown {
    /** {@code at}'s height is unset for what lies on whatever is there when its turn comes. */
    private record Put(BlockPos at, BlockState state, @Nullable CompoundTag data) {}

    /** Where a great wreck's blocks go, sorted out by chunk before it strikes, off the server's thread. */
    record Sorted(Wreck wreck, BlockPos foot, long[] chunks, Long2ObjectOpenHashMap<List<Put>> puts) {
        static Sorted of(Wreck wreck, BlockPos foot) {
            Long2ObjectOpenHashMap<List<Put>> puts = new Long2ObjectOpenHashMap<>();
            Wreck.Land land = wreck.land;
            // (One that isn't great has none: it needs no sorting.)
            if (land == null) return new Sorted(wreck, foot, new long[0], puts);
            for (BlockPos room : wreck.rooms) add(puts, new Put(foot.offset(room), Blocks.AIR.defaultBlockState(), null));
            for (Wreck.Cell c : wreck.big) add(puts, new Put(foot.offset(c.at()), c.state(), c.data()));
            BlockPos min = foot.offset(land.x0(), 0, land.z0());
            return new Sorted(wreck, foot, HeldChunks.around(min, min.offset(land.wide() - 1, 0, land.deep() - 1)), puts);
        }
        private static void add(Long2ObjectOpenHashMap<List<Put>> puts, Put put) { puts.computeIfAbsent(ChunkPos.asLong(put.at), c -> new ArrayList<>()).add(put); }
    }

    private enum Phase { GROUND, ROUND, CONTENTS, PROPS, JOIN, JOIN_AGAIN, THEIRS, DONE }

    private final ServerLevel level;
    private final Wreck wreck;
    /** Where the middle of it struck. */
    private final BlockPos middle;
    /** What stands of it, once set down, and which of that are chests and the like: nothing else is set down over those. */
    private final List<BlockPos> set;
    private final Set<BlockPos> stores;
    private final LongOpenHashSet had = new LongOpenHashSet();
    /** What is written on them or kept in them, put there once they all stand. */
    private final Map<BlockPos, CompoundTag> inside = new HashMap<>();
    private final @Nullable Sorted sorted;
    private Phase phase = Phase.GROUND;
    private List<Put> puts = new ArrayList<>();
    private List<BlockPos> holders = List.of();
    /** How far through what it is at: {@code puts}, {@code set} or {@code holders}; and which chunk of a great one, and column in it. */
    private int next, chunk = -1, column = 256;
    /** How many of {@code set} stand, as they are gone through at the end. */
    private int stand;
    /** Blocks changed, and the longest any one step took, in nanoseconds (tests). */
    int changed;
    long slowest;

    /** One that isn't great: its crater is dug, and its foot is in it. */
    SetDown(ServerLevel level, Wreck wreck, BlockPos at, List<BlockPos> set, Set<BlockPos> stores) {
        this.level = level; this.wreck = wreck; this.middle = at; this.set = set; this.stores = stores; this.sorted = null;
        BlockPos foot = at.below(2);
        BlockState rubble = Blocks.COARSE_DIRT.defaultBlockState();
        // The ground still under it, so the big piece rests on something.
        Long2IntOpenHashMap lowest = new Long2IntOpenHashMap();
        lowest.defaultReturnValue(Integer.MAX_VALUE);
        for (Wreck.Cell c : wreck.big) { long column = BlockPos.asLong(c.at().getX(), 0, c.at().getZ()); lowest.put(column, Math.min(lowest.get(column), c.at().getY())); }
        lowest.forEach((column, y) -> {
            if (y > 2) return;
            int x = foot.getX() + BlockPos.getX(column), z = foot.getZ() + BlockPos.getZ(column);
            for (int k = 1; k <= 7; k++) {
                BlockPos p = new BlockPos(x, foot.getY() + y - k, z);
                if (level.getBlockState(p).isCollisionShapeFullBlock(level, p)) break;
                puts.add(new Put(p, (x * 7 + z * 13 + k) % 3 == 0 ? Blocks.GRAVEL.defaultBlockState() : rubble, null));
            }
        });
        // (From the bottom, or gravel would fall.)
        puts.sort(Comparator.comparingInt(p -> p.at.getY()));
        for (BlockPos room : wreck.rooms) puts.add(new Put(foot.offset(room), Blocks.AIR.defaultBlockState(), null));
        for (Wreck.Cell c : wreck.big) puts.add(new Put(foot.offset(c.at()), c.state(), c.data()));
    }

    /** A great one. */
    SetDown(ServerLevel level, Sorted sorted, BlockPos at, List<BlockPos> set, Set<BlockPos> stores) {
        this.level = level; this.wreck = sorted.wreck; this.middle = at; this.set = set; this.stores = stores; this.sorted = sorted;
    }

    /** Goes on for up to {@code nanos}; true once all of it stands. */
    boolean step(long nanos) {
        long from = System.nanoTime();
        while (phase != Phase.DONE) {
            // (The clock is looked at now and then: asking it costs as much as a block does. A column dug out of a hill is many.)
            for (int i = 0, most = changed + 100; i < 48 && changed < most && phase != Phase.DONE; i++) one();
            if (System.nanoTime() - from > nanos) break;
        }
        slowest = Math.max(slowest, System.nanoTime() - from);
        free();
        return phase == Phase.DONE;
    }

    /** The next bit of it. */
    private void one() {
        switch (phase) {
            case GROUND, ROUND -> {
                if (next < puts.size()) { put(puts.get(next++)); return; }
                if (phase == Phase.GROUND && sorted != null) {
                    if (column < 256) {
                        long c = sorted.chunks[chunk];
                        changed += BuildGround.shape(level, wreck.land, sorted.foot, ChunkPos.getX(c) * 16 + (column & 15), ChunkPos.getZ(c) * 16 + (column >> 4), level.random);
                        if (++column == 256) take(sorted.puts.remove(c));
                        return;
                    }
                    if (++chunk < sorted.chunks.length) { column = 0; return; }
                    // (Whatever lies past the ground it was given: nothing should.)
                    if (!sorted.puts.isEmpty()) { take(sorted.puts.remove(sorted.puts.keySet().iterator().nextLong())); return; }
                }
                if (phase == Phase.GROUND) { take(round()); phase = Phase.ROUND; return; }
                puts = List.of();
                holders = List.copyOf(inside.keySet());
                go(Phase.CONTENTS);
            }
            case CONTENTS -> { if (next < holders.size()) contents(holders.get(next++)); else go(Phase.PROPS); }
            case PROPS -> { if (next < set.size()) prop(set.get(next++)); else go(Phase.JOIN); }
            case JOIN, JOIN_AGAIN -> { if (next < set.size()) join(set.get(next++)); else go(phase == Phase.JOIN ? Phase.JOIN_AGAIN : Phase.THEIRS); }
            case THEIRS -> {
                if (next == set.size()) { set.subList(stand, next).clear(); go(Phase.DONE); return; }
                BlockPos p = set.get(next++);
                if (level.getBlockState(p).isAir()) return;
                PlayerBuilt.mark(level, p);
                set.set(stand++, p);
            }
            case DONE -> { }
        }
    }

    private void go(Phase to) { phase = to; next = 0; }
    private void take(@Nullable List<Put> more) { puts = more == null ? List.of() : more; next = 0; }

    /** The small pieces, each on the ground at its middle, and the loose ones, which find the ground when their turn comes: some lie on others. */
    private List<Put> round() {
        List<Put> out = new ArrayList<>();
        for (Wreck.Piece p : wreck.small) {
            int x = middle.getX() + p.x(), z = middle.getZ() + p.z(), y = BuildGround.surface(level, x, z);
            for (Wreck.Cell c : p.cells()) out.add(new Put(new BlockPos(x, y, z).offset(c.at()), c.state(), c.data()));
        }
        for (Wreck.Loose l : wreck.loose) out.add(new Put(new BlockPos(middle.getX() + l.x(), Integer.MIN_VALUE, middle.getZ() + l.z()), l.state(), l.data()));
        return out;
    }

    private void put(Put put) {
        BlockPos at = put.at.getY() == Integer.MIN_VALUE ? new BlockPos(put.at.getX(), BuildGround.surface(level, put.at.getX(), put.at.getZ()), put.at.getZ()) : put.at;
        if (!level.isInWorldBounds(at) || !level.getWorldBorder().isWithinBounds(at) || PlayerBuilt.is(level, at)) return;
        boolean holds = Stores.is(put.state);
        // (Nothing falls over a store, or over what somebody wrote on another piece. Another store lands on top, or all that is in it would be lost.)
        if (keeps(at)) { if (!holds) return; while (keeps(at)) at = at.above(); }
        BlockState was = level.getBlockState(at);
        if (was.getDestroySpeed(level, at) < 0) return;
        if (put.state.isAir()) { if (!was.isAir() && level.setBlock(at, put.state, Block.UPDATE_CLIENTS)) changed++; return; }
        if (!level.setBlock(at, put.state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE)) return;
        changed++;
        if (put.data != null) inside.put(at.immutable(), put.data);
        if (holds) stores.add(at.immutable());
        if (had.add(at.asLong())) set.add(at);
    }

    /** Whether what has already been set down at {@code at} stays, whatever comes down on it. */
    private boolean keeps(BlockPos at) { return stores.contains(at) || phase == Phase.ROUND && had.contains(at.asLong()) && Salvage.written(level.getBlockState(at)); }

    /** (Not as each is set down: Create's vaults join up as they are placed, and one filled after that came apart.) */
    private void contents(BlockPos at) {
        BlockEntity be = level.getBlockEntity(at);
        if (be == null) return;
        try { be.loadWithComponents(inside.get(at), level.registryAccess()); }
        catch (RuntimeException broken) { HeroesEvolved.LOGGER.error("Couldn't put back what was in {} at {}", be.getBlockState(), at, broken); }
        be.setChanged();
        level.sendBlockUpdated(at, be.getBlockState(), be.getBlockState(), 3);
    }

    /** Whatever somebody wrote on that lost its wall is given one. */
    private void prop(BlockPos p) {
        BlockState s = level.getBlockState(p);
        if (!Salvage.written(s) || s.canSurvive(level, p)) return;
        BlockPos prop = p.relative(hung(s));
        if (level.getBlockState(prop).canBeReplaced() && level.setBlock(prop, wreck.filler, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE) && had.add(prop.asLong())) set.add(prop);
    }

    private void join(BlockPos p) {
        BlockState s = level.getBlockState(p);
        // (A plain whole block has nothing to join, and nearly all of a great build is that.)
        if (s.isAir() || s.getProperties().isEmpty() && s.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)) return;
        BlockState joined = Block.updateFromNeighbourShapes(s, level, p);
        if (!joined.isAir() && !joined.canSurvive(level, p)) joined = Blocks.AIR.defaultBlockState();
        // A store stands whatever is round it now, or what is in it would go with it (a freezer that wants nothing on top).
        if (joined.isAir() && stores.contains(p)) return;
        if (joined != s) level.setBlock(p, joined, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    /** Which way the block holding up {@code s} is. */
    private static Direction hung(BlockState s) {
        if (s.is(BlockTags.CEILING_HANGING_SIGNS)) return Direction.UP;
        if (s.is(BlockTags.WALL_HANGING_SIGNS)) return s.getValue(BlockStateProperties.HORIZONTAL_FACING).getClockWise();
        if (s.hasProperty(BlockStateProperties.ATTACH_FACE) && s.getValue(BlockStateProperties.ATTACH_FACE) != AttachFace.WALL) return Direction.DOWN;
        return s.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? s.getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite() : Direction.DOWN;
    }

    /** Whoever lived through the strike isn't walled in by what comes after it: they are thrown out on top. */
    private void free() {
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || !p.isAlive() || p.position().subtract(middle.getCenter()).horizontalDistance() > wreck.reach * 1.5 + 8) continue;
            BlockPos head = BlockPos.containing(p.getEyePosition());
            if (!level.getBlockState(head).isSuffocating(level, head)) continue;
            p.teleportTo(p.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING, head.getX(), head.getZ()), p.getZ());
        }
    }
}
