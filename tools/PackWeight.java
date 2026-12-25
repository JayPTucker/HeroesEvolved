import jdk.jfr.consumer.RecordedClass;
import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordedFrame;
import jdk.jfr.consumer.RecordedObject;
import jdk.jfr.consumer.RecordingFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Which mod a game's time went to, from the flight recordings {@code uitest/PackPerf} makes:
 * {@code java tools/PackWeight.java <recording.jfr>... [--top 20] [--mod <id>] [--apart src/uitest/java]} ({@code --apart}: the drivers'
 * own classes are not counted as the mod's).
 *
 * <p>A sample belongs to the innermost mod in it ("own"): vanilla's own code called by a mod counts as that mod's, and a mixin's
 * handler inside a vanilla class counts as the mod's that put it there. "In it" counts every sample a mod is anywhere in.
 * {@code --mod} shows where one mod's own samples are.
 */
public class PackWeight {
    /** Not mods: the game itself, its loader, and what everything is built on. */
    private static final Set<String> GAME = Set.of("minecraft", "neoforge", "", "fml_loader", "fml_core", "fml_earlydisplay", "cpw.mods.bootstraplauncher", "cpw.mods.modlauncher", "cpw.mods.securejarhandler",
            "fml_javafmllanguage", "net.neoforged.bus", "mixinextras.neoforge", "MixinExtras", "org.spongepowered.mixin", "datafixerupper", "com.google.gson", "com.google.common", "org.joml", "it.unimi.dsi.fastutil", "brigadier", "authlib", "logging",
            "org.apache.logging.log4j", "org.apache.logging.log4j.core", "org.slf4j", "com.electronwill.nightconfig.core", "com.electronwill.nightconfig.toml", "org.objectweb.asm", "org.objectweb.asm.tree", "coremods", "accesstransformers");
    private static final Pattern MERGED = Pattern.compile("\\$[a-z]{3}\\d{3}\\$([a-z][a-z0-9_]+)\\$"), NAMED = Pattern.compile("^([a-z][a-z0-9_]+)\\$");

    private static final Pattern AROUND = Pattern.compile("^(wrap|redirect|modify|mixinextras)");

    /** The drivers that ran the game: in the check's jar, and in nobody's pack. */
    private static final Set<String> TESTS = new HashSet<>();
    private static final Map<RecordedClass, String> OF = new HashMap<>();
    private static String module(RecordedClass c) {
        return OF.computeIfAbsent(c, k -> {
            RecordedObject pack = k.hasField("package") ? k.getValue("package") : null;
            RecordedObject module = pack == null ? null : pack.getValue("module");
            String name = module == null ? "" : module.getString("name");
            return name == null ? "" : name;
        });
    }

    private static String mod(RecordedFrame f, Set<String> known) {
        String in = module(f.getMethod().getType()), method = f.getMethod().getName();
        if (!TESTS.isEmpty() && in.equals("heroesevolved") && TESTS.contains(f.getMethod().getType().getName().replaceAll("^.*\\.|\\$.*$", ""))) return "(the test)";
        if (in.startsWith("java.") || in.startsWith("jdk.") || in.startsWith("org.lwjgl")) return null;
        Matcher m = MERGED.matcher(method);
        if (m.find()) return m.group(1);
        m = NAMED.matcher(method);
        if (m.find() && known.contains(m.group(1))) return m.group(1);
        return GAME.contains(in) ? null : in;
    }

    public static void main(String[] args) throws Exception {
        int top = 25;
        String only = null;
        List<String> files = new ArrayList<>();
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("--top")) top = Integer.parseInt(args[++i]);
            else if (args[i].equals("--mod")) only = args[++i];
            else if (args[i].equals("--apart")) try (var tests = Files.walk(Path.of(args[++i]))) { tests.map(f -> f.getFileName().toString()).filter(f -> f.endsWith(".java")).forEach(f -> TESTS.add(f.replace(".java", ""))); }
            else files.add(args[i]);
        }
        Set<String> known = new HashSet<>();
        List<RecordedEvent> events = new ArrayList<>();
        long alloc = 0;
        Map<String, Double> cpu = new HashMap<>();
        Set<Long> seconds = new HashSet<>();
        Set<Long> seen = new HashSet<>();
        Map<String, Long> allocated = new HashMap<>();
        for (String from : files) try (var file = new RecordingFile(Path.of(from))) {
            while (file.hasMoreEvents()) {
                RecordedEvent e = file.readEvent();
                String type = e.getEventType().getName();
                if (type.equals("jdk.ThreadCPULoad") && e.getThread() != null) { cpu.merge(e.getThread().getJavaName() == null ? "" + e.getThread().getOSName() : e.getThread().getJavaName().replaceAll("[-#]?\\d+$", ""), (double) e.getFloat("user") + e.getFloat("system"), Double::sum); seconds.add(e.getStartTime().getEpochSecond()); continue; }
                boolean sample = type.equals("jdk.ExecutionSample") || type.equals("jdk.NativeMethodSample");
                if (!sample && !type.equals("jdk.ObjectAllocationSample") || e.getStackTrace() == null) continue;
                events.add(e);
                for (RecordedFrame f : e.getStackTrace().getFrames()) if (f.isJavaFrame()) known.add(module(f.getMethod().getType()));
            }
        }
        Map<String, Integer> threads = new HashMap<>();
        Map<String, Map<String, Integer>> own = new HashMap<>(), in = new HashMap<>();
        Map<String, Integer> where = new HashMap<>();
        for (RecordedEvent e : events) {
            String mine = null;
            Set<String> all = new HashSet<>();
            StringBuilder path = new StringBuilder();
            int told = 0;
            boolean deeper = false;
            for (RecordedFrame f : e.getStackTrace().getFrames()) {
                if (!f.isJavaFrame()) continue;
                String m = mod(f, known);
                // (A handler wrapped round the game's own call is not what that call costs.)
                if (m != null) { all.add(m); if (mine == null && !(deeper && AROUND.matcher(f.getMethod().getName()).find())) mine = m; }
                else if (module(f.getMethod().getType()).equals("minecraft")) deeper = true;
                if (only != null && told < 9 && (told > 0 || m != null)) { path.append(told++ == 0 ? "" : " < ").append(f.getMethod().getType().getName().replaceAll(".*\\.", "")).append('.').append(f.getMethod().getName()); }
            }
            if (mine == null) mine = "(the game itself)";
            if (e.getEventType().getName().equals("jdk.ObjectAllocationSample")) { if (e.getThread() == null || seen.add(e.getThread().getId())) continue; long w = e.getLong("weight"); alloc += w; allocated.merge(mine, w, Long::sum); continue; }
            var thread = e.getThread("sampledThread");
            String name = thread == null || thread.getJavaName() == null ? "other" : thread.getJavaName();
            name = name.equals("Render thread") || name.equals("Server thread") ? name : "all others";
            // (Waiting for the next tick or frame is no work.)
            String leaf = e.getStackTrace().getFrames().get(0).getMethod().getName();
            if (e.getEventType().getName().equals("jdk.NativeMethodSample") && (!name.equals("Render thread") || leaf.matches("park|sleep.*|wait.*|accept.*|poll.*|glfwWaitEvents.*|nglfw.*"))) continue;
            for (String t : List.of(name, "every thread")) {
                threads.merge(t, 1, Integer::sum);
                own.computeIfAbsent(t, k -> new HashMap<>()).merge(mine, 1, Integer::sum);
                for (String m : all) in.computeIfAbsent(t, k -> new HashMap<>()).merge(m, 1, Integer::sum);
            }
            if (mine.equals(only)) where.merge(name + ": " + path, 1, Integer::sum);
        }
        if (only != null) {
            int most = top;
            where.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(most).forEach(e -> System.out.println(e.getValue() + "  " + e.getKey()));
            return;
        }
        for (String t : List.of("Render thread", "Server thread", "all others", "every thread")) {
            int n = threads.getOrDefault(t, 0);
            if (n == 0) continue;
            System.out.println("== " + t + ": " + n + " samples");
            StringBuilder line = new StringBuilder();
            own.get(t).entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(top).forEach(e -> line.append(String.format(Locale.ROOT, "%s %.1f%% (in it %.0f%%), ", e.getKey(), 100.0 * e.getValue() / n, 100.0 * in.getOrDefault(t, Map.of()).getOrDefault(e.getKey(), 0) / n)));
            System.out.println(line);
        }
        // (A thread's first sample carries everything it made before the recording began: left out.)
        StringBuilder busy = new StringBuilder("== processor cores in use, by thread: ");
        int cores = Runtime.getRuntime().availableProcessors(), n1 = Math.max(1, seconds.size());
        busy.append(String.format(Locale.ROOT, "all %.2f; ", cpu.values().stream().mapToDouble(d -> d).sum() * cores / n1));
        cpu.entrySet().stream().sorted((a, b) -> Double.compare(b.getValue(), a.getValue())).limit(14).forEach(e -> busy.append(String.format(Locale.ROOT, "%s %.2f, ", e.getKey(), e.getValue() * cores / n1)));
        if (!cpu.isEmpty()) System.out.println(busy);
        long all = alloc;
        StringBuilder line = new StringBuilder("== allocated, about " + (alloc >> 20) + " MB: ");
        allocated.entrySet().stream().sorted((a, b) -> Long.compare(b.getValue(), a.getValue())).limit(top).forEach(e -> line.append(String.format(Locale.ROOT, "%s %.1f%%, ", e.getKey(), 100.0 * e.getValue() / all)));
        System.out.println(line);
    }
}
