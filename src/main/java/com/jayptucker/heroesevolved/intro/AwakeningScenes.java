package com.jayptucker.heroesevolved.intro;

import java.util.Map;

/** The new world's powers, and the scene each of them wakes in ({@link AwakeningScene}). A new one is a line here. */
public final class AwakeningScenes {
    private static final Map<String, AwakeningScene> SCENES = Map.of(
            "aurora", new com.jayptucker.heroesevolved.aurora.AuroraWakes(),
            "sunborn", new com.jayptucker.heroesevolved.sunborn.SunbornWakes(),
            "redshift", new com.jayptucker.heroesevolved.redshift.RedshiftWakes(),
            "heavyweight", new com.jayptucker.heroesevolved.heavyweight.HeavyweightWakes(),
            "shade", new com.jayptucker.heroesevolved.shade.ShadeWakes(),
            "overgrowth", new com.jayptucker.heroesevolved.overgrowth.OvergrowthWakes(),
            "entropy", new com.jayptucker.heroesevolved.entropy.EntropyWakes());

    private AwakeningScenes() {}

    /** The scene of the power with this path, or null for one that {@link PowerIntroService} stages itself. */
    public static AwakeningScene of(String power) { return SCENES.get(power); }
}
