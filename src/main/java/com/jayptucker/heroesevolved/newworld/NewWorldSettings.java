package com.jayptucker.heroesevolved.newworld;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

/**
 * The new world's own config file, {@code config/heroesevolved-new-world.toml} (docs/the-new-world.md, "For server
 * owners"): how its land is made, and which mods' things its generation leaves out, so a mod that will be removed later
 * leaves nothing of its own in the new world's ground. Its own COMMON file, made the first time the game starts with the
 * mod; the server reads it and clients never need it. Read through {@link NewWorldGen}, never directly.
 */
public final class NewWorldSettings {
    public static final String FILE = "heroesevolved-new-world.toml";
    public static final ModConfigSpec SPEC;

    static final ModConfigSpec.ConfigValue<String> SEED;
    static final ModConfigSpec.ConfigValue<String> WORLD_TERRAIN, WORLD_BIOMES, NETHER_TERRAIN, NETHER_BIOMES, END_TERRAIN;
    static final ModConfigSpec.ConfigValue<List<? extends String>> EXCLUDED_MODS, EXCLUDED_BIOMES, EXCLUDED_FEATURES,
            EXCLUDED_STRUCTURES, EXCLUDED_MOBS, ALWAYS_KEEP;
    static final ModConfigSpec.BooleanValue LOOT, KEEP_OLD_LAND;

    private NewWorldSettings() {}

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("The new world (2.0): the land players fall into after the black hole, with its own Nether and End.",
                "Terrain changes take effect after a restart, and only for ground nobody has been near yet: chunks",
                "already generated keep what they have. Set this before anyone crosses.",
                "/heroesevolved newworld generation shows what this file is doing, mod by mod.").push("terrain");
        SEED = b.comment("The new world's seed. Empty: made from the world's own seed, mixed so the new world is not the old map again.",
                        "A whole number: that seed exactly (shared by the new world, its Nether and its End).",
                        "Changing it once the new world has been explored leaves seams where old ground meets new.")
                .define("seed", "", o -> o instanceof String s && (s.isBlank() || isLong(s.trim())));

        b.comment("The new world itself.").push("world");
        WORLD_TERRAIN = b.comment("The shape of the land: a noise settings id. Vanilla has minecraft:overworld (normal),",
                        "minecraft:large_biomes (the same land with biomes four times as wide) and minecraft:amplified (huge mountains).",
                        "A terrain mod's own id works too. An id the server doesn't know falls back to minecraft:overworld.")
                .define("terrain", "minecraft:overworld", NewWorldSettings::isId);
        WORLD_BIOMES = b.comment("Which biomes it has and where: a multi-noise biome preset id (minecraft:overworld, or a biome mod's own).",
                        "An id the server doesn't know falls back to minecraft:overworld.")
                .define("biomes", "minecraft:overworld", NewWorldSettings::isId);
        b.pop();

        b.comment("The new world's own Nether.").push("nether");
        NETHER_TERRAIN = b.comment("A noise settings id; vanilla's is minecraft:nether.").define("terrain", "minecraft:nether", NewWorldSettings::isId);
        NETHER_BIOMES = b.comment("A multi-noise biome preset id; vanilla's is minecraft:nether.").define("biomes", "minecraft:nether", NewWorldSettings::isId);
        b.pop();

        b.comment("The new world's own End. Its biomes are the End's own and can't be changed here.").push("end");
        END_TERRAIN = b.comment("A noise settings id; vanilla's is minecraft:end.").define("terrain", "minecraft:end", NewWorldSettings::isId);
        b.pop();
        b.pop();

        b.comment("What the new world's generation leaves out, in the new world, its Nether and its End only. The old world is never changed.",
                "Leaving a mod out here keeps its ores, trees, plants and other features, its structures, its biomes and its",
                "naturally spawning mobs out of the new world's ground, so removing the mod later leaves nothing of it behind there.",
                "Recipes are not changed: players can still craft a mod's things if they bring or find the materials.").push("exclusions");
        EXCLUDED_MODS = b.comment("Mod ids to leave out entirely, for example [\"create\", \"mekanism\"].",
                        "minecraft and heroesevolved can't be left out (the new world needs its ground and its story).")
                .defineListAllowEmpty("excludedMods", List.of(), () -> "", NewWorldSettings::isName);
        EXCLUDED_BIOMES = b.comment("Single biomes to leave out, by id (for example \"minecraft:mushroom_fields\"). Their neighbours take their place.")
                .defineListAllowEmpty("excludedBiomes", List.of(), () -> "", NewWorldSettings::isId);
        EXCLUDED_FEATURES = b.comment("Single features to leave out, by placed feature, configured feature or feature type id",
                        "(for example \"minecraft:ore_diamond\").")
                .defineListAllowEmpty("excludedFeatures", List.of(), () -> "", NewWorldSettings::isId);
        EXCLUDED_STRUCTURES = b.comment("Single structures to leave out, by structure set or structure id",
                        "(for example \"minecraft:pillager_outposts\", or \"minecraft:fortress\": the others of its set take its places).")
                .defineListAllowEmpty("excludedStructures", List.of(), () -> "", NewWorldSettings::isId);
        EXCLUDED_MOBS = b.comment("Single mobs that never spawn naturally there, by id (for example \"minecraft:witch\").",
                        "Spawn eggs, spawners players place and commands still work.")
                .defineListAllowEmpty("excludedMobs", List.of(), () -> "", NewWorldSettings::isId);
        ALWAYS_KEEP = b.comment("Ids kept even though their mod is left out: a biome, feature, structure, mob or item",
                        "(for example keep one ore of a mod you are otherwise leaving out).")
                .defineListAllowEmpty("alwaysKeep", List.of(), () -> "", NewWorldSettings::isId);
        LOOT = b.comment("Also take items of the left-out mods out of chests, barrels and other loot generated in the new world,",
                        "including what those mods add to vanilla's chests.")
                .define("leaveOutLoot", true);
        b.pop();

        b.comment("The old world: the Overworld everyone starts in.").push("oldWorld");
        KEEP_OLD_LAND = b.comment("A terrain mod such as Terralith changes the Overworld as well as the new world. In a world already explored that leaves",
                        "cliffs where old ground meets new, and it gives the new world's look away before anyone falls into it.",
                        "true: the old world keeps the land Minecraft itself makes, with whatever other mods add to it, and only the new world",
                        "gets the terrain mod's land, plants and structures. false: both get it. It does nothing without a terrain mod.",
                        "Set it before the terrain mod is first used: ground already made keeps what it has. Takes effect after a restart.")
                .define("keepOldLand", false);
        b.pop();
        SPEC = b.build();
    }

    /** Whether the old world keeps Minecraft's own land when a mod changes it ({@link KeptLand}). */
    static boolean keepOldLand() { return SPEC.isLoaded() && KEEP_OLD_LAND.get(); }

    static boolean isLong(String s) {
        try { Long.parseLong(s); return true; } catch (NumberFormatException e) { return false; }
    }

    /** A namespaced id ("mod:path"); a bare path means minecraft's. */
    static boolean isId(Object o) {
        return o instanceof String s && net.minecraft.resources.ResourceLocation.tryParse(s.trim()) != null;
    }

    /** A mod id: lower-case letters, digits, dots, dashes and underscores. */
    static boolean isName(Object o) {
        return o instanceof String s && !s.isBlank() && s.trim().matches("[a-z0-9_.-]+");
    }
}
