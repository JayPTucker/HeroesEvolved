package com.jayptucker.heroesevolved.progression;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Mastery and its anti-farming ledger; all fields survive death, logout and server restarts. {@code day} and
 * {@code today}: the server-clock day the player last earned everyday Mastery on, and how much of it counted in full
 * that day ({@link MasteryService#everyday}); -1 for a save that never has.
 */
public record PlayerProgressionData(long mastery, long activeTicks, int practiceLeft, boolean explorationReady,
                                    Set<String> explored, Map<String, Integer> encounters, long day, long today) {
    public static final int PRACTICE_PER_MINUTE = 6, MAX_PLACES = 8192;
    /**
     * Which level curve the saved Mastery was earned on: 1 (absent) before December 2026, 2 for twice that, 3 for two
     * and a half times, 4 for three times (Trello #245), 5 for the steeper climb of December 8, 2026. A save from an
     * older curve is moved to the same level on the new one as it loads ({@link PowerLevels#fromCurve}).
     */
    public static final int CURVE = 5;
    public static final Codec<PlayerProgressionData> CODEC =
        RecordCodecBuilder.create(instance ->
            instance.group(
                Codec.LONG.fieldOf("mastery").forGetter(PlayerProgressionData::mastery),
                Codec.INT.optionalFieldOf("curve", 1).forGetter(data -> CURVE),
                Codec.LONG.optionalFieldOf("active_ticks", 0L).forGetter(PlayerProgressionData::activeTicks),
                Codec.INT.optionalFieldOf("practice_left", PRACTICE_PER_MINUTE).forGetter(PlayerProgressionData::practiceLeft),
                Codec.BOOL.optionalFieldOf("exploration_ready", true).forGetter(PlayerProgressionData::explorationReady),
                Codec.STRING.listOf().xmap(Set::copyOf, ArrayList::new).optionalFieldOf("explored", Set.of()).forGetter(PlayerProgressionData::explored),
                Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("encounters", Map.of()).forGetter(PlayerProgressionData::encounters),
                Codec.LONG.optionalFieldOf("day", -1L).forGetter(PlayerProgressionData::day),
                Codec.LONG.optionalFieldOf("today", 0L).forGetter(PlayerProgressionData::today)
            ).apply(instance, (mastery, curve, active, practice, ready, explored, encounters, day, today) -> new PlayerProgressionData(
                    curve < CURVE ? PowerLevels.fromCurve(curve, mastery) : mastery, active, practice, ready, explored, encounters, day, today))
        );

    public PlayerProgressionData {
        if (mastery < 0) {
            throw new IllegalArgumentException("Mastery cannot be negative.");
        }
        activeTicks = Math.max(0, activeTicks);
        practiceLeft = Math.clamp(practiceLeft, 0, PRACTICE_PER_MINUTE);
        explored = Set.copyOf(explored);
        encounters = Map.copyOf(encounters);
        today = Math.max(0, today);
    }

    /** A ledger with no day's earnings counted yet. */
    public PlayerProgressionData(long mastery, long activeTicks, int practiceLeft, boolean explorationReady,
                                 Set<String> explored, Map<String, Integer> encounters) {
        this(mastery, activeTicks, practiceLeft, explorationReady, explored, encounters, -1, 0);
    }

    /** Old saves and callers keep their Mastery and receive an empty ledger. */
    public PlayerProgressionData(long mastery) { this(mastery, 0, PRACTICE_PER_MINUTE, true, Set.of(), Map.of()); }

    public PlayerProgressionData withMastery(long value) {
        return new PlayerProgressionData(value, activeTicks, practiceLeft, explorationReady, explored, encounters, day, today);
    }

    /**
     * {@code ticks} more of active play. {@code interval}: an active minute was completed (practice refills);
     * {@code exploring}: an exploration stretch was (a new region may pay again).
     */
    public PlayerProgressionData active(long ticks, boolean interval, boolean exploring) {
        return new PlayerProgressionData(mastery, activeTicks + ticks, interval ? PRACTICE_PER_MINUTE : practiceLeft,
                exploring || explorationReady, explored, encounters, day, today);
    }

    /** As {@link #active(long, boolean, boolean)}, with the exploration allowance left as it is. */
    public PlayerProgressionData active(long ticks, boolean interval) { return active(ticks, interval, false); }

    public PlayerProgressionData practice(int amount) {
        return new PlayerProgressionData(mastery, activeTicks, practiceLeft - amount, explorationReady, explored, encounters, day, today);
    }

    public PlayerProgressionData explore(String place) {
        Set<String> next = new HashSet<>(explored); next.add(place);
        return new PlayerProgressionData(mastery, activeTicks, practiceLeft, false, next, encounters, day, today);
    }

    public PlayerProgressionData encounter(String place) {
        Map<String, Integer> next = new HashMap<>(encounters); next.merge(place, 1, Integer::sum);
        return new PlayerProgressionData(mastery, activeTicks, practiceLeft, explorationReady, explored, next, day, today);
    }

    /** Everyday Mastery counted in full so far on {@code day} (none on any other day). */
    public long countedOn(long day) { return this.day == day ? today : 0; }

    /** {@code full} more everyday Mastery counted in full on {@code day} (a new day starts from nothing). */
    public PlayerProgressionData counted(long day, long full) {
        long before = countedOn(day);
        long next = Long.MAX_VALUE - before < full ? Long.MAX_VALUE : before + full;
        return new PlayerProgressionData(mastery, activeTicks, practiceLeft, explorationReady, explored, encounters, day, next);
    }

    /** Today's full allowance back, as if nothing had been earned today (operators). */
    public PlayerProgressionData freshDay() {
        return new PlayerProgressionData(mastery, activeTicks, practiceLeft, explorationReady, explored, encounters, -1, 0);
    }

    public static PlayerProgressionData empty() {
        return new PlayerProgressionData(0);
    }

    public PlayerProgressionData addMastery(long amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Mastery gain must be positive.");
        }

        // mastery + amount can wrap negative before Math.min sees it, which
        // would throw from the constructor. Saturate instead.
        long updatedMastery = Long.MAX_VALUE - mastery < amount
                ? Long.MAX_VALUE
                : mastery + amount;
        return withMastery(updatedMastery);
    }
}
