package com.jayptucker.heroesevolved.harness;

import net.minecraft.gametest.framework.TestFunction;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;

/**
 * Deals a run's tests out to several servers, each of which works out the same deal by itself. A batch is never split (its tests
 * may lean on each other), a class only when it is a long one, and the longest are dealt first, each to whoever would be done with it
 * soonest. How long a batch takes is read from {@value #SECONDS}, which {@code tools/test.py --times} rewrites from a run's own
 * results. The many quick classes, and what the file doesn't name, go by their name alone, so a new test moves nobody else's: tests that
 * lean on one another without knowing it show when they are dealt out anew, and that should not be in the middle of somebody's other work.
 * A stale file only makes the parts uneven: every test is always in exactly one of them.
 */
final class TestShards {
    static final String SECONDS = "/heroes-test-seconds.txt";
    /** A class that takes longer than this is dealt out a batch at a time. */
    private static final double LONG = 20;
    /** What takes less than this goes where its name says. */
    private static final double QUICK = 1.5;
    /**
     * What the first test of a package costs a server on top: it makes the land or the city that the others then find standing
     * (seen in the first run on eight machines: {@code reborn.ship.shown} takes 1 s in a whole run and took 46 there).
     */
    private static final Map<String, Double> OPENS = Map.of("reborn", 27.0, "town", 22.0);

    private TestShards() {
    }

    /** What is dealt out in one piece: a class's batches, or a single one. {@code place}: its package, by its first name. */
    private record Piece(String name, String place, Set<String> batches, double seconds) {
    }

    /** The 2 of {@code 2/8}, the second part of eight. */
    static int mine(String shard) {
        return Integer.parseInt(shard.substring(0, shard.indexOf('/')).strip());
    }

    /** Which batches each part gets when {@code shard} ({@code 2/8}) is one of them. {@code owner}: the class a test came from. */
    static List<Set<String>> deal(Collection<TestFunction> functions, String shard, Function<TestFunction, String> owner) throws IOException {
        int parts = Integer.parseInt(shard.substring(shard.indexOf('/') + 1).strip());
        if (mine(shard) < 1 || mine(shard) > parts)
            throw new IllegalArgumentException("No part " + shard);
        Map<String, String> classes = new TreeMap<>();
        for (TestFunction function : functions) {
            // (A batch two classes share goes with the first of them by name, whatever order they were found in.)
            classes.merge(function.batchName(), String.valueOf(owner.apply(function)), (a, b) -> a.compareTo(b) <= 0 ? a : b);
        }
        return deal(classes, seconds(), parts);
    }

    /** Which batches each part gets. {@code classes}: every batch, by name, and the class it came from. */
    static List<Set<String>> deal(Map<String, String> classes, Map<String, Double> seconds, int parts) {
        Map<String, Double> whole = new HashMap<>();
        classes.forEach((batch, type) -> whole.merge(type, seconds.getOrDefault(batch, 0.0), Double::sum));
        Map<String, Piece> pieces = new TreeMap<>();
        classes.forEach((batch, type) -> {
            String name = whole.get(type) > LONG ? type + " " + batch : type;
            Piece piece = pieces.computeIfAbsent(name, n -> new Piece(n, place(type), new HashSet<>(), 0));
            piece.batches.add(batch);
            pieces.put(name, new Piece(name, piece.place, piece.batches, piece.seconds + seconds.getOrDefault(batch, 0.0)));
        });
        List<Piece> longestFirst = new ArrayList<>(pieces.values());
        longestFirst.sort(Comparator.comparingDouble((Piece piece) -> -piece.seconds).thenComparing(Piece::name));
        List<Set<String>> dealt = new ArrayList<>();
        List<Set<String>> opened = new ArrayList<>();
        for (int i = 0; i < parts; i++) {
            dealt.add(new HashSet<>());
            opened.add(new HashSet<>());
        }
        double[] sum = new double[parts];
        for (Piece piece : longestFirst) {
            if (piece.seconds < QUICK) {
                int name = piece.name.hashCode();
                dealt.get(Math.floorMod(name ^ name >>> 16, parts)).addAll(piece.batches);
                continue;
            }
            int best = 0;
            double done = Double.MAX_VALUE;
            for (int i = 0; i < parts; i++) {
                double then = sum[i] + piece.seconds + (opened.get(i).contains(piece.place) ? 0 : OPENS.getOrDefault(piece.place, 0.0));
                if (then < done) {
                    done = then;
                    best = i;
                }
            }
            dealt.get(best).addAll(piece.batches);
            opened.get(best).add(piece.place);
            sum[best] = done;
        }
        return dealt;
    }

    /** {@code reborn} for {@code com.jayptucker.heroesevolved.reborn.ShipGameTests}. */
    private static String place(String type) {
        String[] names = type.split("\\.");
        return names.length > 4 ? names[3] : "";
    }

    private static Map<String, Double> seconds() throws IOException {
        Map<String, Double> seconds = new HashMap<>();
        try (InputStream in = TestShards.class.getResourceAsStream(SECONDS)) {
            if (in == null)
                return seconds;
            BufferedReader lines = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String line = lines.readLine(); line != null; line = lines.readLine()) {
                int space = line.indexOf(' ');
                if (space > 0 && !line.startsWith("#"))
                    seconds.put(line.substring(space + 1).strip(), Double.parseDouble(line.substring(0, space)));
            }
        }
        return seconds;
    }
}
