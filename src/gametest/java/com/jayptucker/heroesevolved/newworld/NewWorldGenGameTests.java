package com.jayptucker.heroesevolved.newworld;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.placement.OrePlacements;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.structure.BuiltinStructureSets;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * The new world's config file (docs/the-new-world.md, "For server owners"; {@link NewWorldGen}): its terrain and biomes,
 * and the mods and single things its generation leaves out, in the new world only. Each test builds its own rules, so
 * nothing here changes the shared file or another test's world.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class NewWorldGenGameTests {
    private NewWorldGenGameTests() {}

    private static ResourceLocation id(String s) { return ResourceLocation.parse(s); }

    private static NewWorldGen.Rules rules(Set<String> mods, Set<String> biomes, Set<String> features, Set<String> structures,
                                           Set<String> mobs, Set<String> keep) {
        return new NewWorldGen.Rules(mods, ids(biomes), ids(features), ids(structures), ids(mobs), ids(keep), true);
    }

    private static Set<ResourceLocation> ids(Set<String> raw) {
        return raw.stream().map(NewWorldGenGameTests::id).collect(java.util.stream.Collectors.toSet());
    }

    private static ServerLevel world(GameTestHelper h) {
        ServerLevel world = NewWorld.world(h.getLevel().getServer());
        if (world == null) throw new IllegalStateException("the game-test server has no new world");
        return world;
    }

    @GameTest(template = "rewind_empty", batch = "newworld_gen", timeoutTicks = 40)
    public static void aModIsLeftOutButWhatIsAlwaysKeptStays(GameTestHelper h) {
        var r = rules(Set.of("examplemod", "Minecraft", "heroesevolved"), Set.of(), Set.of("minecraft:ore_diamond"), Set.of(), Set.of(),
                Set.of("examplemod:keep_me"));
        h.assertTrue(r.mods().equals(Set.of("examplemod")), "minecraft and heroesevolved can never be left out: " + r.mods());
        h.assertFalse(r.keeps(NewWorldGen.Kind.FEATURE, id("examplemod:ore_thing")), "a left-out mod's feature is kept");
        h.assertTrue(r.keeps(NewWorldGen.Kind.FEATURE, id("examplemod:keep_me")), "an always-kept id is left out");
        h.assertFalse(r.keeps(NewWorldGen.Kind.FEATURE, id("minecraft:ore_diamond")), "a single left-out feature is kept");
        h.assertTrue(r.keeps(NewWorldGen.Kind.BIOME, id("minecraft:ore_diamond")), "a feature's id leaves out a biome of the same name");
        h.assertTrue(r.keeps(NewWorldGen.Kind.FEATURE, id("minecraft:ore_iron"), null), "vanilla's iron is left out");
        h.assertTrue(NewWorldGen.Rules.NONE.empty(), "no rules should leave nothing out");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "newworld_gen", timeoutTicks = 40)
    public static void featuresAreLeftOutOfTheNewWorldOnly(GameTestHelper h) {
        var r = rules(Set.of(), Set.of(), Set.of("minecraft:ore_diamond"), Set.of(), Set.of(), Set.of());
        var diamonds = h.getLevel().registryAccess().registryOrThrow(Registries.PLACED_FEATURE).getOrThrow(OrePlacements.ORE_DIAMOND);
        var iron = h.getLevel().registryAccess().registryOrThrow(Registries.PLACED_FEATURE).getOrThrow(OrePlacements.ORE_IRON_MIDDLE);
        h.assertFalse(NewWorldGen.keepsFeature(r, world(h), diamonds), "the new world placed a left-out feature");
        h.assertTrue(NewWorldGen.keepsFeature(r, world(h), iron), "the new world left out a feature nobody named");
        h.assertTrue(NewWorldGen.keepsFeature(r, h.getLevel(), diamonds), "the old world lost a feature only the new world leaves out");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "newworld_gen", timeoutTicks = 40)
    public static void structureSetsAreLeftOutBySetOrByStructure(GameTestHelper h) {
        var sets = h.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE_SET);
        var outposts = sets.getOrThrow(BuiltinStructureSets.PILLAGER_OUTPOSTS);
        var ships = sets.getOrThrow(BuiltinStructureSets.SHIPWRECKS);
        var bySet = rules(Set.of(), Set.of(), Set.of(), Set.of("minecraft:pillager_outposts"), Set.of(), Set.of());
        var byStructure = rules(Set.of(), Set.of(), Set.of(), Set.of("minecraft:pillager_outpost"), Set.of(), Set.of());
        var oneShip = rules(Set.of(), Set.of(), Set.of(), Set.of("minecraft:shipwreck"), Set.of(), Set.of());
        h.assertFalse(NewWorldGen.keepsStructureSet(bySet, sets, outposts), "a set left out by its id is planned");
        h.assertFalse(NewWorldGen.keepsStructureSet(byStructure, sets, outposts), "a set whose only structure is left out is planned");
        h.assertTrue(NewWorldGen.keepsStructureSet(oneShip, sets, ships), "a set lost everything for one of its structures");
        h.assertTrue(NewWorldGen.keepsStructureSet(bySet, sets, ships), "a set nobody named is left out");
        h.succeed();
    }

    /** Whoever's they are, villages stand in the old world only: the new world's people live in its towns. */
    @GameTest(template = "rewind_empty", batch = "newworld_gen", timeoutTicks = 40)
    public static void noVillageOfAnyModStandsInTheNewWorld(GameTestHelper h) {
        var structures = h.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE);
        var sets = h.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE_SET);
        var village = structures.getHolderOrThrow(net.minecraft.world.level.levelgen.structure.BuiltinStructures.VILLAGE_PLAINS);
        var town = structures.getHolderOrThrow(net.minecraft.resources.ResourceKey.create(Registries.STRUCTURE, id("heroesevolved:town")));
        var none = NewWorldGen.Rules.NONE;
        h.assertFalse(NewWorldGen.keepsStructure(none, world(h), village), "a village can begin in the new world");
        h.assertTrue(NewWorldGen.keepsStructure(none, h.getLevel(), village), "the old world lost its villages");
        h.assertTrue(NewWorldGen.keepsStructure(none, world(h), town), "the new world's towns count as villages");
        h.assertFalse(NewWorldGen.keepsStructureSet(none, sets, sets.getOrThrow(BuiltinStructureSets.VILLAGES)), "the new world plans villages");
        h.assertTrue(NewWorldGen.keepsStructureSet(none, sets, sets.getOrThrow(BuiltinStructureSets.PILLAGER_OUTPOSTS)), "outposts went with the villages");
        var asked = rules(Set.of(), Set.of(), Set.of(), Set.of(), Set.of(), Set.of("minecraft:village_plains"));
        h.assertTrue(NewWorldGen.keepsStructure(asked, world(h), village), "alwaysKeep doesn't bring a village back");
        h.succeed();
    }

    /** One structure left out of a set that keeps others: never begun, and the others stand in its places. */
    @GameTest(template = "rewind_empty", batch = "newworld_gen_single", timeoutTicks = 400)
    public static void oneStructureIsLeftOutOfItsSet(GameTestHelper h) throws ReflectiveOperationException {
        var structures = h.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE);
        var fortress = structures.getHolderOrThrow(net.minecraft.world.level.levelgen.structure.BuiltinStructures.FORTRESS);
        var bastion = structures.getHolderOrThrow(net.minecraft.world.level.levelgen.structure.BuiltinStructures.BASTION_REMNANT);
        ServerLevel nether = h.getLevel().getServer().getLevel(NewWorld.NETHER);
        var r = rules(Set.of(), Set.of(), Set.of(), Set.of("minecraft:fortress"), Set.of(), Set.of());
        // The rules the config file gives, for this test only.
        var file = NewWorldGen.class.getDeclaredField("cached");
        file.setAccessible(true);
        Object was = file.get(null);
        int fortresses = 0, bastions = 0;
        try {
            file.set(null, r);
            var state = nether.getChunkSource().getGeneratorState();
            var spread = (net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement) h.getLevel().registryAccess()
                    .registryOrThrow(Registries.STRUCTURE_SET).getOrThrow(BuiltinStructureSets.NETHER_COMPLEXES).placement();
            for (int i = 0; i < 24; i++) {
                var at = spread.getPotentialStructureChunk(state.getLevelSeed(), (40 + i % 6) * spread.spacing(), (40 + i / 6) * spread.spacing());
                var chunk = nether.getChunk(at.x, at.z, net.minecraft.world.level.chunk.status.ChunkStatus.STRUCTURE_STARTS, true);
                // The test server plans no structures by itself (its world options say so): as ChunkStatusTasks would.
                nether.getChunkSource().getGenerator().createStructures(nether.registryAccess(), state, nether.structureManager(), chunk, nether.getServer().getStructureManager());
                var f = chunk.getStartForStructure(fortress.value());
                var b = chunk.getStartForStructure(bastion.value());
                if (f != null && f.isValid()) fortresses++;
                if (b != null && b.isValid()) bastions++;
            }
        } finally {
            file.set(null, was);
        }
        h.assertTrue(fortresses == 0 && bastions > 0, "Of 24 places, " + fortresses + " fortresses (left out) and " + bastions + " bastions (kept)");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "newworld_gen", timeoutTicks = 40)
    public static void terrainAndBiomesFollowTheFile(GameTestHelper h) {
        var access = h.getLevel().registryAccess();
        Holder<NoiseGeneratorSettings> overworld = access.registryOrThrow(Registries.NOISE_SETTINGS).getHolderOrThrow(NoiseGeneratorSettings.OVERWORLD);
        var preset = access.registryOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST).getHolderOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD);
        var usual = new NoiseBasedChunkGenerator(MultiNoiseBiomeSource.createFromPreset(preset), overworld);

        var same = NewWorldGen.generator(NewWorld.WORLD, usual, access, NewWorldGen.Rules.NONE, "minecraft:overworld", "minecraft:overworld");
        h.assertTrue(same == usual, "the usual terrain and biomes rebuilt the generator");

        var amplified = NewWorldGen.generator(NewWorld.WORLD, usual, access, NewWorldGen.Rules.NONE, "minecraft:amplified", "minecraft:overworld");
        h.assertTrue(amplified instanceof NoiseBasedChunkGenerator n && n.stable(NoiseGeneratorSettings.AMPLIFIED), "amplified terrain wasn't used");

        var unknown = NewWorldGen.generator(NewWorld.WORLD, usual, access, NewWorldGen.Rules.NONE, "nope:no_such_terrain", "nope:no_such_biomes");
        h.assertTrue(unknown == usual, "an unknown id didn't fall back to the usual land");

        var noPlains = rules(Set.of(), Set.of("minecraft:plains"), Set.of(), Set.of(), Set.of(), Set.of());
        var without = NewWorldGen.generator(NewWorld.WORLD, usual, access, noPlains, "minecraft:overworld", "minecraft:overworld");
        var biomes = without.getBiomeSource().possibleBiomes();
        h.assertFalse(biomes.stream().anyMatch(b -> b.is(Biomes.PLAINS)), "a left-out biome is still in the new world");
        h.assertTrue(biomes.stream().anyMatch(b -> b.is(Biomes.FOREST)), "leaving plains out took other biomes with it");

        var oldWorld = NewWorldGen.generator(net.minecraft.world.level.Level.OVERWORLD, usual, access);
        h.assertTrue(oldWorld == usual, "the old world's land was changed");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "newworld_gen", timeoutTicks = 40)
    public static void leftOutMobsNeverSpawnThereByThemselves(GameTestHelper h) {
        var r = rules(Set.of(), Set.of(), Set.of(), Set.of(), Set.of("minecraft:zombie"), Set.of());
        var zombies = new MobSpawnSettings.SpawnerData(EntityType.ZOMBIE, 100, 1, 4);
        var skeletons = new MobSpawnSettings.SpawnerData(EntityType.SKELETON, 100, 1, 4);
        h.assertTrue(NewWorldGen.leftOut(r, world(h), List.of(zombies, skeletons)).equals(List.of(zombies)), "the new world still spawns a left-out mob");
        h.assertTrue(NewWorldGen.leftOut(r, h.getLevel(), List.of(zombies, skeletons)).isEmpty(), "the old world stopped spawning it");
        h.assertTrue(NewWorldGen.refuses(r, world(h), EntityType.ZOMBIE, MobSpawnType.CHUNK_GENERATION), "chunk generation placed a left-out mob");
        h.assertFalse(NewWorldGen.refuses(r, world(h), EntityType.ZOMBIE, MobSpawnType.SPAWN_EGG), "a spawn egg was refused");
        h.assertFalse(NewWorldGen.refuses(r, world(h), EntityType.SKELETON, MobSpawnType.NATURAL), "a mob nobody named was refused");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "newworld_gen", timeoutTicks = 40)
    public static void leftOutModsItemsAreTakenOutOfNewWorldLoot(GameTestHelper h) {
        // a mod's item to leave out: any installed mod but those that can't be left out
        var item = BuiltInRegistries.ITEM.stream().filter(i -> {
            String ns = BuiltInRegistries.ITEM.getKey(i).getNamespace();
            return !NewWorldGen.NEVER.contains(ns) && !ns.equals("neoforge");
        }).findFirst().orElse(null);
        if (item == null) { h.succeed(); return; }
        String mod = BuiltInRegistries.ITEM.getKey(item).getNamespace();
        var r = new NewWorldGen.Rules(Set.of(mod), Set.of(), Set.of(), Set.of(), Set.of(), Set.of(), true);
        List<ItemStack> loot = new ArrayList<>(List.of(new ItemStack(item), new ItemStack(Items.BREAD)));
        NewWorldGen.filterLoot(r, world(h), loot);
        h.assertTrue(loot.size() == 1 && loot.get(0).is(Items.BREAD), "the new world's loot kept " + mod + "'s item: " + loot);
        List<ItemStack> old = new ArrayList<>(List.of(new ItemStack(item), new ItemStack(Items.BREAD)));
        NewWorldGen.filterLoot(r, h.getLevel(), old);
        h.assertTrue(old.size() == 2, "the old world's loot lost a left-out mod's item");
        var noLoot = new NewWorldGen.Rules(Set.of(mod), Set.of(), Set.of(), Set.of(), Set.of(), Set.of(), false);
        List<ItemStack> kept = new ArrayList<>(List.of(new ItemStack(item)));
        NewWorldGen.filterLoot(noLoot, world(h), kept);
        h.assertTrue(kept.size() == 1, "leaveOutLoot = false still took loot out");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "newworld_gen", timeoutTicks = 40)
    public static void theFileIsMadeAndTheConsoleReadsIt(GameTestHelper h) {
        h.assertTrue(NewWorldSettings.SPEC.isLoaded(), "config/" + NewWorldSettings.FILE + " wasn't loaded");
        var lines = NewWorldGen.status(h.getLevel().getServer());
        h.assertTrue(lines.stream().anyMatch(l -> l.startsWith("heroesevolved:new_world: terrain")), "the console doesn't show the new world's terrain: " + lines);
        h.assertTrue(lines.stream().anyMatch(l -> l.startsWith("Seed:")), "the console doesn't show the seed: " + lines);
        h.assertTrue(NewWorldAdmin.status(h.getLevel().getServer()).contains("its generation"), "the console's row doesn't say what generation leaves out");
        h.succeed();
    }
}
