package com.jayptucker.heroesevolved.newworld;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.placement.OrePlacements;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Set;

/**
 * The land the old world keeps when a terrain mod changes it ({@link KeptLand}): Minecraft's own, to the block. No terrain mod
 * is here, so the server's own land is what it must come out as; {@code tools/land-check.init.gradle} compares it with one in.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class KeptLandGameTests {
    private KeptLandGameTests() {}

    private static KeptLand kept(GameTestHelper h) {
        ResourceLocation plains = Biomes.PLAINS.location(), diamond = OrePlacements.ORE_DIAMOND.location();
        return new KeptLand(h.getLevel().registryAccess(), Set.of("examplemod"), Set.of(plains), Set.of(diamond), Set.of());
    }

    /** Its hills, seas and biomes are the ones the same seed always had. */
    @GameTest(template = "rewind_empty", batch = "kept_land", timeoutTicks = 200)
    public static void theOldWorldsHillsAndBiomesAreMinecraftsOwn(GameTestHelper h) {
        var access = h.getLevel().registryAccess();
        KeptLand land = kept(h);
        HolderGetter<NormalNoise.NoiseParameters> server = access.lookupOrThrow(Registries.NOISE);
        Holder<NoiseGeneratorSettings> usual = access.registryOrThrow(Registries.NOISE_SETTINGS).getHolderOrThrow(NoiseGeneratorSettings.OVERWORLD);
        var usualBiomes = access.registryOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST).getHolderOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD);
        long seed = 4611;
        RandomState was = RandomState.create(usual.value(), server, seed), is = RandomState.create(land.settings, land.noises(server), seed);
        var before = new NoiseBasedChunkGenerator(MultiNoiseBiomeSource.createFromPreset(usualBiomes), usual);
        var after = new NoiseBasedChunkGenerator(MultiNoiseBiomeSource.createFromPreset(Holder.direct(land.biomes)), Holder.direct(land.settings));
        LevelHeightAccessor heights = LevelHeightAccessor.create(-64, 384);
        for (int i = 0; i < 40; i++) {
            BlockPos at = new BlockPos(i * 517 - 9000, 64, i * i * 23 - 7000);
            int a = before.getBaseHeight(at.getX(), at.getZ(), Heightmap.Types.OCEAN_FLOOR_WG, heights, was), b = after.getBaseHeight(at.getX(), at.getZ(), Heightmap.Types.OCEAN_FLOOR_WG, heights, is);
            h.assertTrue(a == b, "the ground at " + at.toShortString() + " is at " + b + ", not " + a);
            Holder<Biome> x = before.getBiomeSource().getNoiseBiome(at.getX() >> 2, 16, at.getZ() >> 2, was.sampler()), y = after.getBiomeSource().getNoiseBiome(at.getX() >> 2, 16, at.getZ() >> 2, is.sampler());
            h.assertTrue(x.is(y.unwrapKey().orElseThrow()), "the biome at " + at.toShortString() + " is " + y + ", not " + x);
        }
        h.succeed();
    }

    /** Minecraft's own list where the terrain mod wrote over it, with what other mods add or take out; everyone else's as it is. */
    @GameTest(template = "rewind_empty", batch = "kept_land", timeoutTicks = 200)
    public static void whatGrowsThereIsMinecraftsAndEveryOtherMods(GameTestHelper h) {
        KeptLand land = kept(h);
        var biomes = h.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        for (var key : List.of(Biomes.PLAINS, Biomes.FOREST, Biomes.DESERT, Biomes.OCEAN)) {
            Holder<Biome> biome = biomes.getHolderOrThrow(key);
            var now = biome.value().getGenerationSettings().features();
            var mine = land.grows(biome).features();
            h.assertTrue(now.size() == mine.size(), key.location() + " grows things in " + mine.size() + " steps, not " + now.size());
            for (int step = 0; step < now.size(); step++) {
                List<String> a = names(now.get(step)), b = names(mine.get(step));
                h.assertTrue(a.equals(b), key.location() + " step " + step + " grows " + b + ", not " + a);
            }
            for (var step : mine) for (Holder<PlacedFeature> f : step) h.assertTrue(land.grows(biome).hasFeature(f.value()), "a feature there would refuse to grow: " + f);
        }
        // The one feature it was told was written over is Minecraft's, not the server's, in every biome.
        var servers = h.getLevel().registryAccess().registryOrThrow(Registries.PLACED_FEATURE).getOrThrow(OrePlacements.ORE_DIAMOND);
        for (var step : land.grows(biomes.getHolderOrThrow(Biomes.FOREST)).features()) for (Holder<PlacedFeature> f : step)
            h.assertFalse(f.value() == servers, "the old world still has the changed ore");
        h.succeed();
    }

    private static List<String> names(Iterable<Holder<PlacedFeature>> step) {
        List<String> out = new java.util.ArrayList<>();
        for (Holder<PlacedFeature> f : step) out.add(f.unwrapKey().map(k -> k.location().toString()).orElse("?"));
        return out;
    }

    /** With no terrain mod there is nothing to keep: no level is touched, and the console says nothing of it. */
    @GameTest(template = "rewind_empty", batch = "kept_land", timeoutTicks = 40)
    public static void withoutATerrainModNothingChanges(GameTestHelper h) {
        var generator = h.getLevel().getServer().overworld().getChunkSource().getGenerator();
        h.assertTrue(KeptLand.generator(Level.OVERWORLD, generator) == generator, "the old world's generator was swapped");
        h.assertFalse(KeptLand.leavesOut(h.getLevel(), ResourceLocation.parse("examplemod:huts")), "the old world leaves out a mod's structures");
        h.assertTrue(KeptLand.status() == null, "the console speaks of a terrain mod: " + KeptLand.status());
        h.assertFalse(NewWorldSettings.keepOldLand(), "keepOldLand is on by itself");
        h.succeed();
    }
}
