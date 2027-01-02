package com.jayptucker.heroesevolved.builds;

import com.jayptucker.heroesevolved.village.PlayerHomes;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Finds people's homes in an old world that nobody marked ({@link OldWorld}): from the bed somebody wakes in, through everything built that
 * stands within {@link #STEP} blocks of something already found, so across a gap of two, for up to {@link #REACH} blocks each way. Built is
 * what a player is known to have put down ({@code village/PlayerBuilt}) and anything that isn't land, a plant or a tree, for a house may be
 * older than that record. Two beds in one house make one home, both people's.
 */
final class OldHomes {
    /** The furthest a home is followed from its bed, each way and up and down; and across how wide a gap. */
    static final int REACH = 64, STEP = 3;
    /** How much of the ground under it is taken along. */
    private static final int UNDER = 3;

    record Home(ResourceKey<Level> dimension, BlockPos min, BlockPos max, Set<UUID> owners, int blocks) {
        BoundingBox box() { return BoundingBox.fromCorners(min, max); }
    }

    private OldHomes() {}

    /** Every home in {@code world}, but for those in a build that was marked there already. */
    static List<Home> find(OldWorld world) {
        List<Home> out = new ArrayList<>();
        var marked = world.marked();
        for (OldWorld.Bed bed : world.beds()) {
            if (marked.stream().anyMatch(b -> b.dimension.equals(bed.dimension()) && BoundingBox.fromCorners(b.min, b.max).isInside(bed.at()))) continue;
            Home in = out.stream().filter(h -> h.dimension.equals(bed.dimension()) && h.box().isInside(bed.at())).findFirst().orElse(null);
            if (in != null) { in.owners.add(bed.player()); continue; }
            Home home = round(world, bed);
            if (home != null) out.add(home);
        }
        return out;
    }

    /** What stands round {@code bed}, or null if it is gone, or nothing much does. */
    static @Nullable Home round(OldWorld world, OldWorld.Bed bed) {
        Land land = new Land(world, bed.dimension());
        var block = land.state(bed.at().getX(), bed.at().getY(), bed.at().getZ()).getBlock();
        if (!(block instanceof BedBlock || block instanceof RespawnAnchorBlock)) return null;
        LongOpenHashSet seen = new LongOpenHashSet();
        LongArrayFIFOQueue next = new LongArrayFIFOQueue();
        seen.add(bed.at().asLong());
        next.enqueue(bed.at().asLong());
        int x0 = bed.at().getX(), y0 = bed.at().getY(), z0 = bed.at().getZ(), x1 = x0, y1 = y0, z1 = z0, n = 0;
        while (!next.isEmpty()) {
            long at = next.dequeueLong();
            int x = BlockPos.getX(at), y = BlockPos.getY(at), z = BlockPos.getZ(at);
            n++;
            x0 = Math.min(x0, x); y0 = Math.min(y0, y); z0 = Math.min(z0, z); x1 = Math.max(x1, x); y1 = Math.max(y1, y); z1 = Math.max(z1, z);
            for (int dx = -STEP; dx <= STEP; dx++) for (int dz = -STEP; dz <= STEP; dz++) for (int dy = -STEP; dy <= STEP; dy++) {
                int ax = x + dx, ay = y + dy, az = z + dz;
                if (Math.abs(ax - bed.at().getX()) > REACH || Math.abs(ay - bed.at().getY()) > REACH || Math.abs(az - bed.at().getZ()) > REACH) continue;
                long to = BlockPos.asLong(ax, ay, az);
                if (!seen.contains(to) && land.built(ax, ay, az)) { seen.add(to); next.enqueue(to); }
            }
        }
        if (n < PlayerHomes.LIVED_IN) return null;
        return new Home(bed.dimension(), new BlockPos(x0 - 1, y0 - UNDER, z0 - 1), new BlockPos(x1 + 1, y1 + 1, z1 + 1), new LinkedHashSet<>(Set.of(bed.player())), n);
    }

    /** Land, or what grows on it or lies on it by itself. A tree's trunk is one too: a house of logs has more than logs to it. */
    private static boolean grown(BlockState s) {
        var b = s.getBlock();
        return BuildCopy.isLand(s) || b instanceof LiquidBlock || b instanceof BaseFireBlock || b instanceof BushBlock || b instanceof VineBlock || b instanceof SnowLayerBlock || s.canBeReplaced()
                || s.is(BlockTags.LEAVES) || s.is(BlockTags.OVERWORLD_NATURAL_LOGS) || s.is(BlockTags.ICE) || s.is(BlockTags.CORAL_BLOCKS);
    }

    /** The chunks it has looked at so far. */
    private static final class Land {
        private final OldWorld world;
        private final ResourceKey<Level> dimension;
        private final Long2ObjectOpenHashMap<OldWorld.Chunk> chunks = new Long2ObjectOpenHashMap<>();
        private final LongOpenHashSet placed = new LongOpenHashSet();
        Land(OldWorld world, ResourceKey<Level> dimension) { this.world = world; this.dimension = dimension; }

        private @Nullable OldWorld.Chunk chunk(int x, int z) {
            long key = ChunkPos.asLong(x >> 4, z >> 4);
            if (chunks.containsKey(key)) return chunks.get(key);
            OldWorld.Chunk chunk = world.chunk(dimension, new ChunkPos(key));
            if (chunk != null) chunk.placed(placed::add);
            chunks.put(key, chunk);
            return chunk;
        }
        BlockState state(int x, int y, int z) {
            OldWorld.Chunk chunk = chunk(x, z);
            return chunk == null ? net.minecraft.world.level.block.Blocks.AIR.defaultBlockState() : chunk.state(x, y, z);
        }
        boolean built(int x, int y, int z) {
            BlockState s = state(x, y, z);
            return !s.isAir() && (!grown(s) || placed.contains(BlockPos.asLong(x, y, z)));
        }
    }
}
