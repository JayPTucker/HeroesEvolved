package com.jayptucker.heroesevolved.builds;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.village.PlayerBuilt;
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
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.LongSupplier;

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
    /** Which of it are loose ones, that lie on whatever was there. */
    private final Set<BlockPos> loose = new HashSet<>();
    /** What is written on them or kept in them, put there once they all stand. */
    private final Map<BlockPos, CompoundTag> inside = new HashMap<>();
    private final @Nullable Sorted sorted;
    private final BlockPos foot;
    private Phase phase = Phase.GROUND;
    private List<Put> puts = new ArrayList<>();
    private List<BlockPos> holders = List.of();
    /** How far through what it is at: {@code puts}, {@code set} or {@code holders}; and which chunk of a great one, and column in it. */
    private int next, chunk = -1, column = 256;
    /** How many columns of a small one's bed, and how many small pieces, are laid. */
    private int bed, piece;
    /** How many of {@code set} stand, as they are gone through at the end. */
    private int stand;
    /** Blocks changed, and the longest any one step took, in nanoseconds (tests). */
    int changed;
    long slowest;
    /** What {@link #slowest} is measured by (a test asks for the thread's own time: a busy machine's pauses are not its work). */
    static LongSupplier clock = System::nanoTime;

    /** One that isn't great: its crater is dug, and its foot is in it. */
    SetDown(ServerLevel level, Wreck wreck, BlockPos at, List<BlockPos> set, Set<BlockPos> stores) {
        this.level = level; this.wreck = wreck; this.middle = at; this.set = set; this.stores = stores; this.sorted = null;
        foot = at.below(2);
        for (BlockPos room : wreck.rooms) puts.add(new Put(foot.offset(room), Blocks.AIR.defaultBlockState(), null));
        for (Wreck.Cell c : wreck.big) puts.add(new Put(foot.offset(c.at()), c.state(), c.data()));
    }

    /** A great one. */
    SetDown(ServerLevel level, Sorted sorted, BlockPos at, List<BlockPos> set, Set<BlockPos> stores) {
        this.level = level; this.wreck = sorted.wreck; this.middle = at; this.set = set; this.stores = stores; this.sorted = sorted;
        foot = sorted.foot;
    }

    /** Goes on for up to {@code nanos}; true once all of it stands. */
    boolean step(long nanos) {
        long from = System.nanoTime(), began = clock.getAsLong();
        while (phase != Phase.DONE) {
            // (The clock is looked at now and then: asking it costs as much as a block does. A column dug out of a hill is many.)
            for (int i = 0, most = changed + 100; i < 48 && changed < most && phase != Phase.DONE; i++) one();
            if (System.nanoTime() - from > nanos) break;
        }
        slowest = Math.max(slowest, clock.getAsLong() - began);
        free();
        return phase == Phase.DONE;
    }

    /** Whether it has put anything down at {@code at}. */
    boolean has(long at) { return had.contains(at); }

    /** The next bit of it. */
    private void one() {
        switch (phase) {
            case GROUND, ROUND -> {
                // (What a small one rests on comes before it does.)
                if (sorted == null && wreck.bed != null && bed < wreck.bed.free().length) {
                    Wreck.Land land = wreck.bed;
                    changed += BuildGround.hold(level, land, foot, foot.getX() + land.x0() + bed / land.deep(), foot.getZ() + land.z0() + bed % land.deep(), level.random);
                    bed++;
                    return;
                }
                if (next < puts.size()) { put(puts.get(next++)); return; }
                if (phase == Phase.GROUND && sorted != null) {
                    if (column < 256) {
                        long c = sorted.chunks[chunk];
                        changed += BuildGround.shape(level, wreck.land, foot, ChunkPos.getX(c) * 16 + (column & 15), ChunkPos.getZ(c) * 16 + (column >> 4), level.random);
                        if (++column == 256) take(sorted.puts.remove(c));
                        return;
                    }
                    if (++chunk < sorted.chunks.length) { column = 0; return; }
                    // (Whatever lies past the ground it was given: nothing should.)
                    if (!sorted.puts.isEmpty()) { take(sorted.puts.remove(sorted.puts.keySet().iterator().nextLong())); return; }
                }
                phase = Phase.ROUND;
                if (piece < wreck.small.size()) { take(lay(wreck.small.get(piece++))); return; }
                if (piece++ == wreck.small.size()) { take(strewn()); return; }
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
                if (loose.contains(p)) p = rest(p);
                PlayerBuilt.mark(level, p);
                set.set(stand++, p);
            }
            case DONE -> { }
        }
    }

    private void go(Phase to) { phase = to; next = 0; }
    private void take(@Nullable List<Put> more) { puts = more == null ? List.of() : more; next = 0; }

    /**
     * A small piece where it comes to rest: where it was thrown, or if that is the edge of a drop or the side of a hill, on the most
     * level ground a few steps off; and whatever of it has nothing under it there is given some.
     */
    private List<Put> lay(Wreck.Piece piece) {
        List<BlockPos> foot = new ArrayList<>();
        LongOpenHashSet columns = new LongOpenHashSet();
        // (From the bottom up, as they are sorted: the lowest of each column first.)
        // (What sticks out of it higher up is over the ground it lies on, not over a drop.)
        for (Wreck.Cell c : piece.cells()) if (columns.add(BlockPos.asLong(c.at().getX(), 0, c.at().getZ()))) foot.add(c.at().getY() < 2 ? c.at() : c.at().atY(0));
        // (No further out than anything was thrown: the ground there was never looked over.)
        int most = Math.max(Math.abs(piece.x()), Math.abs(piece.z())), rough = Integer.MAX_VALUE, x = 0, y = 0, z = 0;
        double thrown = Math.hypot(piece.x(), piece.z());
        for (int k = 0; k < 40 && rough > 1; k++) {
            double ox = Math.clamp(piece.x() + Math.cos(k * 2.4) * k * .4, -most, most), oz = Math.clamp(piece.z() + Math.sin(k * 2.4) * k * .4, -most, most);
            // (Nor out towards a corner, which is further off than either side.)
            double in = Math.min(1, thrown / Math.max(1, Math.hypot(ox, oz)));
            int px = middle.getX() + (int) Math.round(ox * in), pz = middle.getZ() + (int) Math.round(oz * in);
            int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE, on = 0;
            for (BlockPos c : foot) {
                int h = top(px + c.getX(), pz + c.getZ());
                if (had.contains(BlockPos.asLong(px + c.getX(), h - 1, pz + c.getZ()))) on = 4;
                low = Math.min(low, h);
                high = Math.max(high, h);
            }
            if (high - low + on >= rough) continue;
            rough = high - low + on;
            x = px; z = pz; y = low + Math.min(high - low + 1 >> 1, 3);
        }
        List<Put> out = new ArrayList<>();
        for (BlockPos c : foot) for (int at = top(x + c.getX(), z + c.getZ()); at < y + c.getY(); at++) out.add(new Put(new BlockPos(x + c.getX(), at, z + c.getZ()), Blocks.COARSE_DIRT.defaultBlockState(), null));
        for (Wreck.Cell c : piece.cells()) out.add(new Put(new BlockPos(x, y, z).offset(c.at()), c.state(), c.data()));
        return out;
    }

    /** The first free block over the ground at a column, or over what has been set down there. */
    private int top(int x, int z) { return BuildGround.surface(level, x, z, had::contains); }

    /** The loose ones, which find the ground when their turn comes: some lie on others. */
    private List<Put> strewn() {
        List<Put> out = new ArrayList<>();
        for (Wreck.Loose l : wreck.loose) out.add(new Put(new BlockPos(middle.getX() + l.x(), Integer.MIN_VALUE, middle.getZ() + l.z()), l.state(), l.data()));
        return out;
    }

    private void put(Put put) {
        BlockPos at = put.at.getY() == Integer.MIN_VALUE ? new BlockPos(put.at.getX(), top(put.at.getX(), put.at.getZ()), put.at.getZ()) : put.at;
        if (!level.isInWorldBounds(at) || !level.getWorldBorder().isWithinBounds(at) || PlayerBuilt.is(level, at)) return;
        boolean holds = Stores.is(put.state);
        // (Nothing falls over a store, or over what somebody wrote on another piece. Another store lands on top, or all that is in it would be lost.)
        if (keeps(at)) { if (!holds) return; while (keeps(at)) at = at.above(); }
        BlockState was = level.getBlockState(at);
        if (was.getDestroySpeed(level, at) < 0) return;
        if (put.state.isAir()) {
            if (!was.isAir() && level.setBlock(at, put.state, Block.UPDATE_CLIENTS)) changed++;
            // (Sand or gravel over a room would come down into it as soon as anything stirred, from under whatever lies there.)
            BlockState over = level.getBlockState(at.above());
            if (over.getBlock() instanceof FallingBlock && !had.contains(at.above().asLong()) && level.setBlock(at.above(), firm(over), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE)) changed++;
            return;
        }
        if (!level.setBlock(at, put.state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE)) return;
        changed++;
        if (put.data != null) inside.put(at.immutable(), put.data);
        if (holds) stores.add(at.immutable());
        if (had.add(at.asLong())) set.add(at);
        if (put.at.getY() == Integer.MIN_VALUE) loose.add(at);
    }

    /** What stays where it is of what looks the same as {@code falls}. */
    private static BlockState firm(BlockState falls) {
        return (falls.is(Blocks.RED_SAND) ? Blocks.RED_SANDSTONE : falls.is(BlockTags.SAND) ? Blocks.SANDSTONE : falls.is(Blocks.GRAVEL) ? Blocks.ANDESITE : Blocks.STONE).defaultBlockState();
    }

    /** What a loose one lay on may have gone since (it fell, or burnt, or somebody dug): it is given something to lie on, or lies where it would have fallen to. Where it is then. */
    private BlockPos rest(BlockPos at) {
        BlockState lies = level.getBlockState(at);
        // (A sign on a wall was given its wall.)
        if (Salvage.written(lies) && hung(lies) != Direction.DOWN) return at;
        BlockPos on = at.below();
        while (at.getY() - on.getY() < 40 && level.isInWorldBounds(on) && FallingBlock.isFree(level.getBlockState(on))) on = on.below();
        int gap = at.getY() - on.getY() - 1;
        if (gap == 0) return at;
        if (gap > 3 && !stores.contains(at)) {
            level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(on.above(), lies, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            return on.above();
        }
        for (BlockPos p = at.below(); p.getY() > on.getY(); p = p.below()) if (level.setBlock(p, wreck.filler, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE)) PlayerBuilt.mark(level, p);
        return at;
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
