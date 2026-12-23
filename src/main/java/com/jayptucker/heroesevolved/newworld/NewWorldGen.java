package com.jayptucker.heroesevolved.newworld;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.town.TownStructure;
import com.mojang.datafixers.util.Pair;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.StructureTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.feature.LakeFeature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;

/**
 * How the new world's ground is made, from {@link NewWorldSettings} (docs/the-new-world.md, "For server owners"): its
 * terrain and biomes, its seed, and the mods and single things its generation leaves out. One place answers "does the new
 * world keep this?" for every hook: the levels' generators ({@code mixin/NewWorldTerrainMixin}), decoration
 * ({@code NewWorldFeaturesMixin}), structures ({@code NewWorldStructuresMixin}, {@code NewWorldStructureMixin}), chest loot
 * ({@code NewWorldLootMixin}) and natural spawns (the events below). The old world is never changed.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class NewWorldGen {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** Mods that can never be left out: the ground itself, and the story that needs the new world. */
    static final Set<String> NEVER = Set.of("minecraft", "heroesevolved");
    /** Spawns that come from the world itself; eggs, commands, breeding and spawners players place are left alone. */
    private static final Set<MobSpawnType> WORLD_SPAWNS = EnumSet.of(MobSpawnType.NATURAL, MobSpawnType.CHUNK_GENERATION,
            MobSpawnType.STRUCTURE, MobSpawnType.PATROL, MobSpawnType.SPAWNER, MobSpawnType.TRIAL_SPAWNER);

    public enum Kind { BIOME, FEATURE, STRUCTURE, MOB, ITEM }

    /**
     * What is left out: whole mods, single ids of each kind, and ids always kept (which win over their mod being left out).
     * Built from the config file once and again whenever it changes.
     */
    public record Rules(Set<String> mods, Set<ResourceLocation> biomes, Set<ResourceLocation> features,
                        Set<ResourceLocation> structures, Set<ResourceLocation> mobs, Set<ResourceLocation> keep, boolean loot) {
        public static final Rules NONE = new Rules(Set.of(), Set.of(), Set.of(), Set.of(), Set.of(), Set.of(), true);

        public Rules {
            mods = mods.stream().map(m -> m.trim().toLowerCase(Locale.ROOT)).filter(m -> !m.isEmpty() && !NEVER.contains(m))
                    .collect(java.util.stream.Collectors.toUnmodifiableSet());
            biomes = Set.copyOf(biomes); features = Set.copyOf(features); structures = Set.copyOf(structures);
            mobs = Set.copyOf(mobs); keep = Set.copyOf(keep);
        }

        public boolean empty() {
            return mods.isEmpty() && biomes.isEmpty() && features.isEmpty() && structures.isEmpty() && mobs.isEmpty();
        }

        private Set<ResourceLocation> single(Kind kind) {
            return switch (kind) {
                case BIOME -> biomes;
                case FEATURE -> features;
                case STRUCTURE -> structures;
                case MOB -> mobs;
                case ITEM -> Set.of();
            };
        }

        /**
         * Whether the new world keeps a thing known by these ids (a placed feature is known by its own id, its configured
         * feature's and its feature type's): kept if any id is always kept; left out if any id is left out by name or its
         * mod is left out; kept otherwise. Null ids (things with no registry name) are skipped.
         */
        public boolean keeps(Kind kind, @Nullable ResourceLocation... ids) {
            for (ResourceLocation id : ids) if (id != null && keep.contains(id)) return true;
            Set<ResourceLocation> named = single(kind);
            for (ResourceLocation id : ids) {
                if (id == null) continue;
                if (named.contains(id) || mods.contains(id.getNamespace())) return false;
            }
            return true;
        }
    }

    private static volatile Rules cached;

    private NewWorldGen() {}

    /** The rules the config file sets now (none while the file isn't loaded yet). */
    public static Rules rules() {
        Rules r = cached;
        if (r != null) return r;
        if (!NewWorldSettings.SPEC.isLoaded()) return Rules.NONE;
        r = new Rules(Set.copyOf(NewWorldSettings.EXCLUDED_MODS.get()), ids(NewWorldSettings.EXCLUDED_BIOMES.get()),
                ids(NewWorldSettings.EXCLUDED_FEATURES.get()), ids(NewWorldSettings.EXCLUDED_STRUCTURES.get()),
                ids(NewWorldSettings.EXCLUDED_MOBS.get()), ids(NewWorldSettings.ALWAYS_KEEP.get()), NewWorldSettings.LOOT.get());
        for (String mod : NewWorldSettings.EXCLUDED_MODS.get())
            if (NEVER.contains(mod.trim().toLowerCase(Locale.ROOT))) LOGGER.warn("{}: {} can't be left out of the new world; ignored", NewWorldSettings.FILE, mod);
        cached = r;
        return r;
    }

    private static Set<ResourceLocation> ids(Collection<? extends String> raw) {
        Set<ResourceLocation> out = new HashSet<>();
        for (String s : raw) {
            ResourceLocation id = ResourceLocation.tryParse(s.trim());
            if (id != null) out.add(id);
        }
        return out;
    }

    /** The file was loaded or changed on disk: build the rules again on their next use. */
    @EventBusSubscriber(modid = HeroesEvolved.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
    public static final class Reload {
        private Reload() {}

        @SubscribeEvent public static void loaded(ModConfigEvent.Loading event) { forget(event); }

        @SubscribeEvent public static void reloaded(ModConfigEvent.Reloading event) { forget(event); }

        private static void forget(ModConfigEvent event) {
            if (event.getConfig().getSpec() == NewWorldSettings.SPEC) { cached = null; seedRaw = null; }
        }
    }

    // ---------------------------------------------------------------- the seed

    private static volatile String seedRaw;
    private static volatile Long seedFixed;

    /** The seed the config file fixes for the new world, or null to make one from the world's seed. */
    @Nullable public static Long fixedSeed() {
        if (!NewWorldSettings.SPEC.isLoaded()) return null;
        String raw = NewWorldSettings.SEED.get().trim();
        if (!raw.equals(seedRaw)) {
            seedFixed = raw.isEmpty() || !NewWorldSettings.isLong(raw) ? null : Long.parseLong(raw);
            seedRaw = raw;
        }
        return seedFixed;
    }

    // ---------------------------------------------------------------- the land: terrain and biomes

    /**
     * The generator a new-world level makes its land with: its data file's own, unless the config file names other terrain
     * or biomes or leaves biomes out. Asked once per level as the server makes it ({@code NewWorldTerrainMixin}).
     */
    public static ChunkGenerator generator(ResourceKey<Level> dimension, ChunkGenerator original, RegistryAccess access) {
        if (!NewWorld.is(dimension) || !(original instanceof NoiseBasedChunkGenerator noise)) return original;
        try {
            return generator(dimension, noise, access, rules(), terrainId(dimension), biomesId(dimension));
        } catch (RuntimeException e) {
            LOGGER.error("{}: couldn't set up the new world's land for {}; it keeps its usual land", NewWorldSettings.FILE, dimension.location(), e);
            return original;
        }
    }

    /** The same, with the rules and ids given (tests). Null ids keep the data file's own. */
    public static ChunkGenerator generator(ResourceKey<Level> dimension, NoiseBasedChunkGenerator original, RegistryAccess access,
                                           Rules rules, @Nullable String terrain, @Nullable String biomes) {
        Holder<NoiseGeneratorSettings> settings = original.generatorSettings();
        if (terrain != null && !original.stable(ResourceKey.create(Registries.NOISE_SETTINGS,
                java.util.Objects.requireNonNullElse(ResourceLocation.tryParse(terrain.trim()), ResourceLocation.withDefaultNamespace("none"))))) {
            ResourceLocation id = ResourceLocation.tryParse(terrain.trim());
            var found = id == null ? java.util.Optional.<Holder.Reference<NoiseGeneratorSettings>>empty()
                    : access.registryOrThrow(Registries.NOISE_SETTINGS).getHolder(ResourceKey.create(Registries.NOISE_SETTINGS, id));
            if (found.isPresent()) settings = found.get();
            else LOGGER.warn("{}: no terrain called {} on this server; {} keeps its usual terrain", NewWorldSettings.FILE, terrain, dimension.location());
        }
        settings = KeptLand.theirs(settings);
        BiomeSource source = original.getBiomeSource();
        ResourceLocation biomesKey = biomes == null ? null : ResourceLocation.tryParse(biomes.trim());
        if (biomes != null && source instanceof MultiNoiseBiomeSource multi && (biomesKey == null
                || !multi.stable(ResourceKey.create(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST, biomesKey)))) {
            ResourceLocation id = biomesKey;
            var found = id == null ? java.util.Optional.<Holder.Reference<MultiNoiseBiomeSourceParameterList>>empty()
                    : access.registryOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                            .getHolder(ResourceKey.create(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST, id));
            if (found.isPresent()) source = MultiNoiseBiomeSource.createFromPreset(found.get());
            else LOGGER.warn("{}: no biome preset called {} on this server; {} keeps its usual biomes", NewWorldSettings.FILE, biomes, dimension.location());
        }
        source = KeptLand.theirs(source);
        if (source instanceof MultiNoiseBiomeSource multi && !rules.empty()) {
            Climate.ParameterList<Holder<Biome>> all = ((com.jayptucker.heroesevolved.mixin.MultiNoiseBiomeSourceAccessor) multi).heroesEvolved$parameters();
            List<Pair<Climate.ParameterPoint, Holder<Biome>>> kept = new ArrayList<>();
            for (Pair<Climate.ParameterPoint, Holder<Biome>> entry : all.values())
                if (rules.keeps(Kind.BIOME, entry.getSecond().unwrapKey().map(ResourceKey::location).orElse(null))) kept.add(entry);
            if (kept.isEmpty()) LOGGER.warn("{}: leaving these biomes out would leave {} none; it keeps them all", NewWorldSettings.FILE, dimension.location());
            else if (kept.size() < all.values().size()) source = MultiNoiseBiomeSource.createFromList(new Climate.ParameterList<>(kept));
        }
        if (settings == original.generatorSettings() && source == original.getBiomeSource()) return original;
        return new NoiseBasedChunkGenerator(source, settings);
    }

    @Nullable private static String terrainId(ResourceKey<Level> dimension) {
        if (!NewWorldSettings.SPEC.isLoaded()) return null;
        if (NewWorld.WORLD.equals(dimension)) return NewWorldSettings.WORLD_TERRAIN.get();
        if (NewWorld.NETHER.equals(dimension)) return NewWorldSettings.NETHER_TERRAIN.get();
        return NewWorldSettings.END_TERRAIN.get();
    }

    @Nullable private static String biomesId(ResourceKey<Level> dimension) {
        if (!NewWorldSettings.SPEC.isLoaded()) return null;
        if (NewWorld.WORLD.equals(dimension)) return NewWorldSettings.WORLD_BIOMES.get();
        if (NewWorld.NETHER.equals(dimension)) return NewWorldSettings.NETHER_BIOMES.get();
        return null;
    }

    // ---------------------------------------------------------------- features, structures, mobs, loot

    /** Whether decorating a new-world chunk places this feature ({@code NewWorldFeaturesMixin}). */
    public static boolean keepsFeature(WorldGenLevel level, PlacedFeature feature) {
        return keepsFeature(rules(), level, feature);
    }

    public static boolean keepsFeature(Rules rules, WorldGenLevel level, PlacedFeature feature) {
        if (rules.empty() || !NewWorld.is(level.getLevel())) return true;
        ResourceLocation placed = level.registryAccess().registryOrThrow(Registries.PLACED_FEATURE).getKey(feature);
        ResourceLocation configured = feature.feature().unwrapKey().map(ResourceKey::location).orElse(null);
        ResourceLocation type = BuiltInRegistries.FEATURE.getKey(feature.feature().value().feature());
        return rules.keeps(Kind.FEATURE, placed, configured, type);
    }

    /** Whether a feature may be placed from {@code corner}, the first block of the chunk being planted: anything but a lake that could reach a town. */
    public static boolean clearOfTowns(WorldGenLevel level, ChunkGenerator generator, PlacedFeature feature, BlockPos corner) {
        return !(feature.feature().value().feature() instanceof LakeFeature) || !NewWorld.is(level.getLevel()) || !TownStructure.lakeReaches(level, generator, corner);
    }

    /**
     * Whether the new world plans this structure set ({@code NewWorldStructuresMixin}): left out if the set is left out by
     * name or mod, or if every structure in it is, by name or for being a village. (One left out of a set that keeps others: {@link #keepsStructure}.)
     */
    public static boolean keepsStructureSet(Rules rules, Registry<StructureSet> sets, StructureSet set) {
        if (!rules.keeps(Kind.STRUCTURE, sets.getKey(set))) return false;
        if (set.structures().isEmpty()) return true;
        for (StructureSet.StructureSelectionEntry entry : set.structures()) if (keepsStructure(rules, entry.structure())) return true;
        return false;
    }

    /** Whether the new world begins this structure where its set plans one ({@code NewWorldStructureMixin}); always, anywhere else. */
    public static boolean keepsStructure(Level level, Holder<Structure> structure) {
        return keepsStructure(rules(), level, structure);
    }

    public static boolean keepsStructure(Rules rules, Level level, Holder<Structure> structure) {
        return !NewWorld.is(level) || keepsStructure(rules, structure);
    }

    private static boolean keepsStructure(Rules rules, Holder<Structure> structure) {
        ResourceLocation id = structure.unwrapKey().map(ResourceKey::location).orElse(null);
        return rules.keeps(Kind.STRUCTURE, id) && (!village(structure) || id != null && rules.keep().contains(id));
    }

    /** What villages call themselves: a mod's may only be on the maps a cartographer sells. */
    private static final List<TagKey<Structure>> VILLAGES = List.of(StructureTags.VILLAGE, StructureTags.ON_PLAINS_VILLAGE_MAPS, StructureTags.ON_DESERT_VILLAGE_MAPS,
            StructureTags.ON_SAVANNA_VILLAGE_MAPS, StructureTags.ON_TAIGA_VILLAGE_MAPS, StructureTags.ON_SNOWY_VILLAGE_MAPS);

    /** Whether this is a village, Minecraft's or a mod's: the new world's people live in its own towns and nowhere else. */
    static boolean village(Holder<Structure> structure) {
        return VILLAGES.stream().anyMatch(structure::is) && !structure.unwrapKey().map(k -> k.location().getNamespace().equals(HeroesEvolved.MOD_ID)).orElse(false);
    }

    public static boolean keepsMob(Rules rules, EntityType<?> type) {
        return rules.keeps(Kind.MOB, BuiltInRegistries.ENTITY_TYPE.getKey(type));
    }

    public static boolean keepsItem(Rules rules, ItemStack stack) {
        return stack.isEmpty() || rules.keeps(Kind.ITEM, BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    /** Takes the left-out mods' items out of loot generated in the new world ({@code NewWorldLootMixin}). */
    public static void filterLoot(@Nullable ServerLevel level, List<ItemStack> loot) {
        filterLoot(rules(), level, loot);
    }

    public static void filterLoot(Rules rules, @Nullable ServerLevel level, List<ItemStack> loot) {
        if (level == null || !rules.loot() || rules.mods().isEmpty() || !NewWorld.is(level)) return;
        loot.removeIf(stack -> !keepsItem(rules, stack));
    }

    /** Natural spawning in the new world never picks a left-out mob, so the others take its share. */
    @SubscribeEvent public static void potentialSpawns(LevelEvent.PotentialSpawns event) {
        if (!(event.getLevel() instanceof Level level)) return;
        for (MobSpawnSettings.SpawnerData data : leftOut(rules(), level, event.getSpawnerDataList())) event.removeSpawnerData(data);
    }

    /** Which of these possible spawns the new world leaves out (none anywhere else). */
    public static List<MobSpawnSettings.SpawnerData> leftOut(Rules rules, Level level, List<MobSpawnSettings.SpawnerData> spawns) {
        if (rules.empty() || !NewWorld.is(level)) return List.of();
        return spawns.stream().filter(data -> !keepsMob(rules, data.type)).toList();
    }

    /** Chunk generation's first animals, structures' and spawners' mobs: a left-out mob is refused where it would stand. */
    @SubscribeEvent public static void spawnCheck(MobSpawnEvent.PositionCheck event) {
        if (refuses(rules(), event.getLevel().getLevel(), event.getEntity().getType(), event.getSpawnType()))
            event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
    }

    /** Whether a spawn of this kind is refused here: only the world's own spawns of a left-out mob in the new world. */
    public static boolean refuses(Rules rules, Level level, EntityType<?> type, MobSpawnType spawn) {
        return !rules.empty() && WORLD_SPAWNS.contains(spawn) && NewWorld.is(level) && !keepsMob(rules, type);
    }

    // ---------------------------------------------------------------- the console

    /** What the file is doing, for {@code /heroesevolved newworld generation}: terrain, seed, and each mod left out. */
    public static List<String> status(MinecraftServer server) {
        List<String> out = new ArrayList<>();
        RegistryAccess access = server.registryAccess();
        for (ServerLevel level : List.of(NewWorld.WORLD, NewWorld.NETHER, NewWorld.END).stream().map(server::getLevel)
                .filter(java.util.Objects::nonNull).toList()) {
            var gen = level.getChunkSource().getGenerator();
            String terrain = gen instanceof NoiseBasedChunkGenerator n ? KeptLand.named(n.generatorSettings())
                    : gen.getClass().getSimpleName();
            out.add(level.dimension().location() + ": terrain " + terrain + ", " + gen.getBiomeSource().possibleBiomes().size() + " biomes");
        }
        if (out.isEmpty()) out.add("This server has no new world (heroesevolved:new_world is missing from its data).");
        String old = KeptLand.status();
        if (old != null) out.add(old);
        Long fixed = fixedSeed();
        out.add(fixed != null ? "Seed: " + fixed + " (set in " + NewWorldSettings.FILE + ")" : "Seed: made from the world's own seed");
        Rules rules = rules();
        if (rules.empty()) {
            out.add("Nothing is left out of the new world's generation (" + NewWorldSettings.FILE + ", [exclusions]).");
        } else {
            for (String mod : rules.mods().stream().sorted().toList()) out.add("Left out: " + mod + " " + modCounts(access, mod));
            single(out, "biomes", rules.biomes(), access.registryOrThrow(Registries.BIOME).keySet());
            Set<ResourceLocation> featureIds = new HashSet<>(access.registryOrThrow(Registries.PLACED_FEATURE).keySet());
            featureIds.addAll(access.registryOrThrow(Registries.CONFIGURED_FEATURE).keySet());
            featureIds.addAll(BuiltInRegistries.FEATURE.keySet());
            single(out, "features", rules.features(), featureIds);
            Set<ResourceLocation> structureIds = new HashSet<>(access.registryOrThrow(Registries.STRUCTURE_SET).keySet());
            structureIds.addAll(access.registryOrThrow(Registries.STRUCTURE).keySet());
            single(out, "structures", rules.structures(), structureIds);
            single(out, "mobs", rules.mobs(), BuiltInRegistries.ENTITY_TYPE.keySet());
            if (!rules.keep().isEmpty()) out.add("Always kept: " + rules.keep().stream().map(ResourceLocation::toString).sorted().toList());
            out.add(rules.loot() ? "Their items are taken out of loot made in the new world." : "Loot is left as it is.");
        }
        out.add("Terrain and structure changes apply after a restart, to ground not yet generated.");
        return out;
    }

    /** One line saying whether the console has anything left out, for the "New world" row's status. */
    public static String summary() {
        Rules rules = rules();
        if (rules.empty()) return "its generation leaves nothing out";
        int singles = rules.biomes().size() + rules.features().size() + rules.structures().size() + rules.mobs().size();
        return "its generation leaves out " + rules.mods().size() + (rules.mods().size() == 1 ? " mod" : " mods")
                + (singles > 0 ? " and " + singles + " single " + (singles == 1 ? "thing" : "things") : "");
    }

    private static String modCounts(RegistryAccess access, String mod) {
        if (!ModList.get().isLoaded(mod)) return "(not installed: check the id)";
        long features = count(access.registryOrThrow(Registries.PLACED_FEATURE).keySet().stream(), mod);
        long structures = count(access.registryOrThrow(Registries.STRUCTURE_SET).keySet().stream(), mod);
        long biomes = count(access.registryOrThrow(Registries.BIOME).keySet().stream(), mod);
        long mobs = count(BuiltInRegistries.ENTITY_TYPE.keySet().stream(), mod);
        long items = count(BuiltInRegistries.ITEM.keySet().stream(), mod);
        return "(" + features + " features, " + structures + " structure sets, " + biomes + " biomes, " + mobs + " mobs, " + items + " items)";
    }

    private static long count(Stream<ResourceLocation> ids, String mod) {
        return ids.filter(id -> id.getNamespace().equals(mod)).count();
    }

    private static void single(List<String> out, String what, Set<ResourceLocation> ids, Set<ResourceLocation> known) {
        if (ids.isEmpty()) return;
        List<String> named = ids.stream().sorted().map(id -> known.contains(id) ? id.toString() : id + " (unknown: check the id)").toList();
        out.add("Single " + what + " left out: " + String.join(", ", named));
    }
}
