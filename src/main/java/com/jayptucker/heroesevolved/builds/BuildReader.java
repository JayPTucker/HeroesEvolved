package com.jayptucker.heroesevolved.builds;

import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import com.jayptucker.heroesevolved.village.PlayerBuilt;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads a box of a world into a {@link BuildCopy}, a chunk at a time: over as many ticks as it takes ({@link #step}, with
 * its ground loaded a little ahead), or all at once for a small one ({@link #now}). What is left to work out afterwards
 * ({@link #finish}: which of it is only ground) asks nothing of the world, so any thread may do it.
 */
final class BuildReader {
    private final BlockPos min, max;
    private final HeldChunks chunks;
    private final Cells cells;
    private final List<BlockState> palette = new ArrayList<>(List.of(Blocks.AIR.defaultBlockState()));
    private final Object2IntOpenHashMap<BlockState> ids = new Object2IntOpenHashMap<>();
    private final Map<Integer, CompoundTag> data = new HashMap<>();
    /** What a player is known to have put down. */
    private final BitSet placed = new BitSet();
    private final @org.jetbrains.annotations.Nullable ResourceLocation biome;

    BuildReader(ServerLevel level, BlockPos min, BlockPos max) {
        this.min = min; this.max = max;
        chunks = new HeldChunks(level, min, max);
        cells = new Cells(max.getX() - min.getX() + 1, max.getY() - min.getY() + 1, max.getZ() - min.getZ() + 1);
        // (Asked of the generator where it isn't loaded: no chunk is waited for.)
        biome = level.getBiome(new BlockPos((min.getX() + max.getX()) / 2, Math.min(max.getY(), level.getMaxBuildHeight() - 1), (min.getZ() + max.getZ()) / 2)).unwrapKey().map(k -> k.location()).orElse(null);
    }

    /** Reads on for up to {@code nanos}, a chunk at least if one is loaded. True once all of it is read. */
    boolean step(long nanos) {
        for (long from = System.nanoTime(); !chunks.over(); ) {
            LevelChunk chunk = chunks.next();
            if (chunk == null) return false;
            read(chunk);
            chunks.let();
            if (System.nanoTime() - from > nanos) break;
        }
        return chunks.over();
    }

    /** All of it now, loading what isn't. */
    BuildReader now() {
        for (long at : HeldChunks.around(min, max)) read(chunks.level.getChunk(net.minecraft.world.level.ChunkPos.getX(at), net.minecraft.world.level.ChunkPos.getZ(at)));
        return this;
    }

    /** For how many milliseconds it has waited for the ground it needs next. */
    long waited() { return chunks.waited(); }
    int percent() { return chunks.had() * 100 / chunks.size(); }
    void close() { chunks.letAll(); }

    private void read(LevelChunk chunk) {
        ServerLevel level = chunks.level;
        int bx = chunk.getPos().getMinBlockX(), bz = chunk.getPos().getMinBlockZ();
        int x0 = Math.max(bx, min.getX()), x1 = Math.min(bx + 15, max.getX()), z0 = Math.max(bz, min.getZ()), z1 = Math.min(bz + 15, max.getZ());
        int low = Math.max(min.getY(), level.getMinBuildHeight()), high = Math.min(max.getY(), level.getMaxBuildHeight() - 1);
        for (int part = low >> 4; part <= high >> 4; part++) {
            LevelChunkSection section = chunk.getSection(part - level.getMinSection());
            if (section.hasOnlyAir()) continue;
            int by = part << 4, y0 = Math.max(by, low), y1 = Math.min(by + 15, high);
            BlockState last = null;
            int lastId = 0;
            for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) for (int y = y0; y <= y1; y++) {
                BlockState s = section.getBlockState(x & 15, y & 15, z & 15);
                if (s != last) { last = s; lastId = id(s); }
                if (lastId != 0) cells.set(x - min.getX(), y - min.getY(), z - min.getZ(), lastId);
            }
        }
        for (BlockPos p : List.copyOf(chunk.getBlockEntitiesPos())) {
            if (p.getX() < x0 || p.getX() > x1 || p.getZ() < z0 || p.getZ() > z1 || p.getY() < low || p.getY() > high) continue;
            BlockState s = chunk.getBlockState(p);
            if ((Salvage.written(s) || Stores.is(s)) && chunk.getBlockEntity(p) instanceof BlockEntity be && Stores.read(be, level.registryAccess()) instanceof CompoundTag kept)
                data.put(cells.index(p.getX() - min.getX(), p.getY() - min.getY(), p.getZ() - min.getZ()), kept);
        }
        PlayerBuilt.each(chunk, at -> {
            int x = BlockPos.getX(at), y = BlockPos.getY(at), z = BlockPos.getZ(at);
            if (x >= x0 && x <= x1 && z >= z0 && z <= z1 && y >= low && y <= high) placed.set(cells.index(x - min.getX(), y - min.getY(), z - min.getZ()));
        });
    }

    private int id(BlockState s) {
        if (s.isAir()) return 0;
        int id = ids.getOrDefault(s, 0);
        // (Ids are kept in 16 bits. No build has had a tenth as many kinds of block.)
        if (id == 0 && palette.size() < 0xFFFF) { id = palette.size(); palette.add(s); ids.put(s, id); }
        return id;
    }

    /** The copy, once it is all read. */
    BuildCopy finish() { return BuildCopy.of(cells.pack(), palette, data, biome, placed); }
}
