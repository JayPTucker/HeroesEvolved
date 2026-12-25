import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Whose the things in a game's memory are: {@code java -Xmx12g tools/HeapOwners.java <dump.hprof> <classes.txt> [--mod <id>]}, from the
 * dump and the class list {@code uitest/PackPerf} writes ({@code tools/modpack-check.py <instance> --perf <save> --heap}).
 *
 * <p>Only what the game still holds counts. A thing is a mod's if its class is, if it is kept in a map under one of the mod's names
 * (a model, a texture, a recipe), if it belongs to one of its blocks or items, or if the nearest thing that leads to it is the mod's.
 * What is left is the game's own, by the part of it that holds it.
 */
public class HeapOwners {
    private static MappedByteBuffer[] file;
    private static long size;
    private static byte u1(long at) { return file[(int) (at >> 30)].get((int) (at & 0x3FFFFFFF)); }
    private static int u2(long at) { return (u1(at) & 255) << 8 | u1(at + 1) & 255; }
    private static int u4(long at) { int in = (int) (at & 0x3FFFFFFF); return in <= 0x3FFFFFFC ? file[(int) (at >> 30)].getInt(in) : u2(at) << 16 | u2(at + 2); }
    private static long u8(long at) { int in = (int) (at & 0x3FFFFFFF); return in <= 0x3FFFFFF8 ? file[(int) (at >> 30)].getLong(in) : (long) u4(at) << 32 | u4(at + 4) & 0xFFFFFFFFL; }

    private static int width(int type) { return switch (type) { case 2 -> 8; case 4, 8 -> 1; case 5, 9 -> 2; case 6, 10 -> 4; default -> 8; }; }

    private static final class Cls {
        String name = "?";
        long id, parent;
        Cls up;
        String[] fields;
        int[] types;
        long[] statics;
        /** Where its references are in an instance's data, and what the fields are called; the size of one. */
        int[] refs;
        String[] called;
        int bytes, key = -1, value = -1, label = -1;
        boolean hub, weak, block, state;
        String part;
    }
    private static final Map<Long, Cls> CLASSES = new HashMap<>();
    private static final Map<Integer, Cls> CLASS_AT = new HashMap<>();
    private static final Map<Long, String> STRINGS = new HashMap<>();

    private static long base = Long.MAX_VALUE;
    private static int[] slots;
    private static long[] offs;
    private static int count;
    private static int at(long id) { if (id == 0) return -1; long s = id - base >> 3; return s < 0 || s >= slots.length ? -1 : slots[(int) s] - 1; }

    private interface Seen { void object(int kind, long at, long id); }
    private static final List<Long> ROOTS = new ArrayList<>();

    private static void walk(Seen seen, boolean first) {
        long at = 0;
        while (u1(at) != 0) at++;
        at += 1 + 4 + 8;
        while (at < size) {
            int tag = u1(at) & 255;
            long len = u4(at + 5) & 0xFFFFFFFFL, p = at + 9, end = p + len;
            if (first && tag == 1) { byte[] b = new byte[(int) len - 8]; for (int i = 0; i < b.length; i++) b[i] = u1(p + 8 + i); STRINGS.put(u8(p), new String(b, StandardCharsets.UTF_8)); }
            else if (first && tag == 2) { Cls c = CLASSES.computeIfAbsent(u8(p + 4), k -> new Cls()); c.id = u8(p + 4); c.name = STRINGS.get(u8(p + 16)).replace('/', '.'); }
            else if (tag == 0x1C || tag == 0x0C) while (p < end) {
                int s = u1(p++) & 255;
                switch (s) {
                    case 0xFF, 5, 7 -> { if (first) ROOTS.add(u8(p)); p += 8; }
                    case 1 -> { if (first) ROOTS.add(u8(p)); p += 16; }
                    case 2, 3, 8 -> { if (first) ROOTS.add(u8(p)); p += 16; }
                    case 4, 6 -> { if (first) ROOTS.add(u8(p)); p += 12; }
                    case 0x20 -> {
                        long id = u8(p), from = p - 1;
                        p += 12;
                        Cls c = CLASSES.computeIfAbsent(id, k -> new Cls());
                        c.id = id;
                        c.parent = u8(p);
                        long loader = u8(p + 8);
                        p += 48 + 4;
                        int n = u2(p); p += 2;
                        for (int i = 0; i < n; i++) p += 3 + width(u1(p + 2));
                        n = u2(p); p += 2;
                        List<Long> held = new ArrayList<>();
                        held.add(loader);
                        for (int i = 0; i < n; i++) { int t = u1(p + 8); if (t == 2) held.add(u8(p + 9)); p += 9 + width(t); }
                        c.statics = held.stream().mapToLong(l -> l).toArray();
                        n = u2(p); p += 2;
                        c.fields = new String[n]; c.types = new int[n];
                        for (int i = 0; i < n; i++) { c.fields[i] = STRINGS.getOrDefault(u8(p), "?"); c.types[i] = u1(p + 8); p += 9; }
                        seen.object(s, from, id);
                    }
                    case 0x21 -> { seen.object(s, p - 1, u8(p)); p += 24 + (u4(p + 20) & 0xFFFFFFFFL); }
                    case 0x22 -> { seen.object(s, p - 1, u8(p)); p += 24 + 8L * u4(p + 12); }
                    case 0x23 -> { seen.object(s, p - 1, u8(p)); p += 17 + (long) width(u1(p + 16)) * u4(p + 12); }
                    default -> throw new IllegalStateException("part " + s + " at " + p);
                }
            }
            at = end;
        }
    }

    /** What a thing is: its class, null for an array of plain numbers. */
    private static Cls of(int i) {
        long p = offs[i];
        return switch (u1(p) & 255) { case 0x20 -> null; case 0x21 -> CLASSES.get(u8(p + 13)); case 0x22 -> CLASSES.get(u8(p + 17)); default -> null; };
    }
    private static long weight(int i) {
        long p = offs[i];
        long bytes = switch (u1(p) & 255) {
            case 0x20 -> 120;
            case 0x21 -> CLASSES.get(u8(p + 13)).bytes;
            case 0x22 -> 16 + 4L * u4(p + 13);
            default -> 16 + (long) width(u1(p + 17)) * u4(p + 13);
        };
        return bytes + 7 & ~7L;
    }

    private interface Child { void of(int child); }
    private static void children(int i, Child each) {
        long p = offs[i];
        switch (u1(p) & 255) {
            case 0x20 -> { for (long id : CLASSES.get(u8(p + 1)).statics) { int c = at(id); if (c >= 0) each.of(c); } }
            case 0x21 -> { for (int r : CLASSES.get(u8(p + 13)).refs) { int c = at(u8(p + 25 + r)); if (c >= 0) each.of(c); } }
            case 0x22 -> { int n = u4(p + 13); for (int k = 0; k < n; k++) { int c = at(u8(p + 25 + 8L * k)); if (c >= 0) each.of(c); } }
            default -> {}
        }
    }
    private static int field(int i, String name) {
        if (i < 0 || (u1(offs[i]) & 255) != 0x21) return -1;
        Cls c = CLASSES.get(u8(offs[i] + 13));
        for (int k = 0; k < c.refs.length; k++) if (c.called[k].equals(name)) return at(u8(offs[i] + 25 + c.refs[k]));
        return -1;
    }
    private static String text(int i) {
        int bytes = field(i, "value");
        if (bytes < 0 || (u1(offs[bytes]) & 255) != 0x23) return null;
        int n = Math.min(80, u4(offs[bytes] + 13));
        byte[] b = new byte[n];
        for (int k = 0; k < n; k++) b[k] = u1(offs[bytes] + 18 + k);
        return new String(b, StandardCharsets.ISO_8859_1);
    }

    private static final Map<String, Integer> LABELS = new HashMap<>();
    private static final List<String> NAMES = new ArrayList<>();
    private static int label(String name) { return LABELS.computeIfAbsent(name, k -> { NAMES.add(k); return NAMES.size() - 1; }); }
    private static final Set<String> GAME = Set.of("minecraft", "neoforge", "c", "");

    private static final Map<Integer, Integer> SPACES = new HashMap<>();
    /** The mod whose name a key is, -1 if it is no name or the game's own. */
    private static int named(int key, int deep) {
        if (key < 0 || deep > 6 || (u1(offs[key]) & 255) != 0x21) return -1;
        Cls c = CLASSES.get(u8(offs[key] + 13));
        if (c.part == null && !c.block && !c.state) return -1;
        if (c.state) return named(field(key, "owner"), deep + 1);
        if (c.block) return named(field(key, "builtInRegistryHolder"), deep + 1);
        if (!c.part.equals("namespace")) return named(field(key, c.part), deep + 1);
        int space = field(key, "namespace");
        if (space < 0) return -1;
        return SPACES.computeIfAbsent(space, k -> { String s = text(k); return s == null || GAME.contains(s) ? -1 : label(s); });
    }

    private static final Pattern HUB = Pattern.compile("net\\.minecraft\\.(world\\.level\\.(Level|chunk\\.(ChunkAccess|LevelChunkSection)|block\\.entity\\.BlockEntity|saveddata\\.SavedData)|client\\.(Minecraft|Options|renderer\\.(LevelRenderer|GameRenderer|texture\\.(TextureAtlas|TextureManager)|block\\.BlockRenderDispatcher|entity\\.EntityRenderDispatcher)|resources\\.model\\.(ModelManager|ModelBakery)|sounds\\.(SoundManager|SoundEngine)|gui\\.(Font|font\\.FontManager)|multiplayer\\.ClientPacketListener)|server\\.(MinecraftServer|level\\.(ChunkMap|GenerationChunkHolder|ThreadedLevelLightEngine|ServerChunkCache)|packs\\.resources\\.ReloadableResourceManager)|world\\.entity\\.(Entity|EntityType)|core\\.(MappedRegistry|Holder\\$Reference|HolderSet\\$Named)|world\\.item\\.crafting\\.RecipeManager|world\\.level\\.block\\.(Block|state\\.BlockState)|world\\.item\\.Item|network\\.Connection|world\\.level\\.levelgen\\..*|tags\\.TagKey|commands\\.Commands)"
            + "|java\\.lang\\.(ClassLoader|Thread|Module|ModuleLayer|Class)|java\\.util\\.zip\\.ZipFile|jdk\\.nio\\.zipfs\\.ZipFileSystem|jdk\\.internal\\..*|(net\\.neoforged\\.(fml|bus|fmlspi|neoforgespi)|cpw\\.mods|org\\.spongepowered\\.asm|org\\.objectweb|com\\.mojang\\.brigadier)\\..*");

    public static void main(String[] args) throws IOException {
        try (var channel = FileChannel.open(Path.of(args[0]))) {
            size = channel.size();
            file = new MappedByteBuffer[(int) (size + (1 << 30) - 1 >> 30)];
            for (int i = 0; i < file.length; i++) file[i] = channel.map(FileChannel.MapMode.READ_ONLY, (long) i << 30, Math.min(1 << 30, size - ((long) i << 30)));
        }
        long[] top = {0};
        int[] n = {0};
        walk((kind, at, id) -> { base = Math.min(base, id); top[0] = Math.max(top[0], id); n[0]++; }, true);
        slots = new int[(int) ((top[0] - base >> 3) + 1)];
        offs = new long[n[0]];
        walk((kind, at, id) -> { offs[count] = at; slots[(int) (id - base >> 3)] = ++count; }, false);
        System.err.println(count + " things");

        Map<String, String> modules = new HashMap<>();
        for (String line : Files.readAllLines(Path.of(args[1]), StandardCharsets.ISO_8859_1)) {
            var m = Pattern.compile("^\\s*\\d+:\\s+\\d+\\s+\\d+\\s+(\\S+) \\((.+)\\)$").matcher(line);
            if (m.find()) modules.put(m.group(1).replaceAll("/0x.*", ""), m.group(2).replaceAll("@.*", ""));
        }
        Set<String> libraries = new HashSet<>();
        for (Cls c : CLASSES.values()) c.up = CLASSES.get(c.parent);
        for (Cls c : CLASSES.values()) {
            List<Integer> refs = new ArrayList<>();
            List<String> called = new ArrayList<>();
            int data = 0, bytes = 12;
            for (Cls k = c; k != null; k = k.up) {
                if (k.fields != null) for (int i = 0; i < k.fields.length; i++) {
                    if (k.types[i] == 2) { refs.add(data); called.add(k.fields[i]); }
                    data += width(k.types[i]);
                    bytes += k.types[i] == 2 ? 4 : width(k.types[i]);
                }
                if (HUB.matcher(k.name).matches()) c.hub = true;
                if (k.name.equals("java.lang.ref.WeakReference") || k.name.equals("java.lang.ref.PhantomReference") || k.name.equals("java.lang.ref.FinalReference")) c.weak = true;
                if (k.name.equals("net.minecraft.world.level.block.Block") || k.name.equals("net.minecraft.world.item.Item") || k.name.equals("net.minecraft.world.entity.EntityType")) c.block = true;
                if (k.name.equals("net.minecraft.world.level.block.state.StateHolder")) c.state = true;
            }
            if (c.weak) for (int i = refs.size() - 1; i >= 0; i--) if (called.get(i).equals("referent")) { refs.remove(i); called.remove(i); }
            c.refs = refs.stream().mapToInt(i -> i).toArray();
            c.called = called.toArray(String[]::new);
            c.bytes = bytes;
            for (int i = 0; i < c.refs.length; i++) { if (c.called[i].equals("key") && c.key < 0) c.key = c.refs[i]; if ((c.called[i].equals("value") || c.called[i].equals("val")) && c.value < 0) c.value = c.refs[i]; }
            c.part = switch (c.name) {
                case "net.minecraft.resources.ResourceLocation" -> "namespace";
                case "net.minecraft.client.resources.model.ModelResourceLocation" -> "id";
                case "net.minecraft.resources.ResourceKey" -> "location";
                case "net.minecraft.core.Holder$Reference" -> "key";
                case "net.minecraft.client.resources.model.Material" -> "texture";
                default -> null;
            };
            String element = c.name.replaceAll("^\\[+L?|;$", ""), in = modules.get(c.name.startsWith("[") ? element : c.name.replaceAll("/0x.*", ""));
            if (in == null && c.name.contains("$$Lambda")) in = modules.get(c.name.replaceAll("\\$\\$Lambda.*", ""));
            if (in != null && !in.matches("minecraft|neoforge|java\\..*|jdk\\..*|fml.*|cpw.*|net\\.neoforged.*|org\\..*|com\\.(google|mojang|electronwill|ibm).*|datafixerupper|it\\.unimi.*|io\\.netty.*|brigadier|authlib|logging|mixinextras.*|MixinExtras|mclo.*|JarJar.*|blocklist|patchy|text2speech|coremods|accesstransformers|oshi.*|com\\.sun.*|jopt.*|kotlin.*")) c.label = label(in);
        }
        CLASSES.values().forEach(c -> { int i = at(c.id); if (i >= 0) CLASS_AT.put(i, c); });

        // What the game still holds.
        BitSet live = new BitSet(count);
        int[] queue = new int[count];
        int[] tail = {0};
        for (long id : ROOTS) { int i = at(id); if (i >= 0 && !live.get(i)) { live.set(i); queue[tail[0]++] = i; } }
        for (int head = 0; head < tail[0]; head++) children(queue[head], c -> { if (!live.get(c)) { live.set(c); queue[tail[0]++] = c; } });
        for (Cls c : CLASS_AT.values()) { int i = at(c.id); if (!live.get(i) && c.name.startsWith("[")) continue; }
        long all = 0, dead = 0;
        for (int i = 0; i < count; i++) if (live.get(i)) all += weight(i); else dead += weight(i);
        System.out.printf("held %d MB (%d things), to be cleared up %d MB%n", all >> 20, live.cardinality(), dead >> 20);

        // A mod's own things first, then whatever they lead to.
        short[] whose = new short[count];
        Arrays.fill(whose, (short) -1);
        tail[0] = 0;
        for (int i = live.nextSetBit(0); i >= 0; i = live.nextSetBit(i + 1)) {
            Cls c = (u1(offs[i]) & 255) == 0x20 ? CLASSES.get(u8(offs[i] + 1)) : of(i);
            if (c == null) continue;
            int l = c.block || c.state ? named(i, 0) : c.label;
            if (l >= 0) { whose[i] = (short) l; queue[tail[0]++] = i; }
        }
        for (int i = live.nextSetBit(0); i >= 0; i = live.nextSetBit(i + 1)) {
            if ((u1(offs[i]) & 255) != 0x21) continue;
            Cls c = CLASSES.get(u8(offs[i] + 13));
            if (c.key < 0 || c.value < 0) continue;
            int key = at(u8(offs[i] + 25 + c.key)), value = at(u8(offs[i] + 25 + c.value));
            if (key < 0 || value < 0) continue;
            if ((u1(offs[key]) & 255) == 0x22 && (u1(offs[value]) & 255) == 0x22) {
                int many = Math.min(u4(offs[key] + 13), u4(offs[value] + 13));
                for (int k = 0; k < many; k++) give(at(u8(offs[key] + 25 + 8L * k)), at(u8(offs[value] + 25 + 8L * k)), whose, queue, tail);
            } else give(key, value, whose, queue, tail);
        }
        spread(whose, queue, tail);
        // The rest is the game's, by what holds it.
        tail[0] = 0;
        for (int i = live.nextSetBit(0); i >= 0; i = live.nextSetBit(i + 1)) {
            if (whose[i] >= 0) continue;
            boolean itself = (u1(offs[i]) & 255) == 0x20;
            Cls c = itself ? null : of(i);
            if (!itself && (c == null || !c.hub || (u1(offs[i]) & 255) != 0x21)) continue;
            String name = itself ? "classes" : c.name;
            if (!itself) for (Cls k = c; k != null; k = k.up) if (HUB.matcher(k.name).matches()) name = k.name;
            whose[i] = (short) label("game: " + name.replaceAll("^.*\\.", ""));
            queue[tail[0]++] = i;
        }
        spread(whose, queue, tail);
        String only = args.length > 3 && args[2].equals("--mod") ? args[3] : null;
        long[] sum = new long[NAMES.size() + 1];
        Map<String, long[]> kinds = new HashMap<>();
        for (int i = live.nextSetBit(0); i >= 0; i = live.nextSetBit(i + 1)) {
            long w = weight(i);
            sum[whose[i] < 0 ? NAMES.size() : whose[i]] += w;
            if (only == null || !(whose[i] < 0 ? "game: other" : NAMES.get(whose[i])).equals(only)) continue;
            Cls c = of(i);
            long[] v = kinds.computeIfAbsent((u1(offs[i]) & 255) == 0x23 ? "numbers of kind " + u1(offs[i] + 17) : c == null ? "a class" : c.name, k -> new long[2]);
            v[0]++; v[1] += w;
        }
        NAMES.add("game: other");
        if (only != null) { kinds.entrySet().stream().sorted((a, b) -> Long.compare(b.getValue()[1], a.getValue()[1])).limit(25).forEach(e -> System.out.printf("%6d MB %10d %s%n", e.getValue()[1] >> 20, e.getValue()[0], e.getKey())); return; }
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < sum.length; i++) order.add(i);
        order.sort((a, b) -> Long.compare(sum[b], sum[a]));
        for (int i : order.subList(0, Math.min(70, order.size()))) System.out.printf("%6.1f MB  %s%n", sum[i] / 1048576.0, NAMES.get(i));
    }

    private static void give(int key, int value, short[] whose, int[] queue, int[] tail) {
        if (key < 0 || value < 0 || whose[value] >= 0) return;
        Cls c = of(value);
        if ((u1(offs[value]) & 255) == 0x20 || c != null && c.hub) return;
        int l = named(key, 0);
        if (l >= 0) { whose[value] = (short) l; queue[tail[0]++] = value; }
    }
    private static void spread(short[] whose, int[] queue, int[] tail) {
        for (int head = 0; head < tail[0]; head++) {
            int i = queue[head];
            short mine = whose[i];
            children(i, c -> {
                if (whose[c] >= 0 || (u1(offs[c]) & 255) == 0x20) return;
                Cls k = of(c);
                if (k != null && k.hub) return;
                whose[c] = mine;
                queue[tail[0]++] = c;
            });
        }
    }
}
