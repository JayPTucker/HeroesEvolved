import com.sun.tools.attach.VirtualMachine;
import jdk.internal.org.objectweb.asm.ClassReader;
import jdk.internal.org.objectweb.asm.ClassWriter;
import jdk.internal.org.objectweb.asm.Opcodes;
import jdk.internal.org.objectweb.asm.Type;
import jdk.internal.org.objectweb.asm.tree.AbstractInsnNode;
import jdk.internal.org.objectweb.asm.tree.AnnotationNode;
import jdk.internal.org.objectweb.asm.tree.ClassNode;
import jdk.internal.org.objectweb.asm.tree.FieldInsnNode;
import jdk.internal.org.objectweb.asm.tree.FieldNode;
import jdk.internal.org.objectweb.asm.tree.FrameNode;
import jdk.internal.org.objectweb.asm.tree.InsnList;
import jdk.internal.org.objectweb.asm.tree.InsnNode;
import jdk.internal.org.objectweb.asm.tree.JumpInsnNode;
import jdk.internal.org.objectweb.asm.tree.LabelNode;
import jdk.internal.org.objectweb.asm.tree.MethodInsnNode;
import jdk.internal.org.objectweb.asm.tree.MethodNode;
import jdk.internal.org.objectweb.asm.tree.TryCatchBlockNode;
import jdk.internal.org.objectweb.asm.util.Textifier;
import jdk.internal.org.objectweb.asm.util.TraceMethodVisitor;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.instrument.ClassDefinition;
import java.lang.instrument.Instrumentation;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

/**
 * Puts changed code into a game that is running, and asks it questions. A Java agent for development only: tools/gamekit.py
 * compiles it, tools/test.py --stay, tools/preview.py --stay and tools/live.py use it, and it is never in the mod's jar.
 *
 * <p><b>Changed code.</b> {@link #swap} gives loaded classes their new bodies. An ordinary Java can only change what is inside a
 * method; JetBrains' Java (-XX:+AllowEnhancedClassRedefinition) also takes new methods, fields and lambdas. What neither can do is
 * run again what ran when a class was loaded, so a change there is refused, with the reason, and the caller starts the game afresh:
 * a class's static values, a mixin, an event listener come or gone, a new package.</p>
 *
 * <p><b>The same preview again</b> (tools/preview.py --stay). A preview's driver keeps everything in static fields and ends by closing
 * the game. Given {@code again=<folder of the drivers' classes>}, the agent readies each driver as it loads: its listeners do nothing
 * while {@code PreviewQuiet.over} is set, and {@link #again} puts all its static values back as if it had only just been loaded.</p>
 *
 * <p><b>Questions</b> (tools/live.py): {@code ask} reads a static field or calls a static method, {@code run} runs a class written for
 * the occasion on the game's own thread. Both answer into a file the caller prints.</p>
 */
public final class Hot {
    private static volatile Instrumentation inst;

    private Hot() {
    }

    // ---- getting in ----

    public static void premain(String args, Instrumentation instrumentation) {
        begin(instrumentation);
        if (args != null && args.startsWith("again=")) {
            drivers = Path.of(args.substring("again=".length()));
            inst.addTransformer(new Drivers(), false);
        }
    }

    /** {@code args}: a file whose lines are the answer's file, the command and its arguments. */
    public static void agentmain(String args, Instrumentation instrumentation) throws Exception {
        begin(instrumentation);
        List<String> lines = Files.readAllLines(Path.of(args), StandardCharsets.UTF_8);
        Path answer = Path.of(lines.get(0));
        String said;
        try {
            said = switch (lines.get(1)) {
                case "swap" -> swap(Path.of(lines.get(2)), Path.of(lines.get(3)), lines.subList(4, lines.size()));
                case "ask" -> onGame(lines.get(2), () -> ask(lines.subList(3, lines.size())));
                case "run" -> run(lines.get(2), Path.of(lines.get(3)), lines.get(4), lines.get(5));
                default -> "No such command: " + lines.get(1);
            };
        } catch (Throwable t) {
            said = trace(t);
        }
        Path whole = answer.resolveSibling(answer.getFileName() + ".part");
        Files.writeString(whole, said + "\n", StandardCharsets.UTF_8);
        Files.move(whole, answer, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    }

    /** {@code java -jar hot.jar <pid> <command file>} */
    public static void main(String[] args) throws Exception {
        VirtualMachine machine = VirtualMachine.attach(args[0]);
        try {
            machine.loadAgent(Path.of(Hot.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toString(), args[1]);
        } finally {
            machine.detach();
        }
    }

    private static void begin(Instrumentation instrumentation) {
        if (inst != null)
            return;
        inst = instrumentation;
        // The JDK's own copy of ASM, so that nothing has to be found on a game's class path.
        Set<Module> me = Set.of(Hot.class.getModule());
        String asm = "jdk.internal.org.objectweb.asm";
        inst.redefineModule(Object.class.getModule(), Set.of(), Map.of(asm, me, asm + ".tree", me, asm + ".util", me), Map.of(), Set.of(), Map.of());
    }

    // ---- changed code ----

    /**
     * Gives the running game the classes that changed. {@code before} is the class folder it was started from, {@code after} the
     * newly compiled one, {@code files} paths of class files in them ({@code com/jayptucker/.../Name.class}).
     *
     * @return {@code OK <n> <m>} (n classes changed, m new ones it will load by itself), or {@code RESTART <why>}, when nothing was changed
     */
    public static String swap(Path before, Path after, List<String> files) {
        try {
            Map<String, Class<?>> loaded = new HashMap<>();
            for (Class<?> type : inst.getAllLoadedClasses())
                if (type.getName().startsWith("com.jayptucker.") || type.getName().startsWith("othermod."))
                    loaded.put(type.getName().replace('.', '/') + ".class", type);
            List<ClassDefinition> definitions = new ArrayList<>();
            int fresh = 0;
            for (String file : files) {
                Path was = before.resolve(file), is = after.resolve(file);
                if (!Files.exists(is))
                    continue;
                byte[] now = Files.readAllBytes(is);
                if (!Files.exists(was)) {
                    if (!Files.isDirectory(was.getParent()))
                        return "RESTART " + name(file) + " is in a new package";
                    if (listens(read(now)))
                        return "RESTART " + name(file) + " is a new event subscriber";
                    fresh++;
                    continue;
                }
                byte[] then = Files.readAllBytes(was);
                if (Arrays.equals(then, now))
                    continue;
                ClassNode old = read(then), young = read(now);
                // Asked of a class that isn't loaded yet too: a mixin never shows as loaded, but it has been applied.
                if (mixin(old) || mixin(young))
                    return "RESTART " + name(file) + " is a mixin";
                Class<?> type = loaded.get(file);
                if (type == null)
                    continue;
                // (A preview's driver starts from nothing each time, so what it works out as it loads may change.)
                String why = cannot(old, young, drivers != null && Files.exists(drivers.resolve(file)));
                if (why != null)
                    return "RESTART " + name(file) + ": " + why;
                definitions.add(new ClassDefinition(type, now));
            }
            if (!definitions.isEmpty())
                inst.redefineClasses(definitions.toArray(ClassDefinition[]::new));
            return "OK " + definitions.size() + " " + fresh;
        } catch (UnsupportedOperationException | LinkageError e) {
            return "RESTART this Java can't change that in a running game (" + e.getMessage() + ")";
        } catch (Throwable t) {
            return "RESTART the change failed: " + t;
        }
    }

    /** Why a loaded class can't simply be given its new code; null if it can. */
    private static String cannot(ClassNode old, ClassNode young, boolean driver) {
        if (!old.superName.equals(young.superName) || !old.interfaces.equals(young.interfaces))
            return "it extends or implements something else";
        if (!listeners(old).equals(listeners(young)))
            return "an event listener came, went or changed its event";
        if (!driver && !atLoad(old).equals(atLoad(young)))
            return "what it works out as it loads changed (a static value)";
        return null;
    }

    private static ClassNode read(byte[] bytes) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, ClassReader.SKIP_DEBUG);
        return node;
    }

    private static String name(String file) {
        String path = file.substring(0, file.length() - ".class".length());
        return path.substring(path.lastIndexOf('/') + 1);
    }

    private static List<AnnotationNode> annotations(List<AnnotationNode> seen, List<AnnotationNode> hidden) {
        List<AnnotationNode> all = new ArrayList<>();
        if (seen != null) all.addAll(seen);
        if (hidden != null) all.addAll(hidden);
        return all;
    }

    private static boolean mixin(ClassNode node) {
        return annotations(node.visibleAnnotations, node.invisibleAnnotations).stream().anyMatch(a -> a.desc.equals("Lorg/spongepowered/asm/mixin/Mixin;"));
    }

    private static boolean listens(ClassNode node) {
        return annotations(node.visibleAnnotations, node.invisibleAnnotations).stream().anyMatch(a -> a.desc.endsWith("/EventBusSubscriber;"));
    }

    private static Set<String> listeners(ClassNode node) {
        Set<String> found = new TreeSet<>();
        for (MethodNode method : node.methods)
            for (AnnotationNode a : annotations(method.visibleAnnotations, method.invisibleAnnotations))
                if (a.desc.endsWith("/SubscribeEvent;"))
                    found.add(method.name + method.desc + (a.values == null ? "" : Arrays.deepToString(a.values.toArray())));
        return found;
    }

    /**
     * Everything the class runs as it loads: its static initialiser, and the methods and lambdas of its own that this calls, however
     * deep. (Not the fields' own constants: javac writes those into whoever uses them, and compiles them all again.)
     */
    private static Map<String, String> atLoad(ClassNode node) {
        Map<String, String> code = new LinkedHashMap<>();
        for (MethodNode method : atLoadMethods(node))
            code.put(method.name + method.desc, text(method));
        return code;
    }

    private static List<MethodNode> atLoadMethods(ClassNode node) {
        Map<String, MethodNode> methods = new HashMap<>();
        for (MethodNode method : node.methods)
            methods.put(method.name + method.desc, method);
        List<MethodNode> run = new ArrayList<>();
        List<String> next = new ArrayList<>(List.of("<clinit>()V"));
        Set<String> seen = new HashSet<>(next);
        while (!next.isEmpty()) {
            MethodNode method = methods.get(next.remove(next.size() - 1));
            if (method == null)
                continue;
            run.add(method);
            for (AbstractInsnNode insn : method.instructions)
                if (insn instanceof MethodInsnNode call && call.owner.equals(node.name) && seen.add(call.name + call.desc))
                    next.add(call.name + call.desc);
        }
        return run;
    }

    private static String text(MethodNode method) {
        Textifier printer = new Textifier();
        TraceMethodVisitor visitor = new TraceMethodVisitor(printer);
        method.accept(visitor);
        StringWriter out = new StringWriter();
        printer.print(new PrintWriter(out, true));
        return out.toString();
    }

    // ---- a preview's drivers, over again ----

    private static final String AGAIN = "heroes$again", OVER = "com/jayptucker/heroesevolved/uitest/PreviewQuiet", STOP = OVER + "$Over",
            STAY = "com/jayptucker/heroesevolved/uitest/PreviewStay";
    /** The compiled drivers. */
    private static volatile Path drivers;

    private static final class Drivers implements java.lang.instrument.ClassFileTransformer {
        @Override
        public byte[] transform(ClassLoader loader, String name, Class<?> redefined, java.security.ProtectionDomain domain, byte[] bytes) {
            // (Classes put in later by swap come through here too, and must be given the same.)
            if (name == null || !name.startsWith("com/jayptucker/") || name.startsWith(OVER) || name.startsWith(STAY) || !Files.exists(drivers.resolve(name + ".class")))
                return null;
            try {
                return ready(bytes);
            } catch (Throwable t) {
                System.out.println("HOT could not ready " + name + ": " + t);
                return null;
            }
        }
    }

    private static byte[] ready(byte[] bytes) {
        ClassReader reader = new ClassReader(bytes);
        ClassNode node = new ClassNode();
        reader.accept(node, ClassReader.EXPAND_FRAMES);
        if ((node.access & (Opcodes.ACC_INTERFACE | Opcodes.ACC_ENUM)) != 0)
            return null;
        if (listens(node))
            for (MethodNode method : node.methods)
                if (method.desc.endsWith(")V") && annotations(method.visibleAnnotations, method.invisibleAnnotations).stream().anyMatch(a -> a.desc.endsWith("/SubscribeEvent;")))
                    stopsWhenOver(node, method);
        again(node);
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    /** {@code if (PreviewQuiet.over) return;} before a listener's own code, and the end of the run caught around it. */
    private static void stopsWhenOver(ClassNode node, MethodNode method) {
        List<Object> locals = new ArrayList<>();
        if ((method.access & Opcodes.ACC_STATIC) == 0)
            locals.add(node.name);
        for (Type type : Type.getArgumentTypes(method.desc))
            locals.add(switch (type.getSort()) {
                case Type.BOOLEAN, Type.BYTE, Type.CHAR, Type.SHORT, Type.INT -> Opcodes.INTEGER;
                case Type.FLOAT -> Opcodes.FLOAT;
                case Type.LONG -> Opcodes.LONG;
                case Type.DOUBLE -> Opcodes.DOUBLE;
                default -> type.getInternalName();
            });
        Object[] given = locals.toArray();
        LabelNode own = new LabelNode(), end = new LabelNode(), caught = new LabelNode();
        InsnList before = new InsnList();
        before.add(new FieldInsnNode(Opcodes.GETSTATIC, OVER, "over", "Z"));
        before.add(new JumpInsnNode(Opcodes.IFEQ, own));
        before.add(new InsnNode(Opcodes.RETURN));
        before.add(own);
        before.add(new FrameNode(Opcodes.F_NEW, given.length, given, 0, null));
        before.add(new InsnNode(Opcodes.NOP));
        method.instructions.insert(before);
        InsnList after = new InsnList();
        after.add(end);
        after.add(caught);
        after.add(new FrameNode(Opcodes.F_NEW, given.length, given, 1, new Object[]{STOP}));
        after.add(new InsnNode(Opcodes.POP));
        after.add(new InsnNode(Opcodes.RETURN));
        method.instructions.add(after);
        method.tryCatchBlocks.add(new TryCatchBlockNode(own, end, caught, STOP));
    }

    /** A copy of the static initialiser that can be called again, with every static field emptied first. */
    private static void again(ClassNode node) {
        MethodNode first = null;
        for (MethodNode method : node.methods)
            if (method.name.equals("<clinit>"))
                first = method;
        MethodNode copy = new MethodNode(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC | Opcodes.ACC_SYNTHETIC, AGAIN, "()V", null, null);
        InsnList empty = new InsnList();
        for (FieldNode field : node.fields) {
            if ((field.access & Opcodes.ACC_STATIC) == 0 || field.value != null)
                continue;
            field.access &= ~Opcodes.ACC_FINAL;
            empty.add(new InsnNode(switch (field.desc.charAt(0)) {
                case 'J' -> Opcodes.LCONST_0;
                case 'F' -> Opcodes.FCONST_0;
                case 'D' -> Opcodes.DCONST_0;
                case 'L', '[' -> Opcodes.ACONST_NULL;
                default -> Opcodes.ICONST_0;
            }));
            empty.add(new FieldInsnNode(Opcodes.PUTSTATIC, node.name, field.name, field.desc));
        }
        if (first == null) {
            copy.instructions.add(empty);
            copy.instructions.add(new InsnNode(Opcodes.RETURN));
        } else {
            first.accept(copy);
            copy.instructions.insert(empty);
        }
        node.methods.add(copy);
    }

    /** Every driver that has been loaded, as it was before it had done anything: those another one's start leans on come first. */
    public static String again() throws Exception {
        Map<String, Class<?>> loaded = new java.util.TreeMap<>();
        for (Class<?> type : inst.getAllLoadedClasses())
            if (Files.exists(drivers.resolve(type.getName().replace('.', '/') + ".class")))
                loaded.put(type.getName().replace('.', '/'), type);
        Set<String> done = new HashSet<>();
        int[] count = {0};
        for (String name : loaded.keySet())
            again(name, loaded, done, count);
        return "OK " + count[0];
    }

    private static void again(String name, Map<String, Class<?>> loaded, Set<String> done, int[] count) throws Exception {
        if (!loaded.containsKey(name) || !done.add(name))
            return;
        ClassNode node = read(Files.readAllBytes(drivers.resolve(name + ".class")));
        for (MethodNode method : atLoadMethods(node))
            for (AbstractInsnNode insn : method.instructions) {
                if (insn instanceof MethodInsnNode call) again(call.owner, loaded, done, count);
                else if (insn instanceof FieldInsnNode field) again(field.owner, loaded, done, count);
            }
        Class<?> type = loaded.get(name);
        open(type);
        try {
            Method again = type.getDeclaredMethod(AGAIN);
            again.setAccessible(true);
            again.invoke(null);
            count[0]++;
        } catch (NoSuchMethodException e) {
            // An enum, an interface, or PreviewQuiet, which looks after itself.
        }
    }

    // ---- questions ----

    private static Object server() throws ReflectiveOperationException {
        Class<?> hooks = find("net.neoforged.neoforge.server.ServerLifecycleHooks");
        return hooks == null ? null : hooks.getMethod("getCurrentServer").invoke(null);
    }

    private static Class<?> find(String name) {
        for (Class<?> type : inst.getAllLoadedClasses())
            if (type.getName().equals(name))
                return type;
        return null;
    }

    private interface Question {
        String answer() throws Throwable;
    }

    /** On the server's thread, the client's ({@code client}), or this one if the game has no such side. */
    private static String onGame(String side, Question question) throws Exception {
        Object game;
        if (side.equals("client")) {
            Class<?> minecraft = find("net.minecraft.client.Minecraft");
            game = minecraft == null ? null : minecraft.getMethod("getInstance").invoke(null);
        } else {
            game = server();
        }
        if (game == null)
            return "This game has no " + side + " running.";
        String[] said = new String[1];
        CountDownLatch done = new CountDownLatch(1);
        ((Executor) game).execute(() -> {
            try {
                said[0] = question.answer();
            } catch (Throwable t) {
                said[0] = trace(t);
            }
            done.countDown();
        });
        return done.await(20, TimeUnit.SECONDS) ? said[0] : "No answer in 20 s: the " + side + "'s thread is busy or stopped.";
    }

    /** Each {@code pkg.Class#member}: a static field's value, or what a static method that takes nothing (or the server) returns. */
    private static String ask(List<String> questions) throws ReflectiveOperationException {
        StringBuilder out = new StringBuilder();
        for (String question : questions) {
            int at = question.indexOf('#');
            Class<?> type = find(question.substring(0, at));
            String member = question.substring(at + 1);
            out.append(question).append(" = ").append(type == null ? "(class not loaded)" : value(type, member)).append('\n');
        }
        return out.toString().stripTrailing();
    }

    private static String value(Class<?> type, String member) throws ReflectiveOperationException {
        open(type);
        for (Field field : type.getDeclaredFields())
            if (field.getName().equals(member)) {
                if (!java.lang.reflect.Modifier.isStatic(field.getModifiers())) return "(not static)";
                field.setAccessible(true);
                return String.valueOf(field.get(null));
            }
        for (Method method : type.getDeclaredMethods())
            if (method.getName().equals(member) && java.lang.reflect.Modifier.isStatic(method.getModifiers()) && method.getParameterCount() <= 1) {
                method.setAccessible(true);
                return String.valueOf(method.getParameterCount() == 0 ? method.invoke(null) : method.invoke(null, server()));
            }
        return "(no such static field or method)";
    }

    private static void open(Class<?> type) {
        inst.redefineModule(type.getModule(), Set.of(), Map.of(), Map.of(type.getPackageName(), Set.of(Hot.class.getModule())), Set.of(), Map.of());
    }

    /** Loads {@code name} from {@code folder} as if it stood beside {@code beside}, and calls its {@code static Object run()}. */
    private static String run(String side, Path folder, String name, String beside) throws Exception {
        Class<?> neighbour = find(beside);
        if (neighbour == null)
            return beside + " isn't loaded, so nothing can be put beside it";
        open(neighbour);
        MethodHandles.Lookup inside = MethodHandles.privateLookupIn(neighbour, MethodHandles.lookup());
        String simple = name.substring(name.lastIndexOf('.') + 1);
        Class<?> mine = null;
        try (var files = Files.list(folder.resolve(name.substring(0, name.lastIndexOf('.')).replace('.', '/')))) {
            // The inner classes first: the outer one names them.
            List<Path> classes = new ArrayList<>(files.filter(f -> f.getFileName().toString().startsWith(simple)).toList());
            classes.sort(Collections.reverseOrder(java.util.Comparator.comparingInt(f -> f.getFileName().toString().length())));
            for (Path file : classes) {
                Class<?> type = inside.defineClass(Files.readAllBytes(file));
                if (type.getSimpleName().equals(simple))
                    mine = type;
            }
        }
        Method method = mine.getDeclaredMethod("run");
        method.setAccessible(true);
        return onGame(side, () -> String.valueOf(method.invoke(null)));
    }

    private static String trace(Throwable t) {
        while (t instanceof java.lang.reflect.InvocationTargetException && t.getCause() != null)
            t = t.getCause();
        StringWriter out = new StringWriter();
        t.printStackTrace(new PrintWriter(out, true));
        // (Below the first line of this class is only how the question got there.)
        return out.toString().lines().takeWhile(line -> !line.startsWith("\tat Hot.") && !line.contains("jdk.internal.reflect")).limit(25)
                .reduce((a, b) -> a + "\n" + b).orElse(String.valueOf(t));
    }
}
