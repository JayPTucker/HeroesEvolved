package com.jayptucker.heroesevolved.builds;

import com.jayptucker.heroesevolved.vibe.BreachSnapshot;
import com.jayptucker.heroesevolved.village.PlayerBuilt;
import it.unimi.dsi.fastutil.ints.IntArrayFIFOQueue;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A copy of a build in the old world (docs/falling-builds.md): every block in its box, which of them are only the ground
 * it stands on, what is written on its signs, banners and heads, and what is in its chests ({@link Stores}: whole here,
 * mostly ash once it has fallen). Saved in the world's folder; blocks of a mod that has since been taken out load as air.
 */
public final class BuildCopy {
    /** The most a build may be along each side. */
    public static final int MOST = 64;
    private static final int ROCK = 1, SOIL = 2, TURF = 3, WATER = 4;

    public final int sx, sy, sz;
    final List<BlockState> palette;
    /** An index into the palette for each cell (0 is air), in {@link #index} order. */
    final short[] cells;
    /** The land under and round it: seen under it in the sky, never part of the wreck. */
    final BitSet ground;
    /** What is written on it and kept in it, by cell: signs, banners, heads, books on lecterns, chests. Never changed: the wreck has copies. */
    final Map<Integer, CompoundTag> data;
    final @Nullable ResourceLocation biome;

    private BuildCopy(int sx, int sy, int sz, List<BlockState> palette, short[] cells, BitSet ground, Map<Integer, CompoundTag> data,
                      @Nullable ResourceLocation biome) {
        this.sx = sx; this.sy = sy; this.sz = sz;
        this.palette = palette; this.cells = cells; this.ground = ground; this.data = data; this.biome = biome;
    }

    public int index(int x, int y, int z) { return (x * sz + z) * sy + y; }
    int x(int i) { return i / sy / sz; }
    int y(int i) { return i % sy; }
    int z(int i) { return i / sy % sz; }
    boolean in(int x, int y, int z) { return x >= 0 && y >= 0 && z >= 0 && x < sx && y < sy && z < sz; }
    public int size() { return cells.length; }
    public BlockState state(int i) { return palette.get(cells[i] & 0xFFFF); }
    public BlockState state(int x, int y, int z) { return in(x, y, z) ? state(index(x, y, z)) : Blocks.AIR.defaultBlockState(); }
    /** Whether anything stands at {@code i} that isn't just the ground. */
    public boolean built(int i) { return cells[i] != 0 && !ground.get(i); }
    /** How many blocks somebody put there, as near as can be told. */
    public int blocks() { int n = 0; for (int i = 0; i < cells.length; i++) if (built(i)) n++; return n; }

    // ------------------------------------------------------------------
    // Taking it
    // ------------------------------------------------------------------

    /** Whether every chunk from {@code min} to {@code max} is loaded. */
    static boolean loaded(ServerLevel level, BlockPos min, BlockPos max) {
        for (int x = min.getX() >> 4; x <= max.getX() >> 4; x++) for (int z = min.getZ() >> 4; z <= max.getZ() >> 4; z++)
            if (level.getChunkSource().getChunkNow(x, z) == null) return false;
        return true;
    }

    /** What stands from {@code min} to {@code max} (both included) in {@code level} now. Its chunks must be loaded. */
    public static BuildCopy take(ServerLevel level, BlockPos min, BlockPos max) {
        int sx = max.getX() - min.getX() + 1, sy = max.getY() - min.getY() + 1, sz = max.getZ() - min.getZ() + 1;
        List<BlockState> palette = new ArrayList<>(List.of(Blocks.AIR.defaultBlockState()));
        Object2IntOpenHashMap<BlockState> ids = new Object2IntOpenHashMap<>();
        short[] cells = new short[sx * sy * sz];
        Map<Integer, CompoundTag> data = new HashMap<>();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = 0; x < sx; x++) for (int z = 0; z < sz; z++) {
            LevelChunk chunk = level.getChunk(min.getX() + x >> 4, min.getZ() + z >> 4);
            for (int y = 0; y < sy; y++) {
                p.set(min.getX() + x, min.getY() + y, min.getZ() + z);
                BlockState s = level.isOutsideBuildHeight(p) ? Blocks.AIR.defaultBlockState() : chunk.getBlockState(p);
                if (s.isAir()) continue;
                int id = ids.getOrDefault(s, 0);
                if (id == 0) { id = palette.size(); palette.add(s); ids.put(s, id); }
                int i = (x * sz + z) * sy + y;
                cells[i] = (short) id;
                if ((Salvage.written(s) || Stores.is(s)) && chunk.getBlockEntity(p) instanceof BlockEntity be && Stores.read(be, level.registryAccess()) instanceof CompoundTag kept) data.put(i, kept);
            }
        }
        ResourceLocation biome = level.getBiome(new BlockPos(min.getX() + sx / 2, Math.min(max.getY(), level.getMaxBuildHeight() - 1), min.getZ() + sz / 2))
                .unwrapKey().map(k -> k.location()).orElse(null);
        BuildCopy copy = new BuildCopy(sx, sy, sz, palette, cells, new BitSet(), data, biome);
        copy.findGround(level, min);
        return copy;
    }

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
     * ({@link PlayerBuilt}) never is.
     */
    private void findGround(ServerLevel level, BlockPos min) {
        int[] kinds = new int[palette.size()];
        for (int i = 1; i < kinds.length; i++) kinds[i] = land(palette.get(i));
        IntArrayFIFOQueue queue = new IntArrayFIFOQueue();
        for (int x = 0; x < sx; x++) for (int z = 0; z < sz; z++) reach(level, min, x, 0, z, kinds, queue);
        while (!queue.isEmpty()) {
            int i = queue.dequeueInt(), x = x(i), y = y(i), z = z(i), from = kinds[cells[i] & 0xFFFF];
            reach(level, min, x + 1, y, z, kinds, queue);
            reach(level, min, x - 1, y, z, kinds, queue);
            reach(level, min, x, y, z + 1, kinds, queue);
            reach(level, min, x, y, z - 1, kinds, queue);
            reach(level, min, x, y - 1, z, kinds, queue);
            if (y + 1 >= sy) continue;
            int above = kinds[cells[index(x, y + 1, z)] & 0xFFFF];
            if (above == WATER || from != TURF && !(from == SOIL && above == ROCK)) reach(level, min, x, y + 1, z, kinds, queue);
        }
    }

    private void reach(ServerLevel level, BlockPos min, int x, int y, int z, int[] kinds, IntArrayFIFOQueue queue) {
        if (!in(x, y, z)) return;
        int i = index(x, y, z);
        if (ground.get(i) || kinds[cells[i] & 0xFFFF] == 0 || PlayerBuilt.is(level, min.offset(x, y, z))) return;
        ground.set(i);
        queue.enqueue(i);
    }

    // ------------------------------------------------------------------
    // Seeing it
    // ------------------------------------------------------------------

    /**
     * It as it is seen in space and coming down out of the sky: the build on its own piece of land, torn out of the
     * ground, rounded underneath. In its own light, centred on nothing: {@link BreachSnapshot}'s blocks lie round 0, 0, 0.
     */
    public BreachSnapshot look(RegistryAccess registries) { return look == null ? look = looks(registries) : look; }
    private @Nullable BreachSnapshot look;

    private BreachSnapshot looks(RegistryAccess registries) {
        int air = Block.getId(Blocks.AIR.defaultBlockState());
        int[] ids = new int[palette.size()], states = new int[cells.length];
        for (int i = 0; i < ids.length; i++) ids[i] = Block.getId(palette.get(i));
        float deep = Math.clamp(Math.min(sx, sz) * .3F, 3, 14);
        for (int x = 0; x < sx; x++) for (int z = 0; z < sz; z++) {
            int top = -1;
            boolean stands = false;
            for (int y = sy - 1; y >= 0; y--) {
                int i = index(x, y, z);
                if (built(i)) { stands = true; states[i] = ids[cells[i] & 0xFFFF]; continue; }
                states[i] = air;
                if (cells[i] == 0) continue;
                if (top < 0) top = y;
                double u = Math.abs((x + .5) / sx * 2 - 1), w = Math.abs((z + .5) / sz * 2 - 1), r = Math.pow(Math.pow(u, 2.6) + Math.pow(w, 2.6), 1 / 2.6);
                double left = deep * (1 - r * r) + 1.6 * (Salvage.noise(x / 2.5, 0, z / 2.5, 5) - .5);
                if (top - y < Math.max(left, stands ? 1 : 0)) states[i] = ids[cells[i] & 0xFFFF];
            }
        }
        byte[] light = new byte[states.length];
        java.util.Arrays.fill(light, (byte) 0xFF);
        var biomes = registries.registryOrThrow(Registries.BIOME);
        Biome here = biome == null ? null : biomes.get(biome);
        return new BreachSnapshot(new BlockPos(-(sx / 2), -(sy / 2), -(sz / 2)), sx, sy, sz, states, light, 0, here == null ? -1 : biomes.getId(here),
                here == null ? 0x3F76E4 : here.getWaterColor());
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
        it.unimi.dsi.fastutil.ints.IntArrayList runs = new it.unimi.dsi.fastutil.ints.IntArrayList();
        for (int i = 0; i < cells.length; ) {
            int run = 1;
            while (i + run < cells.length && run < 0xFFFF && cells[i + run] == cells[i]) run++;
            runs.add(run << 16 | cells[i] & 0xFFFF);
            i += run;
        }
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
        for (int side : size) if (side < 1 || side > MOST) return null;
        List<BlockState> palette = new ArrayList<>();
        for (Tag s : t.getList("palette", Tag.TAG_COMPOUND)) palette.add(NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), (CompoundTag) s));
        short[] cells = new short[size[0] * size[1] * size[2]];
        int at = 0;
        for (int run : t.getIntArray("cells")) {
            int n = run >>> 16, id = run & 0xFFFF;
            if (at + n > cells.length || id >= palette.size()) return null;
            // (A block of a mod that is gone reads as air: it is simply not there any more.)
            java.util.Arrays.fill(cells, at, at + n, palette.get(id).isAir() ? 0 : (short) id);
            at += n;
        }
        if (at != cells.length) return null;
        Map<Integer, CompoundTag> data = new HashMap<>();
        for (Tag w : t.getList("written", Tag.TAG_COMPOUND)) data.put(((CompoundTag) w).getInt("at"), ((CompoundTag) w).getCompound("data"));
        return new BuildCopy(size[0], size[1], size[2], palette, cells, BitSet.valueOf(t.getLongArray("ground")), data,
                t.contains("biome") ? ResourceLocation.tryParse(t.getString("biome")) : null);
    }
}
