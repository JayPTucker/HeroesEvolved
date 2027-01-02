package com.jayptucker.heroesevolved.builds;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Mth;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.storage.RegionFileVersion;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.fml.loading.FMLPaths;
import org.jetbrains.annotations.Nullable;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.LongConsumer;
import java.util.stream.Stream;

/**
 * Another world, read from its folder while this one runs (docs/falling-builds.md, "Bringing builds from an old world"): its blocks, what is
 * in them, who woke where, and the builds that were marked in it. Nothing in it is ever written, not even what the game's own reader would
 * tidy, and nothing of it is loaded, so its land isn't made, its mobs aren't there and this server never stops for it. Any thread may read
 * it, one at a time. Blocks and items of mods that are gone read as nothing.
 */
final class OldWorld implements AutoCloseable {
    /** Where a world can be put if it can't be put beside this one. */
    static final String SHELF = "heroesevolved/old-worlds";
    private static final int SECTOR = 4096, FILES = 32;

    /** What an old world's folder is called. */
    final String name;
    final Path folder;
    private final Map<Path, FileChannel> open = new LinkedHashMap<>(16, .75F, true);

    OldWorld(Path folder) { this.folder = folder; this.name = folder.getFileName().toString(); }

    // ------------------------------------------------------------------
    // Finding one
    // ------------------------------------------------------------------

    /** Every other world there is to read: in the folder this one is in (the list of worlds, or the server's own folder), and on the shelf. Newest first. */
    static List<OldWorld> all(MinecraftServer server) {
        Path here = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        Map<String, Path> found = new LinkedHashMap<>();
        for (Path in : new Path[]{here.getParent(), FMLPaths.GAMEDIR.get().resolve(SHELF)}) {
            if (in == null || !Files.isDirectory(in)) continue;
            try (Stream<Path> list = Files.list(in)) {
                for (Path p : list.toList()) if (!p.toAbsolutePath().normalize().equals(here) && world(p)) found.putIfAbsent(p.getFileName().toString(), p);
            } catch (IOException | RuntimeException e) { HeroesEvolved.LOGGER.warn("Couldn't look for old worlds in {}", in, e); }
        }
        return found.values().stream().sorted(Comparator.comparingLong(OldWorld::played).reversed()).map(OldWorld::new).toList();
    }

    static @Nullable OldWorld named(MinecraftServer server, String name) { return all(server).stream().filter(w -> w.name.equals(name)).findFirst().orElse(null); }

    /** (Only the marked builds of one, without the rest of it, will do.) */
    private static boolean world(Path p) { return Files.isRegularFile(p.resolve("level.dat")) || Files.isRegularFile(marks(p)); }
    private static Path marks(Path p) { return p.resolve("data").resolve("heroesevolved_builds.dat"); }

    /** When it was last played, by its files. */
    static long played(Path p) {
        try { return Files.getLastModifiedTime(Files.exists(p.resolve("level.dat")) ? p.resolve("level.dat") : marks(p)).toMillis(); }
        catch (IOException e) { return 0; }
    }

    // ------------------------------------------------------------------
    // What is known of it
    // ------------------------------------------------------------------

    /** The builds an admin marked in it. */
    Collection<Builds.Build> marked() {
        CompoundTag t = read(marks(folder));
        return t == null ? List.of() : Builds.load(t.getCompound("data"), null).all();
    }

    /** The copy of one of those that was kept with it, or null. */
    @Nullable BuildCopy kept(String build) { return BuildKeeper.open(folder.resolve("heroesevolved_builds").resolve(build + ".nbt"), build); }

    /** Where somebody woke. */
    record Bed(UUID player, ResourceKey<Level> dimension, BlockPos at) {}

    /** Where everybody who ever played it last woke, if that was a place of their own. */
    List<Bed> beds() {
        List<Bed> out = new ArrayList<>();
        Path data = folder.resolve("playerdata");
        if (!Files.isDirectory(data)) return out;
        try (Stream<Path> list = Files.list(data)) {
            for (Path p : list.sorted().toList()) {
                String file = p.getFileName().toString();
                if (!file.matches("[0-9a-f-]{36}\\.dat")) continue;
                CompoundTag t = read(p);
                if (t == null || !t.contains("SpawnX", Tag.TAG_ANY_NUMERIC)) continue;
                ResourceLocation in = ResourceLocation.tryParse(t.contains("SpawnDimension") ? t.getString("SpawnDimension") : "minecraft:overworld");
                if (in != null) out.add(new Bed(UUID.fromString(file.substring(0, 36)), ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, in),
                        new BlockPos(t.getInt("SpawnX"), t.getInt("SpawnY"), t.getInt("SpawnZ"))));
            }
        } catch (IOException | RuntimeException e) { HeroesEvolved.LOGGER.warn("Couldn't read who played {}", folder, e); }
        return out;
    }

    private static @Nullable CompoundTag read(Path file) {
        if (!Files.isRegularFile(file)) return null;
        try { return NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()); }
        catch (IOException | RuntimeException e) { HeroesEvolved.LOGGER.warn("Couldn't read {}", file, e); return null; }
    }

    // ------------------------------------------------------------------
    // Its land
    // ------------------------------------------------------------------

    /** One chunk as it was saved. */
    static final class Chunk {
        private static final BlockState[] NOTHING = new BlockState[0];
        final ChunkPos pos;
        final CompoundTag tag;
        private final Map<Integer, BlockState[]> sections = new HashMap<>();
        private final Map<Integer, CompoundTag> saved = new HashMap<>();
        private final long[] placed;

        Chunk(ChunkPos pos, CompoundTag tag) {
            this.pos = pos; this.tag = tag;
            for (Tag s : tag.getList("sections", Tag.TAG_COMPOUND)) saved.put((int) ((CompoundTag) s).getByte("Y"), (CompoundTag) s);
            placed = tag.getCompound("neoforge:attachments").getCompound(HeroesEvolved.MOD_ID + ":player_built").get("placed") instanceof LongArrayTag marks ? marks.getAsLongArray() : new long[0];
        }

        /** All 4096 blocks of the cube at height {@code sy} (in cubes), y then z then x; one alone if it is all alike; none if it is air. */
        BlockState[] section(int sy) { return sections.computeIfAbsent(sy, y -> saved.get(y) instanceof CompoundTag s ? blocks(s.getCompound("block_states")) : NOTHING); }

        private static BlockState[] blocks(CompoundTag t) {
            ListTag names = t.getList("palette", Tag.TAG_COMPOUND);
            BlockState[] palette = new BlockState[names.size()];
            boolean any = false;
            for (int i = 0; i < palette.length; i++) { palette[i] = NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), names.getCompound(i)); any |= !palette[i].isAir(); }
            if (!any) return NOTHING;
            if (palette.length == 1) return palette;
            long[] data = t.getLongArray("data");
            int bits = Math.max(4, Mth.ceillog2(palette.length)), each = 64 / bits;
            long mask = (1L << bits) - 1;
            if (data.length < (4096 + each - 1) / each) return NOTHING;
            BlockState[] out = new BlockState[4096];
            for (int i = 0; i < 4096; i++) { int id = (int) (data[i / each] >>> i % each * bits & mask); out[i] = id < palette.length ? palette[id] : Blocks.AIR.defaultBlockState(); }
            return out;
        }

        BlockState state(int x, int y, int z) {
            BlockState[] s = section(y >> 4);
            return s.length == 0 ? Blocks.AIR.defaultBlockState() : s.length == 1 ? s[0] : s[(y & 15) << 8 | (z & 15) << 4 | x & 15];
        }

        /** Every place where a player is known to have put something down. */
        void placed(LongConsumer at) { for (long p : placed) at.accept(p); }

        @Nullable ResourceLocation biome(int y) {
            CompoundTag s = saved.get(y >> 4);
            return s == null ? null : ResourceLocation.tryParse(s.getCompound("biomes").getList("palette", Tag.TAG_STRING).getString(0));
        }
    }

    /** The chunk at {@code pos} of {@code dimension}, or null if nobody was ever there (or it can't be read). */
    @Nullable Chunk chunk(ResourceKey<Level> dimension, ChunkPos pos) {
        Path region = DimensionType.getStorageFolder(dimension, folder).resolve("region");
        try {
            CompoundTag t = saved(region, pos);
            if (t == null || !t.contains("sections")) return null;
            int version = NbtUtils.getDataVersion(t, -1);
            if (version < SharedConstants.getCurrentVersion().getDataVersion().getVersion()) t = DataFixTypes.CHUNK.updateToCurrentVersion(DataFixers.getDataFixer(), t, version);
            return new Chunk(pos, t);
        } catch (IOException | RuntimeException e) {
            HeroesEvolved.LOGGER.warn("Couldn't read the chunk {} of {} in {}", pos, dimension.location(), folder, e);
            return null;
        }
    }

    /** What the region files hold of {@code pos}: a table of where each chunk starts, then how long it is, how it is packed, and it. */
    private @Nullable CompoundTag saved(Path region, ChunkPos pos) throws IOException {
        FileChannel file = file(region.resolve("r." + pos.getRegionX() + "." + pos.getRegionZ() + ".mca"));
        if (file == null) return null;
        ByteBuffer at = bytes(file, (pos.getRegionLocalX() + pos.getRegionLocalZ() * 32) * 4L, 4);
        int where = at == null ? 0 : at.getInt(0) >>> 8;
        if (where < 2) return null;
        ByteBuffer head = bytes(file, (long) where * SECTOR, 5);
        if (head == null) return null;
        int length = head.getInt(0) - 1, kind = head.get(4) & 0xFF;
        RegionFileVersion packed = RegionFileVersion.fromId(kind & 127);
        if (packed == null || length < 0) return null;
        // (One too big for the file is in a file of its own.)
        ByteBuffer held = (kind & 128) == 0 ? bytes(file, (long) where * SECTOR + 5, length) : null;
        if (held == null && (kind & 128) == 0) return null;
        try (InputStream raw = held != null ? new ByteArrayInputStream(held.array()) : Files.newInputStream(region.resolve("c." + pos.x + "." + pos.z + ".mcc"));
             DataInputStream in = new DataInputStream(packed.wrap(raw))) {
            return NbtIo.read(in, NbtAccounter.unlimitedHeap());
        }
    }

    private static @Nullable ByteBuffer bytes(FileChannel file, long from, int n) throws IOException {
        if (from + n > file.size()) return null;
        ByteBuffer out = ByteBuffer.allocate(n);
        while (out.hasRemaining()) if (file.read(out, from + out.position()) < 0) return null;
        return out;
    }

    private @Nullable FileChannel file(Path p) throws IOException {
        FileChannel had = open.get(p);
        if (had != null) return had;
        if (!Files.isRegularFile(p)) return null;
        if (open.size() >= FILES) { Path oldest = open.keySet().iterator().next(); open.remove(oldest).close(); }
        FileChannel file = FileChannel.open(p, StandardOpenOption.READ);
        open.put(p, file);
        return file;
    }

    @Override
    public void close() {
        for (FileChannel file : open.values()) try { file.close(); } catch (IOException ignored) { }
        open.clear();
    }

    // ------------------------------------------------------------------
    // A build in it
    // ------------------------------------------------------------------

    /** What was read of a box: {@link #clean} on the server's thread, then {@link #finish} on any. */
    static final class Box {
        private final Cells cells;
        private final List<BlockState> palette = new ArrayList<>(List.of(Blocks.AIR.defaultBlockState()));
        private final Map<Integer, CompoundTag> data = new HashMap<>();
        private final java.util.BitSet placed = new java.util.BitSet();
        private @Nullable ResourceLocation biome;
        /** How many of its chunks were there. */
        int chunks;
        Box(Cells cells) { this.cells = cells; }

        /** What is in its chests, as a build takes it along ({@link Stores#clean}). */
        Box clean() {
            data.replaceAll((i, t) -> {
                for (String own : new String[]{"id", "x", "y", "z", "keepPacked"}) t.remove(own);
                QioDrives.empty(t);
                try { return Stores.clean(t); }
                catch (RuntimeException broken) { HeroesEvolved.LOGGER.error("Couldn't copy what is in one of an old world's chests", broken); return new CompoundTag(); }
            });
            return this;
        }

        BuildCopy finish() { return BuildCopy.of(cells.pack(), palette, data, biome, placed); }
    }

    /** Everything from {@code min} to {@code max} of {@code dimension}, as {@link BuildReader} reads what stands in this world. */
    Box box(ResourceKey<Level> dimension, BlockPos min, BlockPos max) {
        Box out = new Box(new Cells(max.getX() - min.getX() + 1, max.getY() - min.getY() + 1, max.getZ() - min.getZ() + 1));
        Map<BlockState, Integer> ids = new HashMap<>();
        for (long c : HeldChunks.around(min, max)) {
            Chunk chunk = chunk(dimension, new ChunkPos(c));
            if (chunk == null) continue;
            int bx = chunk.pos.getMinBlockX(), bz = chunk.pos.getMinBlockZ();
            int x0 = Math.max(bx, min.getX()), x1 = Math.min(bx + 15, max.getX()), z0 = Math.max(bz, min.getZ()), z1 = Math.min(bz + 15, max.getZ());
            if (out.chunks++ == 0) out.biome = chunk.biome((min.getY() + max.getY()) / 2);
            for (int part = min.getY() >> 4; part <= max.getY() >> 4; part++) {
                BlockState[] blocks = chunk.section(part);
                if (blocks.length == 0) continue;
                int by = part << 4, y0 = Math.max(by, min.getY()), y1 = Math.min(by + 15, max.getY());
                for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) for (int y = y0; y <= y1; y++) {
                    BlockState s = blocks.length == 1 ? blocks[0] : blocks[(y & 15) << 8 | (z & 15) << 4 | x & 15];
                    if (s.isAir()) continue;
                    Integer id = ids.get(s);
                    if (id == null) { if (out.palette.size() >= 0xFFFF) continue; ids.put(s, id = out.palette.size()); out.palette.add(s); }
                    out.cells.set(x - min.getX(), y - min.getY(), z - min.getZ(), id);
                }
            }
            for (Tag e : chunk.tag.getList("block_entities", Tag.TAG_COMPOUND)) {
                CompoundTag t = (CompoundTag) e;
                int x = t.getInt("x"), y = t.getInt("y"), z = t.getInt("z");
                if (x < x0 || x > x1 || z < z0 || z > z1 || y < min.getY() || y > max.getY()) continue;
                BlockState s = chunk.state(x, y, z);
                if (Salvage.written(s) || Stores.is(s)) out.data.put(out.cells.index(x - min.getX(), y - min.getY(), z - min.getZ()), t.copy());
            }
            chunk.placed(at -> {
                int x = BlockPos.getX(at), y = BlockPos.getY(at), z = BlockPos.getZ(at);
                if (x >= x0 && x <= x1 && z >= z0 && z <= z1 && y >= min.getY() && y <= max.getY()) out.placed.set(out.cells.index(x - min.getX(), y - min.getY(), z - min.getZ()));
            });
        }
        return out;
    }
}
