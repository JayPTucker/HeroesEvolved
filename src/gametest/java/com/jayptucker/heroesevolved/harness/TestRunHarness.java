package com.jayptucker.heroesevolved.harness;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.Util;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.gametest.framework.GlobalTestReporter;
import net.minecraft.gametest.framework.LogTestReporter;
import net.minecraft.gametest.framework.MultipleTestTracker;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.gametest.framework.TestReporter;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.GameTestHooks;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * What tools/test.py needs from a game-test server run. Test code only (src/gametest), so it never ships in the jar.
 * <ul>
 * <li><b>Picks tests.</b> If the game folder holds {@value #FILTER}, only the tests it names run. Lines are
 * {@code test <name>}, {@code class <fully.qualified.Class>} or {@code package <a.b.c>}. Everything is compiled, so no
 * helper ever has to be listed by hand, and the Gradle configuration never changes between picks. The list is narrowed
 * on {@link ServerAboutToStartEvent}, which {@code GameTestServer.initServer} posts before it splits its tests into
 * batches. With no file (the CI run), every test runs, exactly as before.</li>
 * <li><b>Writes {@value #RESULTS}:</b> one line per finished test with its class, where it failed (file and line from
 * the stack) and its message, so nobody has to read the 9 MB log. The log's own lines are unchanged.</li>
 * <li><b>Takes its share.</b> With {@value #SHARD}{@code =2/8} in the environment, only the second of eight parts of what the
 * filter left runs, so GitHub's machines (or a few servers side by side here) go through the whole suite together. Batches
 * stay whole, and are dealt out so every part takes about as long ({@link TestShards}).</li>
 * <li><b>Stays up between runs</b> when tools/test.py --stay started it ({@link TestStay}).</li>
 * <li><b>Says what took the time:</b> a {@code SPENT} line for each batch, in thousandths of a second.</li>
 * <li><b>Keeps the log short.</b> Vanilla writes the state of every test, one letter each, twenty ticks after the last
 * time: 120 of the 123 MB of a full run's log. Those lines are left out.</li>
 * <li><b>Puts the run where another was.</b> Vanilla starts the tests at a random spot up to 15 million blocks out, so a
 * test that fails only far out (a float that can't hold half a block past 8,388,608) fails in one run and not the next.
 * If the game folder holds {@value #ORIGIN} ({@code x z}), the run starts there: the level's random is seeded at the end
 * of the first tick so the two numbers vanilla draws next are that spot ({@link #seedFor}). Every finished test writes
 * an {@code AT} line with its structure position, so a CI failure's position (in its message) gives the origin to
 * replay: CI's origin = its failing test's position - this run's {@code AT} for that test + this run's origin.</li>
 * <li><b>Ends a hung shutdown.</b> Once every test has reported, vanilla's stop loop sometimes spins forever in
 * {@code ChunkMap.processUnloads} ("Saving worlds", December 2026). After {@value #GRACE_SECONDS} s the server exits
 * with the same code it would have used: the number of required tests that failed.</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class TestRunHarness {
    public static final String FILTER = "test-filter.txt";
    public static final String RESULTS = "test-results.txt";
    public static final String ORIGIN = "test-origin.txt";
    public static final String SHARD = "HEROES_TEST_SHARD";
    /** The bounds {@code GameTestServer.startTests} draws its origin between. */
    static final int ORIGIN_MIN = -14999992, ORIGIN_MAX = 14999992;
    private static long[] origin;
    private static boolean seeded;
    static final int GRACE_SECONDS = 20;
    private static final Logger LOGGER = LogManager.getLogger("TestRunHarness");

    private static Path results;
    private static final Map<String, String> OWNERS = new HashMap<>();

    private TestRunHarness() {
    }

    @SubscribeEvent
    public static void aboutToStart(ServerAboutToStartEvent event) {
        if (!(event.getServer() instanceof GameTestServer server))
            return;
        Path folder = server.getServerDirectory();
        results = folder.resolve(RESULTS);
        try {
            Files.deleteIfExists(results);
        } catch (IOException ignored) {
        }
        indexOwners();
        quietProgress();
        SPENT.clear();
        lastDone = 0;
        origin = null;
        seeded = false;
        Path originFile = folder.resolve(ORIGIN);
        if (Files.exists(originFile)) {
            try {
                String[] xz = Files.readString(originFile, StandardCharsets.UTF_8).strip().split("[\\s,]+");
                origin = new long[]{Long.parseLong(xz[0]), Long.parseLong(xz[xz.length - 1])};
            } catch (IOException | RuntimeException e) {
                LOGGER.error("Could not read {}; the origin stays random", originFile, e);
            }
        }
        try {
            pick(testFunctions(server));
        } catch (ReflectiveOperationException | IOException | RuntimeException e) {
            LOGGER.error("Could not apply the test filter; running every test", e);
            write("FILTER_ERROR\t" + oneLine(String.valueOf(e)));
        }
        TestReporter previous = currentReporter();
        GlobalTestReporter.replaceWith(new ResultsReporter(previous));
    }

    /** Takes out of the list what the filter file and this server's share leave out, and readies what stays. */
    static void pick(List<TestFunction> functions) throws IOException {
        Path filterFile = results.resolveSibling(FILTER);
        if (Files.exists(filterFile)) {
            Filter filter = Filter.read(filterFile);
            int before = functions.size();
            functions.removeIf(function -> !filter.matches(function.testName(), OWNERS.get(key(function))));
            LOGGER.info("Test filter {} kept {} of {} tests", filterFile.toAbsolutePath(), functions.size(), before);
            write("FILTER\t" + functions.size() + "\t" + before);
        }
        String shard = System.getenv(SHARD);
        if (shard != null && !shard.isBlank()) {
            int before = functions.size();
            List<Set<String>> deal = TestShards.deal(functions, shard.strip(), TestRunHarness::owner);
            Set<String> kept = deal.get(TestShards.mine(shard) - 1);
            functions.removeIf(function -> !kept.contains(function.batchName()));
            LOGGER.info("Part {} of the tests: {} of {}", shard, functions.size(), before);
            // (The deal goes with it, so whoever joins the parts sees that every server worked out the same one.)
            write("SHARD\t" + shard.strip() + "\t" + functions.size() + "\t" + before + "\t" + Integer.toHexString(deal.hashCode()));
        }
        functions.replaceAll(OpenSky::over);
        // (Found in the disk's order. In one order everywhere, what fails on one machine fails on the next, with the same --part.)
        functions.sort(Comparator.comparing(TestRunHarness::key));
        write("RUN\t" + functions.size());
    }

    /** Before a run on a server that stayed up: nothing left of what the last one wrote. */
    static void again(GameTestServer server) throws IOException {
        Files.deleteIfExists(results);
        SleepingLand.again();
        SPENT.clear();
        lastDone = 0;
        seeded = false;
    }

    /** Vanilla's progress bar, a letter for each of five thousand tests, is not worth a line of the log ({@code GameTestServer.tickServer}). */
    private static void quietProgress() {
        if (LogManager.getLogger(GameTestServer.class) instanceof org.apache.logging.log4j.core.Logger logger)
            logger.addFilter(new org.apache.logging.log4j.core.filter.AbstractFilter() {
                @Override
                public Result filter(org.apache.logging.log4j.core.LogEvent event) {
                    String said = event.getMessage().getFormattedMessage();
                    return said.startsWith("[") && said.endsWith("]") ? Result.DENY : Result.NEUTRAL;
                }
            });
    }

    /** What each batch took: the time since the test before it was over. */
    private static final Map<String, Long> SPENT = new java.util.TreeMap<>();
    private static long lastDone;

    private static void spent(GameTestInfo info) {
        long now = System.nanoTime();
        SPENT.merge(info.getTestFunction().batchName(), now - lastDone, Long::sum);
        lastDone = now;
    }

    /**
     * The end of a tick. On the first, and the first of each later run, {@code GameTestServer.startTests} is about to draw the origin
     * from the overworld's random.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void tickOver(ServerTickEvent.Post event) {
        if (!(event.getServer() instanceof GameTestServer server))
            return;
        TestStay.tickOver(server, tracker(server));
        if (lastDone == 0) lastDone = System.nanoTime();
        if (seeded || origin == null)
            return;
        seeded = true;
        long seed = seedFor(origin[0], origin[1]);
        server.overworld().random.setSeed(seed);
        LOGGER.info("Tests start at {} {} (seed {}) as {} asks; vanilla's own line below says where they really began",
                origin[0], origin[1], seed, ORIGIN);
        write("ORIGIN\t" + origin[0] + " " + origin[1]);
    }

    /**
     * A seed after which a {@code LegacyRandomSource} (the level's) draws {@code x}, then the nearest number to {@code z}
     * a whole number of chunks off it (so every test meets the same chunk borders as at {@code z}), from
     * {@code nextIntBetweenInclusive(ORIGIN_MIN, ORIGIN_MAX)}: the state after the first draw is chosen so its top 31
     * bits are x's draw (any of its 70 aliases), and its free low 17 bits searched for the second draw.
     */
    static long seedFor(long x, long z) {
        final long mult = 0x5DEECE66DL, add = 0xBL, mask = (1L << 48) - 1;
        final long bound = (long) ORIGIN_MAX - ORIGIN_MIN + 1, vx = x - ORIGIN_MIN, vz = z - ORIGIN_MIN;
        long inverse = 1;
        for (int i = 0; i < 6; i++) inverse = inverse * (2 - mult * inverse) & mask; // Newton's step: mult * inverse = 1 mod 2^48
        long best = -1, bestOff = Long.MAX_VALUE;
        for (long r1 = vx; r1 - vx + bound - 1 <= Integer.MAX_VALUE; r1 += bound)
            for (long low = 0; low < 1L << 17; low++) {
                long s1 = r1 << 17 | low, s2 = s1 * mult + add & mask;
                long r2 = s2 >>> 17, m = r2 % bound;
                if (r2 - m + bound - 1 > Integer.MAX_VALUE) continue;
                long off = Math.abs(m - vz);
                if (off % 16 != 0) continue;
                if (off < bestOff) {
                    bestOff = off;
                    best = (s1 - add) * inverse & mask;
                    if (off == 0) return best ^ mult;
                }
            }
        return best ^ mult;
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) {
        if (!(event.getServer() instanceof GameTestServer server))
            return;
        MultipleTestTracker tracker = tracker(server);
        if (tracker == null || !tracker.isDone())
            return;
        int failed = tracker.getFailedRequiredCount();
        Thread watchdog = new Thread(() -> {
            try {
                Thread.sleep(GRACE_SECONDS * 1000L);
            } catch (InterruptedException e) {
                return;
            }
            LOGGER.warn("The game-test server is still shutting down {} s after every test reported (the known hang in "
                    + "ChunkMap.processUnloads). Exiting with {} failed required test(s).", GRACE_SECONDS, failed);
            write("HUNG_SHUTDOWN\t" + GRACE_SECONDS);
            LogManager.shutdown();
            Runtime.getRuntime().halt(failed);
        }, "Heroes test shutdown watchdog");
        watchdog.setDaemon(true);
        watchdog.start();
    }

    // ---- the list, the owners and the reporter ----

    @SuppressWarnings("unchecked")
    private static List<TestFunction> testFunctions(GameTestServer server) throws ReflectiveOperationException {
        Field field = GameTestServer.class.getDeclaredField("testFunctions");
        field.setAccessible(true);
        return (List<TestFunction>) field.get(server);
    }

    private static MultipleTestTracker tracker(GameTestServer server) {
        try {
            Field field = GameTestServer.class.getDeclaredField("testTracker");
            field.setAccessible(true);
            return (MultipleTestTracker) field.get(server);
        } catch (ReflectiveOperationException e) {
            LOGGER.warn("Could not read the test tracker; no shutdown watchdog", e);
            return null;
        }
    }

    private static TestReporter currentReporter() {
        try {
            Field field = GlobalTestReporter.class.getDeclaredField("DELEGATE");
            field.setAccessible(true);
            return (TestReporter) field.get(null);
        } catch (ReflectiveOperationException e) {
            return new LogTestReporter();
        }
    }

    /**
     * Which class each test came from, by its batch and the name the registry gives it (see GameTestRegistry.turnMethodIntoTestFunction).
     * The classes are gone through by name: they are found in the order the disk lists them, which is another on another machine, and two
     * classes can have a test of the same name.
     */
    static void indexOwners() {
        OWNERS.clear();
        String holder = GameTestHolder.class.getName();
        ModList.get().getAllScanData().stream()
                .flatMap(data -> data.getAnnotations().stream())
                .filter(annotation -> annotation.annotationType().getClassName().equals(holder))
                .map(annotation -> annotation.clazz().getClassName())
                .distinct()
                .sorted()
                .forEach(TestRunHarness::indexClass);
    }

    static void indexClass(String className) {
        Class<?> type;
        try {
            type = Class.forName(className, false, TestRunHarness.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError e) {
            return;
        }
        for (Method method : type.getDeclaredMethods()) {
            if (method.isAnnotationPresent(GameTest.class)) {
                GameTest test = method.getAnnotation(GameTest.class);
                String prefix = GameTestHooks.prefixGameTestTemplate(method) ? type.getSimpleName().toLowerCase(Locale.ROOT) + "." : "";
                OWNERS.put(key(test.batch(), prefix + method.getName()), className);
                if (!test.template().isEmpty())
                    OWNERS.putIfAbsent(key(test.batch(), method.getName()), className);
            } else if (method.isAnnotationPresent(GameTestGenerator.class) && Modifier.isStatic(method.getModifiers())
                    && method.getParameterCount() == 0) {
                try {
                    method.setAccessible(true);
                    if (method.invoke(null) instanceof Collection<?> made)
                        for (Object function : made)
                            if (function instanceof TestFunction f)
                                OWNERS.put(key(f), className);
                } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
                    // A generator that can't run twice is matched by name only.
                }
            }
        }
    }

    private static String key(String batch, String name) {
        return batch + " " + name.toLowerCase(Locale.ROOT);
    }

    private static String key(TestFunction function) {
        return key(function.batchName(), function.testName());
    }

    private static String owner(TestFunction function) {
        return OWNERS.getOrDefault(key(function), "");
    }

    static String oneLine(String text) {
        return text == null ? "" : text.replace('\t', ' ').replace("\r", "").replace('\n', ' ');
    }

    static synchronized void write(String line) {
        if (results == null)
            return;
        try {
            Files.writeString(results, line + "\n", StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            LOGGER.warn("Could not write {}", results, e);
        }
    }

    private record ResultsReporter(TestReporter delegate) implements TestReporter {
        @Override
        public void onTestFailed(GameTestInfo info) {
            delegate.onTestFailed(info);
            at(info);
            Throwable error = info.getError();
            String owner = owner(info.getTestFunction());
            write(String.join("\t", "FAIL", info.getTestName(), info.isRequired() ? "required" : "optional", owner,
                    where(error, owner), oneLine(error == null ? "" : Util.describeError(error))));
        }

        @Override
        public void onTestSuccess(GameTestInfo info) {
            delegate.onTestSuccess(info);
            at(info);
            write(String.join("\t", "PASS", info.getTestName(), info.isRequired() ? "required" : "optional",
                    owner(info.getTestFunction())));
        }

        private static void at(GameTestInfo info) {
            spent(info);
            var pos = info.getStructureBlockPos();
            if (pos != null) write("AT\t" + info.getTestName() + "\t" + pos.getX() + " " + pos.getY() + " " + pos.getZ());
        }

        @Override
        public void finish() {
            delegate.finish();
            SPENT.forEach((batch, nanos) -> write("SPENT\t" + batch + "\t" + nanos / 1_000_000));
            write("DONE");
        }

        /** The test's own line, then the first line of ours the error came from if that's elsewhere: "Class:line Class:line". */
        private static String where(Throwable error, String owner) {
            if (error == null)
                return "";
            Set<String> places = new LinkedHashSet<>();
            List<StackTraceElement> ours = new ArrayList<>();
            for (Throwable t = error; t != null && ours.isEmpty(); t = t.getCause())
                for (StackTraceElement frame : t.getStackTrace())
                    if (frame.getClassName().startsWith("com.jayptucker.") && !frame.getClassName().startsWith(TestRunHarness.class.getName()))
                        ours.add(frame);
            for (StackTraceElement frame : ours)
                if (!owner.isEmpty() && frame.getClassName().startsWith(owner)) {
                    places.add(place(frame));
                    break;
                }
            if (!ours.isEmpty())
                places.add(place(ours.get(0)));
            return String.join(" ", places);
        }

        private static String place(StackTraceElement frame) {
            String type = frame.getClassName();
            int inner = type.indexOf('$');
            return (inner < 0 ? type : type.substring(0, inner)) + ":" + frame.getLineNumber();
        }
    }

    /** The lines of test-filter.txt. */
    private record Filter(Set<String> tests, Set<String> classes, List<String> packages) {
        static Filter read(Path file) throws IOException {
            Set<String> tests = new LinkedHashSet<>();
            Set<String> classes = new LinkedHashSet<>();
            List<String> packages = new ArrayList<>();
            for (String raw : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                String line = raw.strip();
                int space = line.indexOf(' ');
                if (line.isEmpty() || line.startsWith("#") || space < 0)
                    continue;
                String kind = line.substring(0, space);
                String value = line.substring(space + 1).strip();
                switch (kind) {
                    case "test" -> tests.add(value.toLowerCase(Locale.ROOT));
                    case "class" -> classes.add(value);
                    case "package" -> packages.add(value + ".");
                    default -> LOGGER.warn("Ignoring test filter line '{}'", line);
                }
            }
            return new Filter(tests, classes, packages);
        }

        boolean matches(String testName, String owner) {
            if (tests.contains(testName.toLowerCase(Locale.ROOT)))
                return true;
            if (owner == null)
                return false;
            if (classes.contains(owner))
                return true;
            for (String prefix : packages)
                if (owner.startsWith(prefix))
                    return true;
            return false;
        }
    }
}
