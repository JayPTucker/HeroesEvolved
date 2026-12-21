package com.jayptucker.heroesevolved.endgame.hole;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The edge of the black hole's eating, walked outward from its heart through every 16-block section of the End it eats
 * ({@link HoleGeometry#eats}), nearest first: each block is met once, in order of its distance from the heart. The server
 * ({@link HoleEater}) removes what it meets; the client (client/hole/HoleEatClient) walks the same edge a few ticks
 * ahead and flies what it meets into the hole, so the two agree block by block. Only loaded chunks are read: a section
 * whose chunk isn't loaded when the edge reaches it is passed by (the server sweeps it up later: {@link #stragglers}).
 */
public final class EatFront {
    /** One block the edge has met, and how far it is from the heart. */
    @FunctionalInterface public interface Meet { void meet(BlockPos.MutableBlockPos pos, double distance); }

    private final Vec3 core;
    /** Tests: nothing outside this box. */
    private final @Nullable BoundingBox only;
    private final int minSection, sections, columns, low;
    /** Every section it eats, packed as (its nearest distance's float bits << 32 | its index), nearest first. */
    private final long[] order;
    private int next;
    private final List<Cursor> active = new ArrayList<>();
    private final it.unimi.dsi.fastutil.ints.IntOpenHashSet working = new it.unimi.dsi.fastutil.ints.IntOpenHashSet();
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

    /** The chunk columns it eats: -SPAN to SPAN - 1 each way round 0, 0. */
    private static final int SPAN = (int) Math.ceil(HoleGeometry.EAT_RADIUS / 16) + 1;

    public EatFront(Vec3 core, int minY, int maxY, @Nullable BoundingBox only) {
        this.core = core;
        this.only = only;
        this.minSection = minY >> 4;
        this.sections = ((maxY - 1) >> 4) - minSection + 1;
        this.columns = SPAN * 2;
        this.low = -SPAN;
        List<Long> all = new ArrayList<>();
        for (int cx = -SPAN; cx < SPAN; cx++) for (int cz = -SPAN; cz < SPAN; cz++) {
            // Only columns of chunks that reach into the eaten circle.
            double nx = Math.clamp(0, cx * 16, cx * 16 + 16), nz = Math.clamp(0, cz * 16, cz * 16 + 16);
            if (nx * nx + nz * nz > HoleGeometry.EAT_RADIUS * HoleGeometry.EAT_RADIUS) continue;
            for (int s = 0; s < sections; s++) {
                int sy = s + minSection;
                if (only != null && !only.intersects(new BoundingBox(cx * 16, sy * 16, cz * 16, cx * 16 + 15, sy * 16 + 15, cz * 16 + 15))) continue;
                int index = index(cx, cz, s);
                all.add(((long) Float.floatToIntBits((float) nearest(cx, s + minSection, cz)) << 32) | index);
            }
        }
        order = new long[all.size()];
        for (int i = 0; i < order.length; i++) order[i] = all.get(i);
        Arrays.sort(order);
    }

    public Vec3 core() { return core; }

    private int index(int cx, int cz, int s) { return ((cx - low) * columns + (cz - low)) * sections + s; }
    private int cx(int index) { return index / sections / columns + low; }
    private int cz(int index) { return index / sections % columns + low; }
    private int sy(int index) { return index % sections + minSection; }
    private static float nearestOf(long packed) { return Float.intBitsToFloat((int) (packed >>> 32)); }

    /** How far the nearest point of a section is from the heart. */
    private double nearest(int cx, int sy, int cz) {
        double x = Math.clamp(core.x, cx * 16, cx * 16 + 16), y = Math.clamp(core.y, sy * 16, sy * 16 + 16), z = Math.clamp(core.z, cz * 16, cz * 16 + 16);
        return core.distanceTo(new Vec3(x, y, z));
    }

    /** How many blocks in a section aren't air. */
    private static int solid(LevelChunkSection section) {
        int[] n = {0};
        section.getStates().count((state, count) -> { if (!state.isAir()) n[0] += count; });
        return n[0];
    }

    /** Whether the block at x, y, z is one it eats. */
    private boolean keeps(int x, int y, int z) {
        return HoleGeometry.eats(x, z) && (only == null || only.isInside(x, y, z));
    }

    private static @Nullable LevelChunkSection section(Level level, int cx, int cz, int sy) {
        LevelChunk chunk = level.getChunkSource().getChunk(cx, cz, false);
        if (chunk == null) return null;
        int i = chunk.getSectionIndexFromSectionY(sy);
        return i < 0 || i >= chunk.getSectionsCount() ? null : chunk.getSection(i);
    }

    /** One section being eaten: its blocks (as they were when the edge reached it), nearest first. */
    private static final class Cursor {
        final int x, y, z, index;
        final long[] blocks;
        int at;
        Cursor(int x, int y, int z, int index, long[] blocks) { this.x = x; this.y = y; this.z = z; this.index = index; this.blocks = blocks; }
    }

    /**
     * Moves the edge out to {@code to} blocks from the heart, meeting every block closer than that, in order, once (the
     * position is reused: copy it to keep it). Air the edge reaches is skipped; anything placed in a section after the
     * edge reached it is not met (see {@link #stragglers}).
     */
    public void advance(Level level, double to, Meet meet) {
        while (next < order.length && nearestOf(order[next]) < to) {
            int index = (int) order[next++];
            Cursor c = open(level, index);
            if (c != null) { active.add(c); working.add(index); }
        }
        for (int i = 0; i < active.size(); i++) {
            Cursor c = active.get(i);
            while (c.at < c.blocks.length) {
                long b = c.blocks[c.at];
                float d = Float.intBitsToFloat((int) (b >>> 32));
                if (d >= to) break;
                int local = (int) b;
                pos.set(c.x + (local & 15), c.y + (local >> 8 & 15), c.z + (local >> 4 & 15));
                c.at++;
                if (level.hasChunkAt(pos)) meet.meet(pos, d);
            }
            if (c.at >= c.blocks.length) { active.remove(i); working.remove(c.index); i--; }
        }
    }

    /** Moves the edge straight to {@code to} without meeting anything (a client that came in after it began). */
    public void skip(double to) {
        while (next < order.length && nearestOf(order[next]) < to) next++;
    }

    private @Nullable Cursor open(Level level, int index) {
        int cx = cx(index), cz = cz(index), sy = sy(index);
        LevelChunkSection section = section(level, cx, cz, sy);
        if (section == null || section.hasOnlyAir()) return null;
        int x0 = cx * 16, y0 = sy * 16, z0 = cz * 16;
        long[] found = new long[solid(section) + 16];
        int n = 0;
        for (int ly = 0; ly < 16; ly++) for (int lz = 0; lz < 16; lz++) for (int lx = 0; lx < 16; lx++) {
            if (!keeps(x0 + lx, y0 + ly, z0 + lz) || section.getBlockState(lx, ly, lz).isAir()) continue;
            double dx = x0 + lx + .5 - core.x, dy = y0 + ly + .5 - core.y, dz = z0 + lz + .5 - core.z;
            float d = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (n == found.length) found = Arrays.copyOf(found, n * 2);
            found[n++] = ((long) Float.floatToIntBits(d) << 32) | (ly << 8 | lz << 4 | lx);
        }
        if (n == 0) return null;
        long[] blocks = Arrays.copyOf(found, n);
        Arrays.sort(blocks);
        return new Cursor(x0, y0, z0, index, blocks);
    }

    /**
     * About how many blocks lie at each whole distance from the heart in the loaded chunks it eats (each section's count
     * spread over the distances it spans), for {@link HoleGeometry#schedule}; {@code farthest} buckets.
     */
    public double[] census(Level level, int farthest) {
        double[] counts = new double[farthest];
        for (long packed : order) {
            int index = (int) packed, cx = cx(index), cz = cz(index), sy = sy(index);
            LevelChunkSection section = section(level, cx, cz, sy);
            if (section == null || section.hasOnlyAir()) continue;
            int lo = (int) Math.floor(nearestOf(packed)), hi = (int) Math.ceil(farthestOf(cx, sy, cz));
            lo = Math.clamp(lo, 0, farthest - 1);
            hi = Math.clamp(hi, lo + 1, farthest);
            double each = solid(section) / (double) (hi - lo);
            for (int i = lo; i < hi; i++) counts[i] += each;
        }
        return counts;
    }

    private double farthestOf(int cx, int sy, int cz) {
        double x = Math.max(Math.abs(cx * 16 - core.x), Math.abs(cx * 16 + 16 - core.x));
        double y = Math.max(Math.abs(sy * 16 - core.y), Math.abs(sy * 16 + 16 - core.y));
        double z = Math.max(Math.abs(cz * 16 - core.z), Math.abs(cz * 16 + 16 - core.z));
        return Math.sqrt(x * x + y * y + z * z);
    }

    /**
     * Anything left behind the edge (closer than {@code to}) in loaded chunks: a section whose chunk wasn't loaded as the
     * edge passed, or blocks placed since (a traveller's arrival platform). At most {@code most} are met.
     */
    public int stragglers(Level level, double to, int most, Meet meet) {
        int met = 0;
        for (int i = 0; i < next && met < most; i++) {
            int index = (int) order[i];
            if (nearestOf(order[i]) >= to) break;
            int cx = cx(index), cz = cz(index), sy = sy(index);
            LevelChunkSection section = section(level, cx, cz, sy);
            if (section == null || section.hasOnlyAir() || working.contains(index)) continue;
            int x0 = cx * 16, y0 = sy * 16, z0 = cz * 16;
            for (int ly = 0; ly < 16 && met < most; ly++) for (int lz = 0; lz < 16 && met < most; lz++) for (int lx = 0; lx < 16 && met < most; lx++) {
                if (!keeps(x0 + lx, y0 + ly, z0 + lz) || section.getBlockState(lx, ly, lz).isAir()) continue;
                double dx = x0 + lx + .5 - core.x, dy = y0 + ly + .5 - core.y, dz = z0 + lz + .5 - core.z;
                double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (d >= to) continue;
                pos.set(x0 + lx, y0 + ly, z0 + lz);
                meet.meet(pos, d);
                met++;
            }
        }
        return met;
    }

    /** Whether the edge has passed every section (everything left is a straggler). */
    public boolean passedAll() { return next >= order.length && active.isEmpty(); }
}
