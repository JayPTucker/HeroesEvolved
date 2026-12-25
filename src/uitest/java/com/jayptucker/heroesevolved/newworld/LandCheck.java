package com.jayptucker.heroesevolved.newworld;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * What the land really comes out as on a server with nobody on it ({@code tools/land-check.init.gradle}): the old world's
 * ground, written down and compared block by block with an earlier run's (so a terrain mod kept out of it can be proved to
 * be); where people would come down in the new world; its ores against the old world's; and which biomes have no monsters.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class LandCheck {
    private static final int[][] OLD = {{0, 0}, {900, -400}, {-1500, 700}, {2600, 2100}, {-3100, -2800}, {5200, -900}};
    private static final int[][] NEW = {{0, 0}, {1200, 500}, {-1700, 900}, {2400, -2600}, {-3600, -1500}, {4800, 3300}, {-5200, 4100}, {700, -5900}};
    private static final List<String> REPORT = new ArrayList<>();

    private LandCheck() {}

    @SubscribeEvent public static void started(ServerStartedEvent event) {
        if (!Boolean.getBoolean("heroes.check.land")) return;
        MinecraftServer server = event.getServer();
        try {
            for (String line : NewWorldGen.status(server)) say("file: " + line);
            old(server);
            landings(server);
            ores(server);
            grows(server);
            monsters(server);
            say("DONE");
        } catch (Throwable t) {
            say("FAIL " + t);
            t.printStackTrace();
        }
        server.halt(false);
    }

    private static void say(String line) {
        REPORT.add(line);
        System.out.println("LAND " + line);
        try { Files.write(Path.of("land-check.txt"), REPORT); } catch (IOException e) { throw new java.io.UncheckedIOException(e); }
    }

    // ---------------------------------------------------------------- the old world, block by block

    private static void old(MinecraftServer server) throws IOException {
        ServerLevel level = server.overworld();
        Path mine = Path.of("old-world.bin.gz"), other = Path.of(System.getProperty("heroes.check.land.against", ""));
        boolean compare = !other.toString().isEmpty() && Files.exists(other);
        long blocks = 0, differ = 0, biomes = 0, biomesDiffer = 0, tops = 0, topsDiffer = 0;
        Map<String, Integer> what = new TreeMap<>();
        TreeSet<String> names = new TreeSet<>();
        try (DataOutputStream out = new DataOutputStream(new GZIPOutputStream(new BufferedOutputStream(Files.newOutputStream(mine))));
             DataInputStream in = compare ? new DataInputStream(new GZIPInputStream(new BufferedInputStream(Files.newInputStream(other)))) : null) {
            for (int[] spot : OLD) {
                // The ground round them first, so everything that grows over an edge has grown.
                for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) level.getChunk((spot[0] >> 4) + x, (spot[1] >> 4) + z);
                for (int cx = -2; cx <= 2; cx++) for (int cz = -2; cz <= 2; cz++) {
                    LevelChunk chunk = level.getChunk((spot[0] >> 4) + cx, (spot[1] >> 4) + cz);
                    for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                        int top = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
                        out.writeShort(top);
                        tops++;
                        if (in != null && in.readShort() != top) topsDiffer++;
                        for (int y = level.getMinBuildHeight(); y < 200; y++) {
                            int id = Block.getId(chunk.getBlockState(new BlockPos(chunk.getPos().getMinBlockX() + x, y, chunk.getPos().getMinBlockZ() + z)));
                            out.writeInt(id);
                            blocks++;
                            if (in == null) continue;
                            int was = in.readInt();
                            if (was != id) {
                                differ++;
                                what.merge(name(Block.stateById(was)) + " > " + name(Block.stateById(id)), 1, Integer::sum);
                            }
                        }
                    }
                    for (int x = 0; x < 4; x++) for (int z = 0; z < 4; z++) for (int y = -16; y < 48; y += 4) {
                        Holder<Biome> biome = chunk.getNoiseBiome((chunk.getPos().getMinBlockX() >> 2) + x, y, (chunk.getPos().getMinBlockZ() >> 2) + z);
                        String name = biome.unwrapKey().map(k -> k.location().toString()).orElse("?");
                        names.add(name);
                        out.writeUTF(name);
                        biomes++;
                        if (in != null && !in.readUTF().equals(name)) biomesDiffer++;
                    }
                }
            }
        }
        say("old world: " + blocks + " blocks, biomes " + names);
        if (compare) {
            say("old world against the other run: blocks " + part(differ, blocks) + ", ground heights " + part(topsDiffer, tops) + ", biomes " + part(biomesDiffer, biomes));
            what.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(14).forEach(e -> say("  " + e.getValue() + " x " + e.getKey()));
        }
    }

    private static String name(BlockState state) { return BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath(); }

    private static String part(long some, long all) { return some + " of " + all + " differ (" + String.format(java.util.Locale.ROOT, "%.3f", 100.0 * some / Math.max(1, all)) + "%)"; }

    // ---------------------------------------------------------------- the new world

    private static void landings(MinecraftServer server) {
        ServerLevel world = NewWorld.world(server);
        RandomSource random = RandomSource.create(11);
        int open = 0, clear = 0, snow = 0, wet = 0, covered = 0, total = 0;
        long slowest = 0, all = 0;
        TreeMap<String, Integer> where = new TreeMap<>();
        for (int team = 0; team < 12; team++) {
            BlockPos bell = new BlockPos((team % 4 - 2) * 2600, 0, (team / 4 - 1) * 2600);
            List<BlockPos> taken = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                long began = System.nanoTime();
                BlockPos at = LandingSpots.round(world, bell, taken, random);
                long took = (System.nanoTime() - began) / 1_000_000;
                slowest = Math.max(slowest, took);
                all += took;
                taken.add(at);
                total++;
                Holder<Biome> biome = world.getUncachedNoiseBiome(at.getX() >> 2, at.getY() >> 2, at.getZ() >> 2);
                where.merge(biome.unwrapKey().map(k -> k.location().toString()).orElse("?"), 1, Integer::sum);
                if (LandingSpots.open(world, at.getX(), at.getY(), at.getZ())) open++;
                if (!LandingSpots.places(world, at.getX(), at.getZ())) clear++;
                if (biome.value().coldEnoughToSnow(at)) snow++;
                if (team % 3 != 0) continue;                                                          // (the ground itself, for one team in three)
                int floor = world.getChunk(at).getHeight(Heightmap.Types.OCEAN_FLOOR, at.getX() & 15, at.getZ() & 15), top = world.getChunk(at).getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX() & 15, at.getZ() & 15);
                BlockPos ground = new BlockPos(at.getX(), top, at.getZ());
                boolean water = !world.getFluidState(ground).isEmpty();
                if (water) wet++;
                int over = world.getChunk(at).getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX() & 15, at.getZ() & 15);
                if (top > over + 1) covered++;
                say("  landing " + at.toShortString() + " in " + biome.unwrapKey().map(k -> k.location().getPath()).orElse("?") + ": ground really at " + floor + ", on " + name(world.getBlockState(ground)) + (places(world, at) ? " A PLACE NEAR" : "") + (water ? " WATER" : "") + (top > over + 1 ? " UNDER LEAVES" : ""));
            }
        }
        say("landings: " + total + ", open " + open + ", clear of places " + clear + ", snowy " + snow + "; of those looked at, in water " + wet + ", under leaves " + covered + "; each took " + all / total + " ms, " + slowest + " at most; biomes " + where);
    }

    /** Whether a town, a relay station or a Noonday really stands within forty blocks (its box, not its middle). */
    private static boolean places(ServerLevel world, BlockPos at) {
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
            var chunk = world.getChunk((at.getX() >> 4) + x, (at.getZ() >> 4) + z, net.minecraft.world.level.chunk.status.ChunkStatus.STRUCTURE_REFERENCES);
            for (var e : chunk.getAllReferences().entrySet()) if (!e.getValue().isEmpty()
                    && world.registryAccess().registryOrThrow(Registries.STRUCTURE).getKey(e.getKey()).getNamespace().equals(HeroesEvolved.MOD_ID)
                    && (e.getValue().longStream().anyMatch(at2 -> near(world, e.getKey(), at2, at)))) return true;
        }
        return false;
    }

    /** Whether that structure's own ground, begun in chunk {@code start}, comes within forty blocks: about as far as a strike throws things. */
    private static boolean near(ServerLevel world, net.minecraft.world.level.levelgen.structure.Structure structure, long start, BlockPos at) {
        var pos = new net.minecraft.world.level.ChunkPos(start);
        var begun = world.getChunk(pos.x, pos.z, net.minecraft.world.level.chunk.status.ChunkStatus.STRUCTURE_STARTS).getStartForStructure(structure);
        if (begun == null || !begun.isValid()) return false;
        var box = begun.getBoundingBox();
        int dx = Math.max(0, Math.max(box.minX() - at.getX(), at.getX() - box.maxX())), dz = Math.max(0, Math.max(box.minZ() - at.getZ(), at.getZ() - box.maxZ()));
        if (dx * dx + dz * dz >= 40 * 40) return false;
        say("    near " + world.registryAccess().registryOrThrow(Registries.STRUCTURE).getKey(structure) + ", begun in chunk " + pos + ", " + Math.round(Math.sqrt(dx * dx + dz * dz)) + " blocks off");
        return true;
    }

    private static void ores(MinecraftServer server) {
        say("ores a chunk, old world: " + ores(server.overworld(), OLD));
        say("ores a chunk, new world: " + ores(NewWorld.world(server), NEW));
        // The ones that only some land has, looked for where they belong (docs/new-ores.md).
        for (String only : new String[] {"has_polarite", "has_dayglass"}) {
            ServerLevel world = NewWorld.world(server);
            var tag = net.minecraft.tags.TagKey.create(Registries.BIOME, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, only));
            List<int[]> spots = new ArrayList<>();
            for (int[] from : NEW) {
                var found = world.findClosestBiome3d(b -> b.is(tag), new BlockPos(from[0], 90, from[1]), 2400, 64, 64);
                if (found != null) spots.add(new int[] {found.getFirst().getX(), found.getFirst().getZ()});
                if (spots.size() >= 4) break;
            }
            say("ores a chunk, " + only + " (" + spots.size() + " places): " + (spots.isEmpty() ? "none found" : ores(world, spots.toArray(int[][]::new))));
        }
        ServerLevel under = server.getLevel(net.minecraft.resources.ResourceKey.create(Registries.DIMENSION, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "new_nether")));
        if (under != null) say("ores a chunk, new Nether: " + ores(under, OLD));
    }

    private static Map<String, String> ores(ServerLevel level, int[][] spots) {
        Map<String, Integer> count = new TreeMap<>();
        int chunks = 0;
        for (int[] spot : spots) for (int cx = -1; cx <= 1; cx++) for (int cz = -1; cz <= 1; cz++) {
            LevelChunk chunk = level.getChunk((spot[0] >> 4) + cx, (spot[1] >> 4) + cz);
            chunks++;
            for (var section : chunk.getSections()) {
                if (section.hasOnlyAir()) continue;
                section.getStates().count((state, n) -> {
                    String name = name(state);
                    if (name.endsWith("_ore")) count.merge(name.replace("deepslate_", ""), n, Integer::sum);
                });
            }
        }
        Map<String, String> out = new TreeMap<>();
        for (var e : count.entrySet()) out.put(e.getKey(), String.format(java.util.Locale.ROOT, "%.1f", e.getValue() / (double) chunks));
        return out;
    }

    /** The structure sets this level plans nothing of, though its biomes would take them. */
    private static List<String> left(ServerLevel level) {
        var planned = level.getChunkSource().getGeneratorState().possibleStructureSets().stream().map(s -> s.unwrapKey().map(k -> k.location().toString()).orElse("?")).toList();
        var biomes = level.getChunkSource().getGenerator().getBiomeSource().possibleBiomes();
        return level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).holders().filter(s -> s.value().structures().stream()
                .anyMatch(e -> e.structure().value().biomes().stream().anyMatch(biomes::contains))).map(s -> s.key().location().toString()).filter(s -> !planned.contains(s)).sorted().toList();
    }

    /**
     * What the old world grows, in the order it grows it (features.txt): the order gives each thing its dice, so two runs whose
     * lists differ grow the same things in other places.
     */
    @SuppressWarnings("unchecked")
    private static void grows(MinecraftServer server) {
        ServerLevel old = server.overworld();
        var generator = old.getChunkSource().getGenerator();
        List<String> lines = new ArrayList<>();
        for (var biome : generator.getBiomeSource().possibleBiomes()) lines.add("biome " + biome.unwrapKey().map(k -> k.location().toString()).orElse("?"));
        var names = new java.util.IdentityHashMap<Object, String>();
        for (var biome : generator.getBiomeSource().possibleBiomes()) for (var step : generator.getBiomeGenerationSettings(biome).features())
            for (var f : step) names.put(f.value(), f.unwrapKey().map(k -> k.location().toString()).orElse("?"));
        List<net.minecraft.world.level.biome.FeatureSorter.StepFeatureData> steps;
        try {
            var field = net.minecraft.world.level.chunk.ChunkGenerator.class.getDeclaredField("featuresPerStep");
            field.setAccessible(true);
            steps = ((java.util.function.Supplier<List<net.minecraft.world.level.biome.FeatureSorter.StepFeatureData>>) field.get(generator)).get();
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
        for (int step = 0; step < steps.size(); step++) for (int i = 0; i < steps.get(step).features().size(); i++)
            lines.add(step + "." + i + " " + names.get(steps.get(step).features().get(i)));
        try { Files.write(Path.of("features.txt"), lines); } catch (IOException e) { throw new java.io.UncheckedIOException(e); }
    }

    private static void monsters(MinecraftServer server) {
        ServerLevel world = NewWorld.world(server);
        say("structures the new world leaves out: " + left(world) + "; the old world: " + left(server.overworld()));
        List<String> none = new ArrayList<>();
        int all = 0;
        for (Holder<Biome> biome : world.getChunkSource().getGenerator().getBiomeSource().possibleBiomes()) {
            all++;
            if (biome.value().getMobSettings().getMobs(MobCategory.MONSTER).unwrap().isEmpty()) none.add(biome.unwrapKey().map(k -> k.location().toString()).orElse("?"));
        }
        say("monsters: " + all + " biomes, none come out in " + none);
        for (String tag : List.of("has_town", "has_relay_station", "has_noonday", "closed_ground")) {
            var key = net.minecraft.tags.TagKey.create(Registries.BIOME, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, tag));
            say("  " + tag + ": " + world.getChunkSource().getGenerator().getBiomeSource().possibleBiomes().stream().filter(b -> b.is(key)).count() + " of " + all + " biomes");
        }
    }
}
