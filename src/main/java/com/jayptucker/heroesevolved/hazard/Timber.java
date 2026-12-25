package com.jayptucker.heroesevolved.hazard;

import com.jayptucker.heroesevolved.village.PlayerBuilt;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Wild trees, one whole tree at a time, for whatever comes down through a wood: a meteor's ring ({@code meteor/Impact}) and the
 * light of Chapter Two ({@code reborn/CrashSite}). It finds a tree by the column its trunk stands in, its wood and the leaves that
 * grew round it, and never counts a log or a leaf that a player put down.
 */
public final class Timber {
    /** The most of one tree taken: its wood, and its leaves. */
    public static final int MOST_WOOD = 400, MOST_LEAVES = 900;
    /** How far past a fallen tree's own wood and leaves its loose leaves are looked for. */
    public static final int LOOSE = 4;

    /** A tree: the log it stands on, that log and a leaf of it (null if it has none left), how tall its trunk is, and all of its wood and leaves, the topmost first. */
    public record Tree(BlockPos foot, BlockState log, @Nullable BlockState leaf, int height, List<BlockPos> wood, List<BlockPos> crown) {
        public List<BlockPos> all() { List<BlockPos> all = new ArrayList<>(wood); all.addAll(crown); return all; }
    }

    private Timber() {}

    /**
     * The first log that stands on soil in the column at {@code x}, {@code z}, looking down from its top, or from {@code highest} if
     * that is lower: a branch above the trunk, or anything over it (a roof, an overhang), is looked past. Null if there is none, or a player put it there.
     */
    public static @Nullable BlockPos foot(ServerLevel level, int x, int z, int highest) {
        int top = Math.min(level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1, highest);
        int bottom = Math.max(level.getMinBuildHeight(), top - 48);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, top, z);
        while (p.getY() > bottom) {
            if (!level.getBlockState(p).is(BlockTags.LOGS)) { p.move(Direction.DOWN); continue; }
            while (p.getY() > bottom && level.getBlockState(p.below()).is(BlockTags.LOGS)) p.move(Direction.DOWN);
            if (level.getBlockState(p.below()).is(BlockTags.DIRT)) { BlockPos foot = p.immutable(); return PlayerBuilt.is(level, foot) ? null : foot; }
            p.move(Direction.DOWN);
        }
        return null;
    }
    /** How many logs stand on one another from {@code foot} up. */
    public static int height(ServerLevel level, BlockPos foot) {
        int height = 1;
        while (height < 48 && level.getBlockState(foot.above(height)).is(BlockTags.LOGS)) height++;
        return height;
    }

    /** The whole of the tree that stands on {@code foot}. */
    public static Tree tree(ServerLevel level, BlockPos foot) {
        BlockState log = level.getBlockState(foot);
        int height = height(level, foot);
        // Its wood: the logs joined to its trunk (and what grows on them), never a block a player put down.
        List<BlockPos> wood = new ArrayList<>(), crown = new ArrayList<>();
        LongOpenHashSet seen = new LongOpenHashSet();
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        seen.add(foot.asLong());
        queue.enqueue(foot.asLong());
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        while (!queue.isEmpty() && wood.size() < MOST_WOOD) {
            BlockPos here = BlockPos.of(queue.dequeueLong());
            wood.add(here);
            for (int dx = -1; dx <= 1; dx++)
                for (int dy = -1; dy <= 1; dy++)
                    for (int dz = -1; dz <= 1; dz++) {
                        q.setWithOffset(here, dx, dy, dz);
                        if (Math.abs(q.getX() - foot.getX()) > 8 || Math.abs(q.getZ() - foot.getZ()) > 8 || q.getY() < foot.getY()
                                || q.getY() > foot.getY() + height + 12 || !seen.add(q.asLong())) continue;
                        BlockState s = level.getBlockState(q);
                        boolean grows = s.is(Blocks.VINE) || s.is(Blocks.COCOA) || s.is(Blocks.BEE_NEST);
                        if ((s.is(BlockTags.LOGS) || grows) && !PlayerBuilt.is(level, q)) {
                            if (grows) wood.add(q.immutable());
                            else queue.enqueue(q.asLong());
                        }
                    }
        }
        // Its leaves: those that grew round its wood, up to five steps out (and the snow on them).
        LongOpenHashSet near = new LongOpenHashSet();
        LongArrayList frontier = new LongArrayList();
        for (BlockPos w : wood) for (Direction d : Direction.values()) {
            long n = w.relative(d).asLong();
            if (near.add(n)) frontier.add(n);
        }
        BlockState leaf = null;
        for (int step = 0; step < 5 && !frontier.isEmpty() && crown.size() < MOST_LEAVES; step++) {
            LongArrayList further = new LongArrayList();
            for (int i = 0; i < frontier.size() && crown.size() < MOST_LEAVES; i++) {
                BlockPos here = BlockPos.of(frontier.getLong(i));
                BlockState s = level.getBlockState(here);
                if (s.is(Blocks.SNOW)) { if (!crown.isEmpty()) crown.add(here); continue; }
                if (!grown(s)) continue;
                if (leaf == null) leaf = s;
                crown.add(here);
                for (Direction d : Direction.values()) {
                    long n = here.relative(d).asLong();
                    if (near.add(n)) further.add(n);
                }
            }
            frontier = further;
        }
        // To be taken from the top down, its crown first.
        Comparator<BlockPos> down = Comparator.comparingInt((BlockPos b) -> b.getY()).reversed();
        crown.sort(down);
        wood.sort(down);
        return new Tree(foot, log, leaf, height, wood, crown);
    }

    /** Leaves that grew on a tree (never ones a player put down, which are persistent). */
    public static boolean grown(BlockState s) {
        return s.getBlock() instanceof LeavesBlock && s.hasProperty(LeavesBlock.PERSISTENT) && !s.getValue(LeavesBlock.PERSISTENT);
    }

    /**
     * Grown leaves next to what a fallen tree lost that now touch no log, inside {@code reach}: taken too, from the top
     * down, so nothing is left hanging in the air. A neighbour's fall can cut the way through the leaves from a crown to
     * its trunk, and a crown can reach further than the five steps its tree's own search takes. A group that touches a
     * log, or runs out of {@code reach}, or is bigger than a crown, belongs to something still standing and stays.
     * Returns how many were taken.
     */
    public static int loose(ServerLevel level, List<BlockPos> taken, BoundingBox reach) {
        LongOpenHashSet looked = new LongOpenHashSet(), kept = new LongOpenHashSet();
        List<BlockPos> loose = new ArrayList<>();
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        for (BlockPos t : taken)
            for (Direction d : Direction.values()) {
                BlockPos start = t.relative(d);
                if (!reach.isInside(start) || !grown(level.getBlockState(start)) || !looked.add(start.asLong())) continue;
                List<BlockPos> group = new ArrayList<>();
                LongArrayList mine = new LongArrayList();
                mine.add(start.asLong());
                queue.clear();
                queue.enqueue(start.asLong());
                boolean held = false;
                while (!queue.isEmpty() && !held) {
                    BlockPos here = BlockPos.of(queue.dequeueLong());
                    group.add(here);
                    if (group.size() > MOST_LEAVES) { held = true; break; }
                    for (Direction e : Direction.values()) {
                        BlockPos n = here.relative(e);
                        BlockState s = level.getBlockState(n);
                        if (s.is(BlockTags.LOGS)) { held = true; break; }
                        if (!grown(s)) continue;
                        long key = n.asLong();
                        if (kept.contains(key) || !reach.isInside(n)) { held = true; break; }
                        if (looked.add(key)) { queue.enqueue(key); mine.add(key); }
                    }
                }
                if (held) kept.addAll(mine);
                else loose.addAll(group);
            }
        loose.sort(Comparator.comparingInt((BlockPos b) -> b.getY()).reversed());
        for (BlockPos l : loose) level.setBlock(l, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        return loose.size();
    }
}
