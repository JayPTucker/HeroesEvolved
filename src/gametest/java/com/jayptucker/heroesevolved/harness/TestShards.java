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
import java.util.function.Predicate;

/**
 * Deals a run's tests out to several servers, each of which works out the same deal by itself. A batch is never split (its tests
 * may lean on each other), and the longest are dealt first, each to whoever has the least so far. How long a batch takes is read
 * from {@value #SECONDS}, which {@code tools/test.py --times} rewrites from a run's own results; a batch it doesn't name counts by
 * its number of tests. A stale file only makes the parts uneven: every test is always in exactly one of them.
 */
final class TestShards {
    static final String SECONDS = "/heroes-test-seconds.txt";
    /** What a batch nobody has timed takes, and each test in it. */
    private static final double BATCH = .1, TEST = .05;

    private TestShards() {
    }

    /** The tests that are not in part {@code shard}, written {@code 2/8} (the second of eight). */
    static Predicate<TestFunction> others(Collection<TestFunction> functions, String shard) throws IOException {
        String[] of = shard.split("/");
        int mine = Integer.parseInt(of[0].strip()), parts = Integer.parseInt(of[1].strip());
        if (mine < 1 || mine > parts)
            throw new IllegalArgumentException("No part " + shard);
        Map<String, Integer> tests = new TreeMap<>();
        for (TestFunction function : functions)
            tests.merge(function.batchName(), 1, Integer::sum);
        Set<String> kept = deal(tests, seconds(), parts).get(mine - 1);
        return function -> !kept.contains(function.batchName());
    }

    /** Which batches each part gets. {@code tests}: how many tests each batch has. */
    static List<Set<String>> deal(Map<String, Integer> tests, Map<String, Double> seconds, int parts) {
        Map<String, Double> takes = new HashMap<>();
        tests.forEach((batch, count) -> takes.put(batch, seconds.getOrDefault(batch, BATCH + TEST * count)));
        List<String> longestFirst = new ArrayList<>(tests.keySet());
        longestFirst.sort(Comparator.comparingDouble((String batch) -> -takes.get(batch)).thenComparing(Comparator.naturalOrder()));
        List<Set<String>> dealt = new ArrayList<>();
        for (int i = 0; i < parts; i++)
            dealt.add(new HashSet<>());
        double[] sum = new double[parts];
        for (String batch : longestFirst) {
            int least = 0;
            for (int i = 1; i < parts; i++)
                if (sum[i] < sum[least])
                    least = i;
            dealt.get(least).add(batch);
            sum[least] += takes.get(batch);
        }
        return dealt;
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
