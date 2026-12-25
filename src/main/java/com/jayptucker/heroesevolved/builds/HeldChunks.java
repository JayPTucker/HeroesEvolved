package com.jayptucker.heroesevolved.builds;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.stream.LongStream;

/**
 * The chunks of a box, taken one after another from its middle outwards, each loaded (never ticking) from a little before
 * its turn until it is {@link #let} go. Only a few are asked for at a time, so a build as wide as a city never has the
 * server load or make hundreds of chunks at once ({@code village/VillageTickets} loads all of a small place, ticking).
 */
final class HeldChunks {
    private record Key(int holder, long chunk) {}
    private static final TicketType<Key> BUILD = TicketType.create(HeroesEvolved.MOD_ID + ":build", Comparator.comparingInt(Key::holder).thenComparingLong(Key::chunk));
    /** How many may be on their way at once. Enough to keep every thread that makes land busy, and few, for whoever else needs a chunk waits behind them. */
    private static final int AHEAD = 16;
    private static int holders;

    final ServerLevel level;
    private final int id = ++holders;
    private final long[] all;
    private final boolean[] held;
    private int asked, next;
    private long waiting;

    HeldChunks(ServerLevel level, BlockPos min, BlockPos max) {
        this.level = level;
        all = around(min, max);
        held = new boolean[all.length];
    }

    /** Every chunk from {@code min} to {@code max}, the middle one first. */
    static long[] around(BlockPos min, BlockPos max) {
        ChunkPos a = new ChunkPos(min), b = new ChunkPos(max);
        double mx = (a.x + b.x) / 2.0, mz = (a.z + b.z) / 2.0;
        return LongStream.rangeClosed(a.x, b.x).flatMap(x -> LongStream.rangeClosed(a.z, b.z).map(z -> ChunkPos.asLong((int) x, (int) z))).boxed()
                .sorted(Comparator.comparingDouble(c -> { double dx = ChunkPos.getX(c) - mx, dz = ChunkPos.getZ(c) - mz; return dx * dx + dz * dz; })).mapToLong(Long::longValue).toArray();
    }

    int size() { return all.length; }
    LongStream all() { return LongStream.of(all); }
    boolean has(ChunkPos chunk) { long c = chunk.toLong(); return all().anyMatch(a -> a == c); }
    int had() { return next; }
    boolean over() { return next == all.length; }
    /** For how many milliseconds {@link #next} has had to say not yet. */
    long waited() { return waiting == 0 ? 0 : Util.getMillis() - waiting; }

    /** The next of them if it is loaded; null if it isn't yet, or there are no more. */
    @Nullable LevelChunk next() {
        for (; asked < Math.min(all.length, next + AHEAD); asked++) {
            level.getChunkSource().addRegionTicket(BUILD, new ChunkPos(all[asked]), 0, new Key(id, all[asked]));
            held[asked] = true;
        }
        if (over()) return null;
        LevelChunk chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(all[next]), ChunkPos.getZ(all[next]));
        if (chunk == null) { if (waiting == 0) waiting = Util.getMillis(); return null; }
        waiting = 0;
        next++;
        return chunk;
    }

    /** Lets the last one {@link #next} gave go. */
    void let() { drop(next - 1); }

    void letAll() { for (int i = 0; i < asked; i++) drop(i); asked = next = all.length; }

    private void drop(int i) {
        if (i < 0 || !held[i]) return;
        held[i] = false;
        level.getChunkSource().removeRegionTicket(BUILD, new ChunkPos(all[i]), 0, new Key(id, all[i]));
    }
}
