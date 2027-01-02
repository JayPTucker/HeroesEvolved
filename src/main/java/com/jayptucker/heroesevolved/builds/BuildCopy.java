package com.jayptucker.heroesevolved.builds;

import com.jayptucker.heroesevolved.newworld.NewWorldGen;
import com.jayptucker.heroesevolved.village.PlayerBuilt;
import it.unimi.dsi.fastutil.ints.IntArrayFIFOQueue;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A copy of a build in the old world (docs/falling-builds.md), of any size: every block in its box, which of them are only
 * the ground it stands on, what is written on its signs, banners and heads, and what is in its chests ({@link Stores}: whole
 * here, mostly ash once it has fallen). Taken by a {@link BuildReader}; saved in the world's folder; blocks of a mod that has
 * since been taken out load as air. None of its blocks change once it is made, so any thread may read it.
 */
public final class BuildCopy {
    /** Past this many blocks along any side a build is a great one: read and set down over many ticks, and landed as {@link BuildFalls} and {@link Wreck} say. */
    public static final int GREAT = 64;
    private static final int ROCK = 1, SOIL = 2, TURF = 3, WATER = 4;

    public final int sx, sy, sz;
    final List<BlockState> palette;
    /** An index into the palette for each cell (0 is air). */
    final Cells cells;
    /** The land under and round it: seen under it in the sky, never part of the wreck. */
    final BitSet ground;
    /** What is written on it and kept in it, by cell: signs, banners, heads, books on lecterns, chests. Never changed: the wreck has copies. */
    final Map<Integer, CompoundTag> data;
    final @Nullable ResourceLocation biome;
    private final Shape shape;
    /** What would come of it ({@link Salvage#count}), once somebody has asked. */
    volatile @Nullable Counted counted;
    record Counted(NewWorldGen.Rules rules, Salvage.Count count) {}

    /**
     * What somebody built, without the land and the empty air round it: from {@code (x0, y0, z0)} to {@code (x1, y1, z1)}, how many
     * blocks, and {@code land}, the height of the first block over the land in its box (the middle one of its heights; -1 if there is none).
     */
    public record Shape(int x0, int y0, int z0, int x1, int y1, int z1, int blocks, int land, boolean stands) {
        /** The height that lies on the new world's ground: that of its own land if it stood on it (or over it), and its lowest block if there was none, or if nearly all of it was dug into it. */
        public int floor() { return stands ? land : y0; }
        public int wide() { return Math.max(x1 - x0, z1 - z0) + 1; }
        public int tall() { return y1 - y0 + 1; }
        /** Whether it is more than a box could hold when a box had a limit. */
        public boolean great() { return Math.max(wide(), tall()) > GREAT; }
    }

    private BuildCopy(List<BlockState> palette, Cells cells, BitSet ground, Map<Integer, CompoundTag> data, @Nullable ResourceLocation biome) {
        this.sx = cells.sx; this.sy = cells.sy; this.sz = cells.sz;
        this.palette = palette; this.cells = cells; this.ground = ground; this.data = data; this.biome = biome;
        this.shape = measure();
    }

    public int index(int x, int y, int z) { return cells.index(x, y, z); }
    int x(int i) { return cells.x(i); }
    int y(int i) { return cells.y(i); }
    int z(int i) { return cells.z(i); }
    boolean in(int x, int y, int z) { return cells.in(x, y, z); }
    public int size() { return cells.size(); }
    public BlockState state(int i) { return palette.get(cells.get(i)); }
    public BlockState state(int x, int y, int z) { return palette.get(cells.or0(x, y, z)); }
    /** Whether anything stands at {@code i} that isn't just the ground. */
    public boolean built(int i) { return cells.get(i) != 0 && !ground.get(i); }
    /** How many blocks somebody put there, as near as can be told. */
    public int blocks() { return shape.blocks; }
    public Shape shape() { return shape; }
    /** How wide it is: its box, or what is built in it where somebody marked a great box round it. */
    int across() { int box = Math.max(sx, sz); return box <= GREAT ? box : shape.wide(); }

    private Shape measure() {
        // The middle one of the land's heights: what it stood on may slope.
        int[] tops = Arrays.stream(tops(cells, ground)).filter(y -> y >= 0).sorted().toArray();
        int land = tops.length == 0 ? -1 : tops[tops.length / 2] + 1;
        int[] b = {sx, sy, sz, -1, -1, -1, 0, 0};
        cells.each((x, y, z, id) -> {
            if (ground.get(index(x, y, z))) return;
            b[0] = Math.min(b[0], x); b[1] = Math.min(b[1], y); b[2] = Math.min(b[2], z);
            b[3] = Math.max(b[3], x); b[4] = Math.max(b[4], y); b[5] = Math.max(b[5], z);
            b[6]++;
            if (y < land) b[7]++;
        });
        if (b[6] == 0) return new Shape(0, 0, 0, 0, 0, 0, 0, land, false);
        return new Shape(b[0], b[1], b[2], b[3], b[4], b[5], b[6], land, land >= 0 && b[7] <= b[6] * .7);
    }

    /** How high the land is in each column (x, then z), or -1 where there is none. */
    static int[] tops(Cells cells, BitSet ground) {
        int[] tops = new int[cells.sx * cells.sz];
        Arrays.fill(tops, -1);
        cells.each((x, y, z, id) -> { int column = x * cells.sz + z; if (y > tops[column] && ground.get(column * cells.sy + y)) tops[column] = y; });
        return tops;
    }

    // ------------------------------------------------------------------
    // Taking it
    // ------------------------------------------------------------------

    /** What stands from {@code min} to {@code max} (both included) in {@code level} now, all of it at once: for a small one, or one nobody waits for (tests). */
    public static BuildCopy take(ServerLevel level, BlockPos min, BlockPos max) { return new BuildReader(level, min, max).now().finish(); }

    /** A copy of what a {@link BuildReader} read; {@code placed}, the cells a player is known to have filled. */
    static BuildCopy of(Cells cells, List<BlockState> palette, Map<Integer, CompoundTag> data, @Nullable ResourceLocation biome, BitSet placed) {
        return trimmed(palette, cells, ground(palette, cells, placed), data, biome);
    }

    /** Without the rock far under it and the sky over it, where a great box holds many blocks of either: nobody sees the one, and the other is nothing. */
    private static BuildCopy trimmed(List<BlockState> palette, Cells cells, BitSet ground, Map<Integer, CompoundTag> data, @Nullable ResourceLocation biome) {
        if (cells.sy <= GREAT) return new BuildCopy(palette, cells, ground, data, biome);
        int[] range = {cells.sy, 0};
        for (int top : tops(cells, ground)) if (top >= 0) range[0] = Math.min(range[0], top - BuildLook.hangs(cells.sx, cells.sz) - 2);
        cells.each((x, y, z, id) -> {
            range[1] = Math.max(range[1], y);
            if (y < range[0] && !ground.get(cells.index(x, y, z))) range[0] = y;
        });
        int low = Math.max(0, range[0]) & ~15, sy = Math.max(1, range[1] + 1 - low);
        if (low == 0 && cells.sy - sy < 16) return new BuildCopy(palette, cells, ground, data, biome);
        Cells kept = new Cells(cells.sx, sy, cells.sz);
        BitSet land = new BitSet();
        cells.each((x, y, z, id) -> {
            if (y < low) return;
            kept.set(x, y - low, z, id);
            if (ground.get(cells.index(x, y, z))) land.set(kept.index(x, y - low, z));
        });
        Map<Integer, CompoundTag> held = new HashMap<>();
        data.forEach((i, tag) -> held.put(kept.index(cells.x(i), cells.y(i) - low, cells.z(i)), tag));
        return new BuildCopy(palette, kept.pack(), land, held, biome);
    }

    /** Whether {@code s} is what land is made of. */
    static boolean isLand(BlockState s) { return land(s) != 0; }

    private static int land(BlockState s) {
        if (s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.PODZOL) || s.is(Blocks.MYCELIUM) || s.is(Blocks.DIRT_PATH) || s.is(Blocks.FARMLAND)) return TURF;
        if (s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(Blocks.GRAVEL) || s.is(Blocks.CLAY) || s.is(Blocks.SNOW_BLOCK)) return SOIL;
        if (s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.BASE_STONE_NETHER) || s.is(Tags.Blocks.ORES) || s.is(Blocks.BEDROCK) || s.is(Blocks.SANDSTONE)
                || s.is(Blocks.RED_SANDSTONE) || s.is(Blocks.CALCITE) || s.is(Blocks.DRIPSTONE_BLOCK) || s.is(Blocks.END_STONE)) return ROCK;
        return s.getBlock() instanceof LiquidBlock ? WATER : 0;
    }

    /**
     * What of it is only land: everything the land under the box reaches through more land, as land lies (nothing stands on
     * turf, no rock on soil), so a stone wall on the grass isn't taken for a hill. What a player is known to have put down
     * ({@link PlayerBuilt}, in {@code placed}) never is.
     */
    private static BitSet ground(List<BlockState> palette, Cells cells, BitSet placed) {
        int[] kinds = new int[palette.size()];
        for (int i = 1; i < kinds.length; i++) kinds[i] = land(palette.get(i));
        BitSet ground = new BitSet();
        IntArrayFIFOQueue queue = new IntArrayFIFOQueue();
        var reach = new Object() {
            void to(int x, int y, int z) {
                if (!cells.in(x, y, z)) return;
                int i = cells.index(x, y, z);
                if (ground.get(i) || kinds[cells.get(x, y, z)] == 0 || placed.get(i)) return;
                ground.set(i);
                queue.enqueue(i);
            }
        };
        for (int x = 0; x < cells.sx; x++) for (int z = 0; z < cells.sz; z++) reach.to(x, 0, z);
        while (!queue.isEmpty()) {
            int i = queue.dequeueInt(), column = i / cells.sy, x = column / cells.sz, y = i - column * cells.sy, z = column % cells.sz, from = kinds[cells.get(x, y, z)];
            reach.to(x + 1, y, z);
            reach.to(x - 1, y, z);
            reach.to(x, y, z + 1);
            reach.to(x, y, z - 1);
            reach.to(x, y - 1, z);
            if (y + 1 >= cells.sy) continue;
            int above = kinds[cells.get(x, y + 1, z)];
            if (above == WATER || from != TURF && !(from == SOIL && above == ROCK)) reach.to(x, y + 1, z);
        }
        return ground;
    }

    // ------------------------------------------------------------------
    // Keeping it
    // ------------------------------------------------------------------

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putIntArray("size", new int[]{sx, sy, sz});
        ListTag states = new ListTag();
        for (BlockState s : palette) states.add(NbtUtils.writeBlockState(s));
        t.put("palette", states);
        // Runs: how many more like it, then which.
        IntArrayList runs = new IntArrayList();
        int all = cells.size(), last = -1, run = 0;
        for (int x = 0; x < sx; x++) for (int z = 0; z < sz; z++) for (int y = 0; y < sy; y++) {
            int id = cells.get(x, y, z);
            if (id == last && run < 0xFFFF) { run++; continue; }
            if (run > 0) runs.add(run << 16 | last);
            last = id;
            run = 1;
        }
        if (all > 0) runs.add(run << 16 | last);
        t.putIntArray("cells", runs.toIntArray());
        t.putLongArray("ground", ground.toLongArray());
        ListTag written = new ListTag();
        data.forEach((i, tag) -> { CompoundTag c = new CompoundTag(); c.putInt("at", i); c.put("data", tag); written.add(c); });
        t.put("written", written);
        if (biome != null) t.putString("biome", biome.toString());
        return t;
    }

    /** Null if it can't be read. */
    public static @Nullable BuildCopy load(CompoundTag t) {
        int[] size = t.getIntArray("size");
        if (size.length != 3) return null;
        if (!Cells.fits(size[0], size[1], size[2])) return null;
        List<BlockState> palette = new ArrayList<>();
        for (Tag s : t.getList("palette", Tag.TAG_COMPOUND)) palette.add(NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), (CompoundTag) s));
        Cells cells = new Cells(size[0], size[1], size[2]);
        int at = 0, all = cells.size();
        for (int run : t.getIntArray("cells")) {
            int n = run >>> 16, id = run & 0xFFFF;
            if (n > all - at || id >= palette.size()) return null;
            // (A block of a mod that is gone reads as air: it is simply not there any more.)
            cells.fill(at, n, palette.get(id).isAir() ? 0 : id);
            at += n;
        }
        if (at != all) return null;
        Map<Integer, CompoundTag> data = new HashMap<>();
        for (Tag w : t.getList("written", Tag.TAG_COMPOUND)) data.put(((CompoundTag) w).getInt("at"), ((CompoundTag) w).getCompound("data"));
        return new BuildCopy(palette, cells.pack(), BitSet.valueOf(t.getLongArray("ground")), data,
                t.contains("biome") ? ResourceLocation.tryParse(t.getString("biome")) : null);
    }
}
