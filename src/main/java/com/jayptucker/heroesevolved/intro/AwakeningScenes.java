package com.jayptucker.heroesevolved.intro;

import java.util.Map;

/**
 * The powers that stage their own waking ({@link AwakeningScene}). A new one is a line here. Redshift, Aurora and Sunborn
 * have none on purpose: Chapter One's story wakes them (docs/agents/new-powers.md, "How they wake"), and until it does they
 * wake as any power does.
 */
public final class AwakeningScenes {
    private static final Map<String, AwakeningScene> SCENES = Map.of(
            "heavyweight", new com.jayptucker.heroesevolved.heavyweight.HeavyweightWakes(),
            "shade", new com.jayptucker.heroesevolved.shade.ShadeWakes(),
            "overgrowth", new com.jayptucker.heroesevolved.overgrowth.OvergrowthWakes(),
            "entropy", new com.jayptucker.heroesevolved.entropy.EntropyWakes(),
            "duplication", new com.jayptucker.heroesevolved.duplication.DuplicationWakes(),
            "mirage", new com.jayptucker.heroesevolved.mirage.MirageWakes());

    private AwakeningScenes() {}

    /** The scene of the power with this path, or null for one that {@link PowerIntroService} stages itself. */
    public static AwakeningScene of(String power) { return SCENES.get(power); }
}
