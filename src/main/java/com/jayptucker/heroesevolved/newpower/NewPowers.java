package com.jayptucker.heroesevolved.newpower;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.mimicry.MimicryService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.progression.PowerLevels;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Set;

/**
 * The powers of the new world (2.0), and what sets them apart from the old twenty: they climb to Level 30, their trees
 * have four branches and evolutions ({@code SkillCatalog.Node.rival}), each core move changes with how it is pressed
 * ({@link Press}), each carries a resource on the body that can be overfilled ({@link Reserve}), and each hides
 * techniques to be found ({@link Techniques}). Aurora is the first and the template.
 */
public final class NewPowers {
    public static final ResourceLocation AURORA = id("aurora"), SUNBORN = id("sunborn"), WORLDWALKING = id("worldwalking"), REDSHIFT = id("redshift"),
            HEAVYWEIGHT = id("heavyweight"),
            SHADE = id("shade");
    public static final ResourceLocation OVERGROWTH = id("overgrowth");
    public static final ResourceLocation ENTROPY = id("entropy");
    public static final ResourceLocation DUPLICATION = id("duplication");
    public static final ResourceLocation MIRAGE = id("mirage");
    private static final Set<ResourceLocation> ALL = Set.of(AURORA, SUNBORN, WORLDWALKING, REDSHIFT,
            HEAVYWEIGHT,
            SHADE,
            OVERGROWTH,
            ENTROPY,
            DUPLICATION,
            MIRAGE);

    /** The main four: dealt before any other. Worldwalking goes the blade's own way; the rest are {@link #FIRST}. */
    public static final List<ResourceLocation> MAIN = List.of(WORLDWALKING, REDSHIFT, AURORA, SUNBORN);
    /** The three of them that are drawn, Redshift before the other two: the story needs somebody to have it. */
    public static final List<ResourceLocation> FIRST = List.of(REDSHIFT, AURORA, SUNBORN);
    /**
     * The powers the new world gives out ({@link Sleepers}): everyone's comes from here. Worldwalking is only ever its
     * bearer's. What may not lead to which is in {@link Draw}.
     */
    public static final List<ResourceLocation> DRAWN = List.of(AURORA, SUNBORN, REDSHIFT, HEAVYWEIGHT, SHADE, OVERGROWTH, ENTROPY, DUPLICATION, MIRAGE);

    /** Every one of them, the main four first. */
    public static List<ResourceLocation> all() {
        return java.util.stream.Stream.concat(MAIN.stream(), DRAWN.stream().filter(power -> !MAIN.contains(power))).toList();
    }

    private NewPowers() {}

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, path); }

    public static boolean is(ResourceLocation power) { return power != null && ALL.contains(power); }
    /** Whether {@code power} is one of {@link #DRAWN}, or of {@link #MAIN}. Null (nothing set, nothing asleep) is neither: a fixed list throws when asked for null. */
    public static boolean drawn(@org.jetbrains.annotations.Nullable ResourceLocation power) { return power != null && DRAWN.contains(power); }
    public static boolean main(@org.jetbrains.annotations.Nullable ResourceLocation power) { return power != null && MAIN.contains(power); }

    public static boolean is(String path) {
        return AURORA.getPath().equals(path) || SUNBORN.getPath().equals(path) || WORLDWALKING.getPath().equals(path) || REDSHIFT.getPath().equals(path)
                || HEAVYWEIGHT.getPath().equals(path)
                || SHADE.getPath().equals(path)
            || OVERGROWTH.getPath().equals(path)
            || ENTROPY.getPath().equals(path)
            || DUPLICATION.getPath().equals(path)
            || MIRAGE.getPath().equals(path);
    }

    /** Whether {@code p} wields {@code power} now: their own, awakened and not silenced, or borrowed. */
    public static boolean wields(ServerPlayer p, ResourceLocation power) { return FightingStyles.wields(p, power); }

    /** The Power Level {@code p} wields it at: their own, or for a borrower the level their tier stands for. */
    public static int level(ServerPlayer p, ResourceLocation power) {
        if (PlayerAbilityService.getData(p).assignedPower().filter(e -> e.getKey().equals(power)).isPresent())
            return PlayerProgressionService.getPowerLevel(p);
        return PowerLevels.levelForTier(Math.max(1, MimicryService.workingTier(p, power)));
    }

    /**
     * How far the body has grown into the power: 0 from Level 1, 1 from 10, 2 from 20, 3 at 30. The art's one question
     * for how a wielder looks (synced in {@link Reserve}'s state).
     */
    public static int growth(int level) { return level >= 30 ? 3 : level >= 20 ? 2 : level >= 10 ? 1 : 0; }

    /** What a move's damage or reach is multiplied by for its Level: 1 at 1, rising evenly to 2 at 30. */
    public static double grown(int level) { return 1 + (Math.clamp(level, 1, PowerLevels.NEW_MAX) - 1) / 29.0; }
}
