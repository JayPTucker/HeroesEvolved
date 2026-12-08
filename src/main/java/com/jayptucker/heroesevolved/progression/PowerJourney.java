package com.jayptucker.heroesevolved.progression;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * What a player has done with their powers, kept across death: story notes found (each one a skill
 * point), the kinds of boss defeated (each one a skill point, up to {@link #MAX_BOSS_POINTS}), how often each action was used (its rank), progress on each power's Evolved trial, and the
 * powers that have Evolved. Action and trial keys are prefixed with the power's path. {@code taken} is skill points an
 * operator took away (the admin console's "Take points"), subtracted from every build's total.
 */
public record PowerJourney(Set<String> discoveries, Map<String, Integer> uses, Map<String, Integer> trials, Set<String> evolved,
                           int taken, Set<String> bosses) {
    /** Skill points story notes can give, at most (it was 8, then 4; see {@code PowerLevels.points}). */
    public static final int MAX_STORY_POINTS = 3;
    public static final Codec<PowerJourney> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.listOf().xmap(Set::copyOf, ArrayList::new).optionalFieldOf("discoveries", Set.of()).forGetter(PowerJourney::discoveries),
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("uses", Map.of()).forGetter(PowerJourney::uses),
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("trials", Map.of()).forGetter(PowerJourney::trials),
            Codec.STRING.listOf().xmap(Set::copyOf, ArrayList::new).optionalFieldOf("evolved", Set.of()).forGetter(PowerJourney::evolved),
            Codec.intRange(0, 100).optionalFieldOf("taken_points", 0).forGetter(PowerJourney::taken),
            Codec.STRING.listOf().xmap(Set::copyOf, ArrayList::new).optionalFieldOf("bosses", Set.of()).forGetter(PowerJourney::bosses)
    ).apply(i, PowerJourney::new));
    /** The most skill points an operator can take away. */
    public static final int MAX_TAKEN = 100;

    public PowerJourney {
        discoveries = Set.copyOf(discoveries); uses = Map.copyOf(uses); trials = Map.copyOf(trials); evolved = Set.copyOf(evolved);
        bosses = Set.copyOf(bosses);
    }

    public PowerJourney(Set<String> discoveries, Map<String, Integer> uses, Map<String, Integer> trials, Set<String> evolved) {
        this(discoveries, uses, trials, evolved, 0, Set.of());
    }

    public static PowerJourney empty() { return new PowerJourney(Set.of(), Map.of(), Map.of(), Set.of()); }

    /** Takes {@code points} more away (a negative number gives taken points back), kept between 0 and {@link #MAX_TAKEN}. */
    public PowerJourney take(int points) {
        return new PowerJourney(discoveries, uses, trials, evolved, (int) Math.clamp((long) taken + points, 0, MAX_TAKEN), bosses);
    }

    public int storyPoints() { return Math.min(MAX_STORY_POINTS, discoveries.size()); }

    /** Skill points bosses can give, at most: the first defeat of each kind of boss is one (Trello #234). */
    public static final int MAX_BOSS_POINTS = 4;
    /** How many kinds of boss {@link #bosses} remembers, so a pack with hundreds can't grow a save without end. */
    public static final int MAX_BOSS_KINDS = 256;

    /** One point for each kind of boss defeated, at most {@link #MAX_BOSS_POINTS}. */
    public int bossPoints() { return Math.min(MAX_BOSS_POINTS, bosses.size()); }

    /** The first defeat of this kind of boss (a {@code BossVictories.kind}); nothing changes if it was already counted. */
    public PowerJourney defeat(String kind) {
        if (bosses.contains(kind) || bosses.size() >= MAX_BOSS_KINDS) return this;
        Set<String> next = new HashSet<>(bosses); next.add(kind);
        return new PowerJourney(discoveries, uses, trials, evolved, taken, next);
    }

    public PowerJourney discover(String id) {
        Set<String> next = new HashSet<>(discoveries); next.add(id);
        return new PowerJourney(next, uses, trials, evolved, taken, bosses);
    }

    public int uses(String power, String action) { return uses.getOrDefault(power + "|" + action, 0); }

    public PowerJourney used(String power, String action) {
        Map<String, Integer> next = new HashMap<>(uses); next.merge(power + "|" + action, 1, Integer::sum);
        return new PowerJourney(discoveries, next, trials, evolved, taken, bosses);
    }

    /** An action's use count set outright (an operator setting a Super's casts); 0 forgets it. */
    public PowerJourney withUses(String power, String action, int count) {
        Map<String, Integer> next = new HashMap<>(uses);
        if (count <= 0) next.remove(power + "|" + action); else next.put(power + "|" + action, count);
        return new PowerJourney(discoveries, next, trials, evolved, taken, bosses);
    }

    /** Every action of a power back to Rank I (an operator's reset); other powers keep their ranks. */
    public PowerJourney withoutUses(String power) {
        Map<String, Integer> next = new HashMap<>(uses); next.keySet().removeIf(key -> key.startsWith(power + "|"));
        return new PowerJourney(discoveries, next, trials, evolved, taken, bosses);
    }

    /** Everything this body learned with a power, gone (the Shanti strain burned it out): its ranks, trials and Evolution. */
    public PowerJourney forget(String power) {
        Map<String, Integer> nextTrials = new HashMap<>(trials); nextTrials.remove(power);
        Set<String> nextEvolved = new HashSet<>(evolved); nextEvolved.remove(power);
        return new PowerJourney(discoveries, withoutUses(power).uses(), nextTrials, nextEvolved, taken, bosses);
    }

    public int trial(String power) { return trials.getOrDefault(power, 0); }

    public PowerJourney advance(String power, int amount) {
        Map<String, Integer> next = new HashMap<>(trials); next.merge(power, amount, Integer::sum);
        return new PowerJourney(discoveries, uses, next, evolved, taken, bosses);
    }

    public boolean isEvolved(String power) { return evolved.contains(power); }

    public PowerJourney evolve(String power) {
        Set<String> next = new HashSet<>(evolved); next.add(power);
        return new PowerJourney(discoveries, uses, trials, next, taken, bosses);
    }
}
