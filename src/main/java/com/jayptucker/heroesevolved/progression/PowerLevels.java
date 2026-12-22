package com.jayptucker.heroesevolved.progression;

import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;

import java.util.function.IntToLongFunction;

/**
 * Power Level 1 to 20, in five stages from the show: Manifesting (1-4), Controlled (5-9), Practiced
 * (10-14), Mastered (15-19) and Evolved (20, after the power's trial).
 *
 * <p>Ability code still works in <b>tiers</b> 1 to 5 (an action's unlock level, a skill node's level,
 * every damage formula). A tier is reached at Power Level 1, 3, 6, 10 and 15. Each of those levels needs
 * the Mastery the config's curve sets for that tier; saves from an older curve move to the same level and
 * share ({@link #fromCurve}), so nobody loses a level when it changes: old Level 5 is now Level 15.</p>
 */
public final class PowerLevels {
    public static final int MAX = 20, EVOLVED = 20;
    /** Where the new world's powers top out ({@code newpower/NewPowers}); the old twenty stay at {@link #MAX}. */
    public static final int NEW_MAX = 30;
    private static final int[] TIER_START = {0, 1, 3, 6, 10, 15};
    /**
     * The curves saves were earned on, by {@code PlayerProgressionData}'s {@code curve}: 1, before December 2026 (800 /
     * 2400 / 4800 / 8000 Mastery for tiers 2 to 5), when levels came too fast; 2, twice that (December 2026); 3, two
     * and a half times it; 4, three times it (Trello #245: "a smidge more difficult"). The defaults now climb steeper
     * toward the top (3000 / 11000 / 24000 / 42000; the user, December 8, 2026: "people are leveling way too fast").
     * Saves on an older curve are moved off it by {@link #fromCurve}.
     */
    private static final long[][] OLD_CURVES = {
            {0, 0, 800, 2400, 4800, 8000},
            {0, 0, 800, 2400, 4800, 8000},
            {0, 0, 1600, 4800, 9600, 16000},
            {0, 0, 2000, 6000, 12000, 20000},
            {0, 0, 2400, 7200, 14400, 24000}};

    private PowerLevels() {}

    /** The Power Level at which a tier (an action's or skill node's "level") is reached. */
    public static int levelForTier(int tier) {
        return TIER_START[Math.clamp(tier, 1, 5)];
    }

    /** The tier a Power Level has reached. */
    public static int tierFor(int level) {
        int tier = 1;
        for (int t = 2; t <= 5; t++) if (level >= TIER_START[t]) tier = t;
        return tier;
    }

    public enum Stage {
        MANIFESTING("Manifesting", 1), CONTROLLED("Controlled", 5), PRACTICED("Practiced", 10),
        MASTERED("Mastered", 15), EVOLVED("Evolved", 20), ASCENDANT("Ascendant", 25);

        public final String title;
        public final int from;

        Stage(String title, int from) { this.title = title; this.from = from; }
    }

    public static Stage stage(int level) {
        Stage result = Stage.MANIFESTING;
        for (Stage stage : Stage.values()) if (level >= stage.from) result = stage;
        return result;
    }

    /** The highest Power Level this server allows (fewer than 20 if its tier cap is below 5). */
    public static int maxLevel() {
        int max = HeroesEvolvedConfig.COMMON.maximumLevel.get();
        return max >= 5 ? MAX : levelForTier(max);
    }

    /** The highest Power Level {@code power} (its path) can reach: 30 for a power of the new world, else 20. */
    public static int top(String power) { return com.jayptucker.heroesevolved.newpower.NewPowers.is(power) ? NEW_MAX : MAX; }

    /** {@link #maxLevel()} for one power: a server that caps the tiers caps the new powers too. */
    public static int maxLevel(String power) {
        int max = maxLevel();
        return max >= MAX ? top(power) : max;
    }

    /** Old-curve Mastery for a tier (tiers past the server's configured maximum are unreachable). */
    private static long tierMastery(int tier) {
        int max = HeroesEvolvedConfig.COMMON.maximumLevel.get();
        return tier <= max ? ProgressionCalculator.masteryRequiredForLevel(tier) : Long.MAX_VALUE / 4;
    }

    /** Total Mastery needed to stand at {@code level}. */
    public static long masteryFor(int level) { return masteryFor(level, PowerLevels::tierMastery); }

    private static long masteryFor(int level, IntToLongFunction tierMastery) {
        level = Math.clamp(level, 1, NEW_MAX);
        if (level >= 15) {
            long base = tierMastery.applyAsLong(5);
            // Past Mastered, each level costs half again what the Mastered stretch did.
            long step = Math.max(1, (tierMastery.applyAsLong(5) - tierMastery.applyAsLong(4)) * 3 / 10);
            return base + step * (level - 15);
        }
        int tier = tierFor(level);
        int from = TIER_START[tier], to = TIER_START[tier + 1];
        long low = tierMastery.applyAsLong(tier), high = tierMastery.applyAsLong(tier + 1);
        return low + (high - low) * (level - from) / (to - from);
    }

    /**
     * Mastery saved on the old curve, moved to the same Power Level and the same share of the way to the next on
     * today's curve, so slowing levels takes nobody's level, abilities or skill points away. Whatever this server's
     * curve is, the level is kept; Mastery past Level 20 is carried over as it was.
     */
    public static long fromOldCurve(long mastery) { return fromCurve(1, mastery); }

    /** Mastery saved on curve {@code curve} (1 to CURVE - 1), moved the same way. */
    public static long fromCurve(int curve, long mastery) {
        long[] tiers = OLD_CURVES[Math.clamp(curve, 1, OLD_CURVES.length - 1)];
        IntToLongFunction old = tier -> tiers[Math.clamp(tier, 1, 5)];
        int level = 1;
        for (int candidate = 2; candidate <= MAX; candidate++) if (mastery >= masteryFor(candidate, old)) level = candidate;
        long from = masteryFor(level, old), now = masteryFor(level);
        if (level >= MAX) return saturating(now, mastery - from);
        long span = masteryFor(level + 1, old) - from, nowSpan = masteryFor(level + 1) - now;
        return saturating(now, span <= 0 ? 0 : (long) ((double) (mastery - from) / span * nowSpan));
    }

    private static long saturating(long a, long b) { return Long.MAX_VALUE - a < b ? Long.MAX_VALUE : a + b; }

    /** The level this much Mastery reaches, before the Evolved trial (so at most 19 without it). */
    public static int levelFor(long mastery, boolean evolved) { return levelFor(mastery, evolved, MAX); }

    /** The same for a power that tops out at {@code top} ({@link #top}). */
    public static int levelFor(long mastery, boolean evolved, int top) {
        int level = 1;
        for (int candidate = 2; candidate <= top; candidate++) if (mastery >= masteryFor(candidate)) level = candidate;
        return evolved ? level : Math.min(level, EVOLVED - 1);
    }

    /** Skill points Evolving gives on top of the levels' own: 2 since 1.2 (it was 1), so a second capstone fits. */
    public static final int EVOLVED_POINTS = 2;

    /**
     * Skill points from levels alone: 3 at awakening (a first passive and its active by Level 2), then one every level
     * (5 at Level 3, 17 at 15, 21 at 19), and {@link #EVOLVED_POINTS} for Evolving (23). With training (2), story notes
     * (3) and bosses (4) the most anyone earns is 32, still short of every tree (33 to 36), so builds differ.
     * Trello #234 (December 2026): every level gives at least one point. It was 2 every three levels (17 at 20), so two
     * levels in three gave nothing; the user wanted each level to pay, and bosses too ({@code BossVictories}).
     * 1.2 (December 2026): Evolving lets a build take a second capstone (capstones open at Level 18), and a full branch
     * costs 10 or 11, so Evolving gives 2 instead of 1.
     * December 2026: it was 3 and then 4 every 3 levels (28), and with training and notes (42) a player could buy every
     * node of a 36-point tree; the user found points far too easy. Nodes already bought are kept (nothing checks spent
     * against earned; {@code SkillCatalog.available} just stays at 0 until the player has earned past them).
     */
    public static int points(int level) {
        // Past Evolving only the new world's powers climb on: a point a level again, ten more by Level 30 (33).
        int clamped = Math.clamp(level, 1, NEW_MAX);
        return 3 + (Math.min(clamped, EVOLVED - 1) - 1) + (clamped >= EVOLVED ? EVOLVED_POINTS + clamped - EVOLVED : 0);
    }
}
