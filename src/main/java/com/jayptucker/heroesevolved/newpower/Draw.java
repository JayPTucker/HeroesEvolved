package com.jayptucker.heroesevolved.newpower;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Who gets which of the new world's powers (docs/2.0-plan.md, "Who gets which"), and nothing else: no world, no saving
 * ({@link Sleepers} does both). What the console set for somebody is theirs whatever else is true. Then the main four that
 * are drawn go out ({@link NewPowers#FIRST}): Redshift, then Aurora and Sunborn in either order, each to a different
 * person at random, the console's marked players before anyone else. The rest are random, no power twice while one that
 * is allowed is still free, and never one that would hand someone back what they had ({@link #NEVER}); only Redshift goes
 * to a former speedster after all, when there is nobody else to take it.
 */
public final class Draw {
    /**
     * What an old power never leads to, by path: the new one that would feel like the same power again. Mirage and
     * Duplication are here already; they are drawn once they are in {@link NewPowers#DRAWN}.
     */
    private static final Map<String, Set<String>> NEVER = Map.of(
            "superspeed", Set.of("redshift"),
            "phasing", Set.of("heavyweight", "overgrowth"),
            "regeneration", Set.of("overgrowth"),
            "time_manipulation", Set.of("duplication"),
            "invisibility", Set.of("shade", "mirage"),
            "telepathy", Set.of("mirage"),
            "shapeshifting", Set.of("mirage"));

    private Draw() {}

    /** What the console has decided ({@link Choices}): the power set for each, whether they are drawing now or not, and who goes first. */
    public record Wishes(Map<UUID, ResourceLocation> set, Set<UUID> first) {
        public static final Wishes NONE = new Wishes(Map.of(), Set.of());
    }

    /** Whether somebody who had {@code old} (null: nothing) may be given {@code power}. */
    public static boolean allowed(@Nullable ResourceLocation old, ResourceLocation power) {
        return old == null || !old.getNamespace().equals(HeroesEvolved.MOD_ID) || !NEVER.getOrDefault(old.getPath(), Set.of()).contains(power.getPath());
    }

    /**
     * One power each for {@code who} (each with the power they had, or null). {@code free}: the powers nobody has;
     * {@code held}: how many have each. Everybody gets one: once nothing free is allowed to someone, they share the
     * allowed one fewest people have. A power set for somebody who isn't drawing is kept for them.
     */
    public static Map<UUID, ResourceLocation> draw(Map<UUID, ResourceLocation> who, Wishes wishes, Collection<ResourceLocation> free,
                                                   Map<ResourceLocation, Integer> held, RandomSource random) {
        Random dice = new Random(random.nextLong());
        List<UUID> people = new ArrayList<>(who.keySet());
        Collections.sort(people);
        Collections.shuffle(people, dice);
        // (A stable sort: the marked first, each group still in its shuffled order.)
        people.sort(java.util.Comparator.comparing(id -> !wishes.first().contains(id)));
        Map<UUID, ResourceLocation> out = new LinkedHashMap<>();
        for (UUID id : people) if (NewPowers.DRAWN.contains(wishes.set().get(id))) out.put(id, wishes.set().get(id));
        List<ResourceLocation> left = new ArrayList<>(NewPowers.DRAWN);
        left.retainAll(free);
        left.removeAll(wishes.set().values());
        // The main ones go out before any other: Redshift, then the other two either way round.
        List<ResourceLocation> first = new ArrayList<>(NewPowers.FIRST);
        Collections.shuffle(first.subList(1, first.size()), dice);
        first.retainAll(left);
        for (ResourceLocation power : first) {
            UUID to = people.stream().filter(id -> !out.containsKey(id) && allowed(who.get(id), power)).findFirst().orElse(null);
            // Somebody must have Redshift: with nobody else to take it, a former speedster does.
            if (to == null && NewPowers.REDSHIFT.equals(power)) to = people.stream().filter(id -> !out.containsKey(id)).findFirst().orElse(null);
            if (to == null) continue;
            out.put(to, power);
            left.remove(power);
        }
        // The rest, matched so that a rule never costs anyone a set of their own while the sets go round.
        Collections.shuffle(left, dice);
        Map<ResourceLocation, UUID> taken = new HashMap<>();
        for (UUID id : people) if (!out.containsKey(id)) match(id, who, left, taken, new HashSet<>());
        taken.forEach((power, id) -> out.put(id, power));
        Map<ResourceLocation, Integer> counts = new HashMap<>(held);
        out.values().forEach(power -> counts.merge(power, 1, Integer::sum));
        for (UUID id : people) {
            if (out.containsKey(id)) continue;
            List<ResourceLocation> may = new ArrayList<>(NewPowers.DRAWN);
            may.removeIf(power -> !allowed(who.get(id), power));
            if (!wishes.set().values().containsAll(may)) may.removeAll(wishes.set().values());
            Collections.shuffle(may, dice);
            ResourceLocation power = Collections.min(may, java.util.Comparator.comparingInt(x -> counts.getOrDefault(x, 0)));
            out.put(id, power);
            counts.merge(power, 1, Integer::sum);
        }
        return out;
    }

    /** Finds {@code id} one of {@code left}, moving someone already matched to another of theirs if that is what it takes. */
    private static boolean match(UUID id, Map<UUID, ResourceLocation> who, List<ResourceLocation> left, Map<ResourceLocation, UUID> taken, Set<ResourceLocation> tried) {
        for (ResourceLocation power : left) {
            if (!allowed(who.get(id), power) || !tried.add(power)) continue;
            UUID has = taken.get(power);
            if (has != null && !match(has, who, left, taken, tried)) continue;
            taken.put(power, id);
            return true;
        }
        return false;
    }
}
