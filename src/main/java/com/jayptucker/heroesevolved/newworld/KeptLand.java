package com.jayptucker.heroesevolved.newworld;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.mixin.ChunkGeneratorLandAccessor;
import com.jayptucker.heroesevolved.mixin.HolderReferenceInvoker;
import com.mojang.logging.LogUtils;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.FeatureSorter;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.carver.ConfiguredWorldCarver;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.Lazy;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Keeps the old world's land as Minecraft makes it when a terrain mod changes the Overworld, so only the new world gets the
 * mod's land (docs/the-new-world.md, "For server owners"). A terrain mod such as Terralith writes its land over Minecraft's
 * own under the same names, which would leave cliffs in an old world where explored ground meets new. With
 * {@code keepOldLand} on in the config file, as the server starts:
 * <ul>
 * <li>the names ({@code minecraft:overworld}'s terrain and its biome preset) go back to Minecraft's own, before any other
 * mod adds its biomes to the old world, so those still arrive;</li>
 * <li>the mod's versions are kept aside for the new world ({@link NewWorldGen#generator});</li>
 * <li>Minecraft's own biomes grow their own trees and ores there again, with whatever other mods add to them;</li>
 * <li>the mod's structures aren't planned there.</li>
 * </ul>
 * Nothing about it is written to the save, so turning it off again only changes ground not yet generated.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class KeptLand {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final ResourceKey<MultiNoiseBiomeSourceParameterList> PRESET = MultiNoiseBiomeSourceParameterLists.OVERWORLD;

    /** The land kept for the old world, or null when nothing changed it or the file doesn't ask for it. */
    @Nullable private static volatile KeptLand current;
    /** Who changed the Overworld's land, whether or not it is kept from the old world; empty for nobody. */
    private static volatile String changer = "";

    private final RegistryAccess access;
    private final HolderLookup.Provider vanilla;
    final NoiseGeneratorSettings settings;
    final MultiNoiseBiomeSourceParameterList biomes;
    /** The terrain mod's own land, for the new world. */
    private final NoiseGeneratorSettings theirSettings;
    private final MultiNoiseBiomeSourceParameterList theirBiomes;
    /** The names only the terrain mod uses, and which of Minecraft's biomes, features and carvers it wrote over. */
    private final Set<String> theirs;
    private final Set<ResourceLocation> biomesOver, featuresOver, carversOver;
    private final Map<ResourceKey<Biome>, BiomeGenerationSettings> grows = new ConcurrentHashMap<>();

    public KeptLand(RegistryAccess access, Set<String> theirs, Set<ResourceLocation> biomesOver, Set<ResourceLocation> featuresOver, Set<ResourceLocation> carversOver) {
        this.access = access;
        vanilla = VanillaRegistries.createLookup();
        settings = vanilla.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(NoiseGeneratorSettings.OVERWORLD).value();
        biomes = new MultiNoiseBiomeSourceParameterList(MultiNoiseBiomeSourceParameterList.Preset.OVERWORLD, access.lookupOrThrow(Registries.BIOME));
        theirSettings = access.registryOrThrow(Registries.NOISE_SETTINGS).getOrThrow(NoiseGeneratorSettings.OVERWORLD);
        theirBiomes = access.registryOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST).getOrThrow(PRESET);
        this.theirs = Set.copyOf(theirs);
        this.biomesOver = Set.copyOf(biomesOver);
        this.featuresOver = Set.copyOf(featuresOver);
        this.carversOver = Set.copyOf(carversOver);
    }

    // ---------------------------------------------------------------- as the server starts

    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void starting(ServerAboutToStartEvent event) {
        current = null;
        changer = "";
        MinecraftServer server = event.getServer();
        try {
            ResourceManager data = server.getResourceManager();
            String pack = over(data, "worldgen/noise_settings/overworld.json");
            if (pack == null) return;
            changer = pack.substring(pack.indexOf('/') + 1);
            if (!NewWorldSettings.keepOldLand()) return;
            KeptLand land = new KeptLand(server.registryAccess(), namespaces(data, pack), over(data, "worldgen/biome", pack),
                    over(data, "worldgen/placed_feature", pack, "worldgen/configured_feature"), over(data, "worldgen/configured_carver", pack));
            land.settle(server.registryAccess());
            current = land;
            LOGGER.info("The old world keeps Minecraft's own land; only the new world gets {}'s ({})", changer, NewWorldSettings.FILE);
        } catch (RuntimeException e) {
            LOGGER.error("{}: couldn't keep the old world's land from {}; it gets that land too", NewWorldSettings.FILE, changer, e);
        }
    }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) {
        current = null;
        changer = "";
    }

    /** Gives Minecraft's own names back to Minecraft's own land, and the old world its own list of biomes. */
    private void settle(RegistryAccess access) {
        LevelStem stem = access.registryOrThrow(Registries.LEVEL_STEM).get(LevelStem.OVERWORLD);
        if (stem == null || !(stem.generator() instanceof NoiseBasedChunkGenerator noise) || !noise.stable(NoiseGeneratorSettings.OVERWORLD))
            throw new IllegalStateException("the old world isn't made from minecraft:overworld");
        var preset = access.registryOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST).getHolderOrThrow(PRESET);
        bind(access.registryOrThrow(Registries.NOISE_SETTINGS).getHolderOrThrow(NoiseGeneratorSettings.OVERWORLD), settings);
        bind(preset, biomes);
        // (by its name, as Minecraft's own data has it, so that is all the save says)
        ((ChunkGeneratorLandAccessor) noise).heroesEvolved$setBiomeSource(MultiNoiseBiomeSource.createFromPreset(preset));
    }

    @SuppressWarnings("unchecked")
    private static <T> void bind(Holder.Reference<T> holder, T value) { ((HolderReferenceInvoker<T>) holder).heroesEvolved$bindValue(value); }

    // ---------------------------------------------------------------- who wrote over what

    /** The pack whose version of one of Minecraft's own data files counts, or null when it is Minecraft's. */
    @Nullable private static String over(ResourceManager data, String path) {
        String pack = data.getResource(ResourceLocation.withDefaultNamespace(path)).map(Resource::sourcePackId).orElse("vanilla");
        return pack.equals("vanilla") ? null : pack;
    }

    /** The ids of Minecraft's own things of these kinds that {@code pack} wrote over. */
    private static Set<ResourceLocation> over(ResourceManager data, String kind, String pack, String... more) {
        Set<ResourceLocation> out = new HashSet<>();
        List<String> kinds = new ArrayList<>(List.of(more));
        kinds.add(kind);
        for (String k : kinds)
            data.listResources(k, id -> id.getNamespace().equals("minecraft") && id.getPath().endsWith(".json")).forEach((id, file) -> {
                if (file.sourcePackId().equals(pack)) out.add(id.withPath(id.getPath().substring(k.length() + 1, id.getPath().length() - 5)));
            });
        return out;
    }

    /** The names {@code pack} puts its own biomes and structures under. */
    private static Set<String> namespaces(ResourceManager data, String pack) {
        Set<String> out = new HashSet<>();
        for (String kind : List.of("worldgen/biome", "worldgen/structure_set"))
            data.listResources(kind, id -> id.getPath().endsWith(".json")).forEach((id, file) -> { if (file.sourcePackId().equals(pack)) out.add(id.getNamespace()); });
        out.removeAll(NewWorldGen.NEVER);
        return out;
    }

    // ---------------------------------------------------------------- the old world

    /** The generator the old world's level makes its land with: {@code original}, unless its land is being kept. Asked once, as the level is made. */
    public static ChunkGenerator generator(ResourceKey<Level> dimension, ChunkGenerator original) {
        KeptLand land = current;
        return land == null || !Level.OVERWORLD.equals(dimension) || !(original instanceof NoiseBasedChunkGenerator noise) ? original : land.generator(noise);
    }

    /** The same land and biomes, with Minecraft's biomes growing what they always did. */
    public ChunkGenerator generator(NoiseBasedChunkGenerator original) {
        BiomeSource source = original.getBiomeSource();
        NoiseBasedChunkGenerator out = new NoiseBasedChunkGenerator(source, original.generatorSettings());
        ChunkGeneratorLandAccessor to = (ChunkGeneratorLandAccessor) (Object) out;
        to.heroesEvolved$setGenerationSettings(this::grows);
        to.heroesEvolved$setFeaturesPerStep(Lazy.of(() -> FeatureSorter.buildFeaturesPerStep(List.copyOf(source.possibleBiomes()), biome -> grows(biome).features(), true)));
        return out;
    }

    /** What grows and is dug in {@code biome} in the old world. */
    public BiomeGenerationSettings grows(Holder<Biome> biome) {
        ResourceKey<Biome> key = biome.unwrapKey().orElse(null);
        if (key == null || !biomesOver.contains(key.location()) && featuresOver.isEmpty() && carversOver.isEmpty()) return biome.value().getGenerationSettings();
        return grows.computeIfAbsent(key, k -> grown(k, biome.value()));
    }

    private BiomeGenerationSettings grown(ResourceKey<Biome> key, Biome biome) {
        BiomeGenerationSettings now = biome.getGenerationSettings(), theirs = biome.modifiableBiomeInfo().getOriginalBiomeInfo().generationSettings();
        // A biome the terrain mod left alone keeps its list; one it wrote over starts from Minecraft's own again.
        BiomeGenerationSettings mine = biomesOver.contains(key.location())
                ? vanilla.lookupOrThrow(Registries.BIOME).get(key).map(b -> b.value().getGenerationSettings()).orElse(now) : theirs;
        BiomeGenerationSettings.PlainBuilder out = new BiomeGenerationSettings.PlainBuilder();
        for (GenerationStep.Carving when : GenerationStep.Carving.values()) {
            for (Holder<ConfiguredWorldCarver<?>> carver : mine.getCarvers(when)) out.addCarver(when, own(Registries.CONFIGURED_CARVER, carver, carversOver));
            for (Holder<ConfiguredWorldCarver<?>> carver : now.getCarvers(when)) if (!has(theirs.getCarvers(when), carver)) out.addCarver(when, own(Registries.CONFIGURED_CARVER, carver, carversOver));
        }
        int steps = Math.max(mine.features().size(), now.features().size());
        for (int step = 0; step < steps; step++) {
            Iterable<Holder<PlacedFeature>> own = step(mine, step), modified = step(now, step), before = step(theirs, step);
            // Minecraft's own, less any another mod took out, then whatever other mods added.
            for (Holder<PlacedFeature> f : own) if (!has(before, f) || has(modified, f)) out.addFeature(step, own(Registries.PLACED_FEATURE, f, featuresOver));
            // (Minecraft's version of those too: two of one name in a step would shift everything after them.)
            for (Holder<PlacedFeature> f : modified) if (!has(before, f)) out.addFeature(step, own(Registries.PLACED_FEATURE, f, featuresOver));
        }
        return out.build();
    }

    private static Iterable<Holder<PlacedFeature>> step(BiomeGenerationSettings from, int step) {
        return step < from.features().size() ? from.features().get(step) : HolderSet.direct();
    }

    private static <T> boolean has(Iterable<Holder<T>> all, Holder<T> one) {
        Optional<ResourceKey<T>> key = one.unwrapKey();
        for (Holder<T> h : all) if (key.isPresent() ? h.is(key.get()) : h.value() == one.value()) return true;
        return false;
    }

    /** One of Minecraft's own things: Minecraft's version of it where the terrain mod wrote over it, else the server's. */
    private <T> Holder<T> own(ResourceKey<Registry<T>> registry, Holder<T> holder, Set<ResourceLocation> over) {
        ResourceKey<T> key = holder.unwrapKey().orElse(null);
        if (key == null) return holder;
        return over.contains(key.location()) ? vanilla.lookupOrThrow(registry).get(key).map(h -> (Holder<T>) h).orElse(holder)
                : access.registryOrThrow(registry).getHolder(key).map(h -> (Holder<T>) h).orElse(holder);
    }

    /** The noises the ground made from {@code settings} is shaped by: Minecraft's own for the land being kept, the server's for any other. */
    public static HolderGetter<NormalNoise.NoiseParameters> noises(NoiseGeneratorSettings settings, HolderGetter<NormalNoise.NoiseParameters> server) {
        KeptLand land = current;
        return land == null || settings != land.settings ? server : land.noises(server);
    }

    /** Minecraft's own noises, and the server's for every name Minecraft doesn't have (another mod's ground may ask for its own). */
    public HolderGetter<NormalNoise.NoiseParameters> noises(HolderGetter<NormalNoise.NoiseParameters> server) {
        HolderGetter<NormalNoise.NoiseParameters> own = vanilla.lookupOrThrow(Registries.NOISE);
        return new HolderGetter<>() {
            @Override public Optional<Holder.Reference<NormalNoise.NoiseParameters>> get(ResourceKey<NormalNoise.NoiseParameters> key) {
                return own.get(key).or(() -> server.get(key));
            }

            @Override public Optional<HolderSet.Named<NormalNoise.NoiseParameters>> get(TagKey<NormalNoise.NoiseParameters> tag) { return server.get(tag); }
        };
    }

    /** Whether the old world plans none of this set's structures: it is the terrain mod's own. */
    public static boolean leavesOut(Level level, @Nullable ResourceLocation structureSet) {
        KeptLand land = current;
        return land != null && structureSet != null && Level.OVERWORLD.equals(level.dimension()) && land.theirs.contains(structureSet.getNamespace());
    }

    // ---------------------------------------------------------------- the new world

    /** The land a new-world level is made from: {@code settings}, or the terrain mod's where that name is Minecraft's again. */
    static Holder<NoiseGeneratorSettings> theirs(Holder<NoiseGeneratorSettings> settings) {
        KeptLand land = current;
        return land != null && settings.value() == land.settings ? Holder.direct(land.theirSettings) : settings;
    }

    /** The same for its biomes. */
    static BiomeSource theirs(BiomeSource source) {
        KeptLand land = current;
        return land != null && source instanceof MultiNoiseBiomeSource multi && multi.stable(PRESET) ? MultiNoiseBiomeSource.createFromPreset(Holder.direct(land.theirBiomes)) : source;
    }

    // ---------------------------------------------------------------- the console

    /** What a level's terrain is called on the console: its name, and whose it is. */
    static String named(Holder<NoiseGeneratorSettings> settings) {
        KeptLand land = current;
        if (land != null && settings.value() == land.theirSettings) return NoiseGeneratorSettings.OVERWORLD.location() + " (" + changer + "'s)";
        return settings.unwrapKey().map(k -> k.location().toString()).orElse("its own");
    }

    /** One line about the old world's land, or null when no mod changes it. */
    @Nullable static String status() {
        if (changer.isEmpty()) return null;
        return current != null ? "The old world keeps Minecraft's own land; only the new world has " + changer + "'s (keepOldLand is on)."
                : "The old world's new ground is " + changer + "'s too (keepOldLand is off).";
    }
}
