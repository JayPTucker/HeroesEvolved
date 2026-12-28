package com.jayptucker.heroesevolved.harness;

import net.minecraft.gametest.framework.GameTestBatchFactory;
import net.minecraft.gametest.framework.GameTestRegistry;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.gametest.framework.GameTestTicker;
import net.minecraft.gametest.framework.GlobalTestReporter;
import net.minecraft.gametest.framework.MultipleTestTracker;
import net.minecraft.gametest.framework.TestFunction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.GameTestHooks;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A game-test server that doesn't close once its tests are over ({@code tools/test.py --stay}): starting one takes far longer than
 * most tests do. It waits, asleep, for {@value #REQUEST} in its folder, takes the classes that changed into the running game
 * (tools/hot/Hot.java), and runs the tests asked for on fresh ground. What can't be changed in a running game it says in the
 * results ({@code RESTART}) and closes, and test.py starts another.
 *
 * <p>The world and every static value are left as the last run left them, so a test can pass or fail here for a reason it wouldn't
 * on a new server. It is for the many runs while something is being written, never for the last one.</p>
 */
final class TestStay {
    static final String STAY = "HEROES_TEST_STAY";
    static final String REQUEST = "test-request.txt";
    private static final long IDLE = 30 * 60_000L;
    private static final Logger LOGGER = LogManager.getLogger("TestStay");
    private static final boolean ON = System.getenv(STAY) != null;
    /** Test classes written since the server started, which the game's own list of annotations can't have. */
    private static final Set<String> NEW = new LinkedHashSet<>();

    private TestStay() {
    }

    static void tickOver(GameTestServer server, MultipleTestTracker tracker) {
        if (!ON || tracker == null || !tracker.isDone())
            return;
        GlobalTestReporter.finish();
        Path request = server.getServerDirectory().resolve(REQUEST);
        for (long since = System.currentTimeMillis(); System.currentTimeMillis() - since < IDLE; ) {
            try {
                if (Files.exists(request)) {
                    List<String> lines = Files.readAllLines(request, StandardCharsets.UTF_8);
                    Files.delete(request);
                    if (begin(server, lines))
                        return;
                    break;
                }
                Thread.sleep(40);
            } catch (InterruptedException e) {
                break;
            } catch (IOException | ReflectiveOperationException | RuntimeException | LinkageError e) {
                LOGGER.error("The next run could not begin", e);
                TestRunHarness.write("RESTART\tthe server could not begin another run: " + TestRunHarness.oneLine(e.toString()));
                break;
            }
        }
        // The tracker is still the finished run's, so vanilla now closes the server.
    }

    /** Whether the run it asks for has been set up; if not, the server is to close. */
    private static boolean begin(GameTestServer server, List<String> lines) throws IOException, ReflectiveOperationException {
        if (!lines.get(0).equals("run"))
            return false;
        TestRunHarness.again(server);
        for (int i = 1; i < lines.size(); ) {
            Path running = Path.of(lines.get(i)), compiled = Path.of(lines.get(i + 1));
            int count = Integer.parseInt(lines.get(i + 2));
            List<String> files = lines.subList(i + 3, i + 3 + count);
            i += 3 + count;
            String said = swap(running, compiled, files);
            LOGGER.info("{} changed class files: {}", count, said);
            TestRunHarness.write("SWAP\t" + said);
            if (!said.startsWith("OK")) {
                TestRunHarness.write("RESTART\t" + said.substring(said.indexOf(' ') + 1));
                return false;
            }
        }
        register();
        List<TestFunction> functions = new ArrayList<>(GameTestRegistry.getAllTestFunctions());
        TestRunHarness.pick(functions);
        GameTestTicker.SINGLETON.clear();
        set(server, "testBatches", new ArrayList<>(GameTestBatchFactory.fromTestFunction(functions, server.overworld())));
        set(server, "testTracker", null);
        return true;
    }

    private static String swap(Path running, Path compiled, List<String> files) throws IOException, ReflectiveOperationException {
        if (files.isEmpty())
            return "OK 0 0";
        Class<?> hot = Class.forName("Hot", true, ClassLoader.getSystemClassLoader());
        String said = (String) hot.getMethod("swap", Path.class, Path.class, List.class).invoke(null, running, compiled, files);
        if (!said.startsWith("OK"))
            return said;
        for (String file : files) {
            Path to = running.resolve(file);
            if (!Files.exists(to) && !file.contains("$"))
                NEW.add(file.substring(0, file.length() - ".class".length()).replace('/', '.'));
            Files.copy(compiled.resolve(file), to, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
        }
        return said;
    }

    /** Every test again, from the classes as they are now: a test may have come, gone or changed its batch or its patience. */
    private static void register() throws ReflectiveOperationException {
        for (Field field : GameTestRegistry.class.getDeclaredFields()) {
            field.setAccessible(true);
            Object held = field.get(null);
            if (held instanceof Collection<?> all) all.clear();
            else if (held instanceof Map<?, ?> all) all.clear();
        }
        Field done = GameTestHooks.class.getDeclaredField("registeredGametests");
        done.setAccessible(true);
        done.set(null, false);
        GameTestHooks.registerGametests();
        TestRunHarness.indexOwners();
        for (String name : NEW) {
            Class<?> type = Class.forName(name, false, TestStay.class.getClassLoader());
            if (!type.isAnnotationPresent(GameTestHolder.class))
                continue;
            for (Method method : Arrays.asList(type.getDeclaredMethods()))
                GameTestRegistry.register(method, Set.of());
            TestRunHarness.indexClass(name);
        }
    }

    private static void set(GameTestServer server, String name, Object value) throws ReflectiveOperationException {
        Field field = GameTestServer.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(server, value);
    }
}
