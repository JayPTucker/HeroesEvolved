package com.jayptucker.heroesevolved.uitest;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL33;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;

/**
 * What a modpack's own weight is, and whose ({@code tools/modpack-check.py <instance> --perf <save>}): starting the game, opening a
 * copy of a real world, standing where its player last stood, flying over new land, and the inventory with its item list. Frame,
 * GPU and server tick times go to {@code pack-perf/report.txt}, a flight recording of each part to {@code pack-perf/<part>.jfr}
 * (read by mod with {@code tools/PackWeight.java}), and what is kept in memory to {@code classes-*.txt} and {@code models.tsv}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class PackPerf {
    private static final boolean ON = Boolean.getBoolean("heroes.preview.packperf");
    private static final String WORLD = System.getProperty("heroes.check.save", "");
    private static final boolean DUMP = Boolean.getBoolean("heroes.check.heap");
    private PackPerf() {}

    private static final long BORN = System.nanoTime();
    private static final List<Integer> FRAMES = new ArrayList<>(), GPU = new ArrayList<>(), WORK = new ArrayList<>();
    private static final List<Integer> TICKS = Collections.synchronizedList(new ArrayList<>());
    private static volatile boolean rolling, ready;
    private static long tickFrom, frameLast, frameFrom, opened;
    private static int clientTicks, settled, age, step, since;
    private static boolean made, done;
    private static String part = "", capture;
    private static jdk.jfr.Recording recording;

    private static Path out() { return Minecraft.getInstance().gameDirectory.toPath().resolve("pack-perf"); }
    private static synchronized void note(String line) {
        PreviewQuiet.report("PACK_PERF " + line);
        write("report.txt", line + "\n");
    }
    private static synchronized void write(String file, String text) {
        try { Files.createDirectories(out()); Files.writeString(out().resolve(file), text, StandardOpenOption.CREATE, StandardOpenOption.APPEND); } catch (IOException ignored) {}
    }

    // ------------------------------------------------------------------ measuring

    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void before(ServerTickEvent.Pre event) { if (ON) tickFrom = System.nanoTime(); }
    @SubscribeEvent(priority = EventPriority.LOWEST) public static void after(ServerTickEvent.Post event) { if (ON && rolling) TICKS.add((int) ((System.nanoTime() - tickFrom) / 10_000)); }

    private static final int[] QUERIES = new int[64];
    private static final boolean[] WAITING = new boolean[32];
    private static int asked;
    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void pre(RenderFrameEvent.Pre event) {
        if (!ON || !rolling) return;
        long now = System.nanoTime();
        if (frameLast > 0) FRAMES.add((int) Math.min(Integer.MAX_VALUE, (now - frameLast) / 10_000));
        frameLast = frameFrom = now;
        if (QUERIES[0] == 0) GL15.glGenQueries(QUERIES);
        int q = asked % WAITING.length;
        if (WAITING[q]) GPU.add((int) ((GL33.glGetQueryObjecti64(QUERIES[q * 2 + 1], GL15.GL_QUERY_RESULT) - GL33.glGetQueryObjecti64(QUERIES[q * 2], GL15.GL_QUERY_RESULT)) / 10_000));
        GL33.glQueryCounter(QUERIES[q * 2], GL33.GL_TIMESTAMP);
    }
    @SubscribeEvent(priority = EventPriority.LOWEST) public static void post(RenderFrameEvent.Post event) {
        if (!ON) return;
        if (rolling && frameFrom > 0) {
            int q = asked++ % WAITING.length;
            GL33.glQueryCounter(QUERIES[q * 2 + 1], GL33.GL_TIMESTAMP);
            WAITING[q] = true;
            WORK.add((int) ((System.nanoTime() - frameFrom) / 10_000));
        }
        if (capture == null) return;
        var mc = Minecraft.getInstance();
        try (var shot = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path f = mc.gameDirectory.toPath().resolve("screenshots").resolve(capture + ".png");
            Files.createDirectories(f.getParent());
            shot.writeToFile(f);
        } catch (Exception e) { note("FAIL " + capture + ": " + e); }
        capture = null;
    }

    private static String over(List<Integer> hundredths) {
        int[] all; synchronized (hundredths) { all = hundredths.stream().mapToInt(i -> i).sorted().toArray(); }
        if (all.length == 0) return "none";
        double sum = 0; for (int i : all) sum += i;
        return String.format(Locale.ROOT, "%d, mean %.2f ms, middle %.2f, 95th %.2f, 99th %.2f, worst %.1f", all.length, sum / all.length / 100, all[all.length / 2] / 100F, all[(int) (all.length * .95)] / 100F, all[(int) (all.length * .99)] / 100F, all[all.length - 1] / 100F);
    }

    private static void begin(String name) {
        part = name;
        FRAMES.clear(); GPU.clear(); WORK.clear(); TICKS.clear();
        java.util.Arrays.fill(WAITING, false);
        frameLast = frameFrom = 0;
        record();
        rolling = true;
    }
    private static void record() {
        try {
            recording = new jdk.jfr.Recording(jdk.jfr.Configuration.getConfiguration("profile"));
            recording.enable("jdk.ExecutionSample").withPeriod(java.time.Duration.ofMillis(10));
            recording.enable("jdk.NativeMethodSample").withPeriod(java.time.Duration.ofMillis(10));
            recording.enable("jdk.ThreadCPULoad").withPeriod(java.time.Duration.ofSeconds(1));
            recording.start();
        } catch (Exception e) { note("FAIL no recording: " + e); recording = null; }
    }
    private static void finish() {
        rolling = false;
        note("PART " + part + ": frames " + over(FRAMES) + "; the render thread's part " + over(WORK) + "; graphics card " + over(GPU) + "; server ticks " + over(TICKS));
        keep(recording, part);
        recording = null;
    }
    private static void keep(jdk.jfr.Recording r, String name) {
        if (r == null) return;
        try { Files.createDirectories(out()); if (r.getState() == jdk.jfr.RecordingState.RUNNING) r.stop(); r.dump(out().resolve(name + ".jfr")); r.close(); } catch (IOException | RuntimeException e) { note("FAIL " + name + ".jfr: " + e); }
    }

    /** What is really kept in memory, by class. */
    private static void weigh(String when) {
        try {
            String all = (String) java.lang.management.ManagementFactory.getPlatformMBeanServer().invoke(new javax.management.ObjectName("com.sun.management:type=DiagnosticCommand"), "gcClassHistogram", new Object[] {new String[0]}, new String[] {String[].class.getName()});
            write("classes-" + when + ".txt", all);
        } catch (Exception broken) { note("FAIL weighing: " + broken); }
        Runtime r = Runtime.getRuntime();
        // (A collection is skipped while anything holds on to an array from native code, a zip being written for one: the least of a few is what is kept.)
        long least = Long.MAX_VALUE;
        for (int i = 0; i < 6; i++) { System.gc(); least = Math.min(least, r.totalMemory() - r.freeMemory()); try { Thread.sleep(150); } catch (InterruptedException e) { break; } }
        note("MEMORY " + when + ": " + (least >> 20) + " MB kept, of " + (r.maxMemory() >> 20));
        if (DUMP && when.equals("standing")) try {
            java.lang.management.ManagementFactory.getPlatformMXBean(com.sun.management.HotSpotDiagnosticMXBean.class).dumpHeap(out().resolve(when + ".hprof").toString(), true);
        } catch (IOException broken) { note("FAIL dump: " + broken); }
    }

    /** What each mod adds to the game: blocks, their states, items, models drawn for them, and room on the block texture sheet. */
    private static void models(Minecraft mc) {
        Map<String, long[]> by = new TreeMap<>();
        java.util.function.Function<String, long[]> of = n -> by.computeIfAbsent(n, k -> new long[8]);
        BuiltInRegistries.BLOCK.entrySet().forEach(e -> { long[] v = of.apply(e.getKey().location().getNamespace()); v[0]++; v[1] += e.getValue().getStateDefinition().getPossibleStates().size(); });
        BuiltInRegistries.ITEM.keySet().forEach(k -> of.apply(k.getNamespace())[2]++);
        BuiltInRegistries.ENTITY_TYPE.keySet().forEach(k -> of.apply(k.getNamespace())[3]++);
        try {
            var atlas = mc.getModelManager().getAtlas(TextureAtlas.LOCATION_BLOCKS);
            for (var sprite : atlas.getTextures().values()) { long[] v = of.apply(sprite.contents().name().getNamespace()); v[4]++; v[5] += (long) sprite.contents().width() * sprite.contents().height(); }
        } catch (RuntimeException broken) { note("FAIL textures: " + broken); }
        mc.getSoundManager().getAvailableSounds().forEach(k -> of.apply(k.getNamespace())[6]++);
        if (mc.level != null) mc.level.getRecipeManager().getRecipes().forEach(r -> of.apply(r.id().getNamespace())[7]++);
        var t = new StringBuilder("mod\tblocks\tstates\titems\tentities\ttextures\tpixels\tsounds\trecipes\n");
        by.forEach((k, v) -> { t.append(k); for (long n : v) t.append('\t').append(n); t.append('\n'); });
        write("models.tsv", t.toString());
    }

    // ------------------------------------------------------------------ playing

    private static void server(Consumer<ServerPlayer> task) {
        var mc = Minecraft.getInstance();
        var id = mc.player.getUUID();
        mc.getSingleplayerServer().execute(() -> PreviewQuiet.guard("pack perf", () -> task.accept(mc.getSingleplayerServer().getPlayerList().getPlayer(id))));
    }
    private static void go(int to) { step = to; since = 0; }
    private static void end() { if (done) return; done = true; PreviewQuiet.quit(); }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!ON || done) return;
        Minecraft mc = Minecraft.getInstance();
        clientTicks++;
        if (!made) {
            if (mc.getOverlay() != null || clientTicks < 5) return;
            if (mc.screen instanceof net.minecraft.client.gui.screens.AccessibilityOnboardingScreen) { mc.options.onboardAccessibility = false; mc.setScreen(new TitleScreen(true)); return; }
            if (!(mc.screen instanceof TitleScreen)) return;
            if (settled++ == 0) {
                note(String.format(Locale.ROOT, "STARTED: the title screen after %.1f s", java.lang.management.ManagementFactory.getRuntimeMXBean().getUptime() / 1000.0));
                jdk.jfr.FlightRecorder.getFlightRecorder().getRecordings().forEach(r -> keep(r, "start"));
            }
            if (settled < 100) return;
            if (settled == 100) { weigh("title"); return; }
            made = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(0D);
            // As fast as it can go: what it costs can't be read off a frame rate that is held back.
            mc.options.enableVsync().set(false);
            mc.options.framerateLimit().set(260);
            if (Integer.getInteger("heroes.check.distance") != null) mc.options.renderDistance().set(Integer.getInteger("heroes.check.distance"));
            note("SETTINGS: " + mc.options.renderDistance().get() + " chunks, simulation " + mc.options.simulationDistance().get() + ", window " + mc.getWindow().getWidth() + " by " + mc.getWindow().getHeight());
            opened = System.nanoTime();
            begin("opening");
            rolling = false;
            mc.createWorldOpenFlows().openWorld(WORLD, () -> { note("FAIL " + WORLD + " didn't open"); end(); });
            return;
        }
        if (mc.player == null && clientTicks % 40 == 0 && (mc.screen instanceof ConfirmScreen || mc.screen instanceof BackupConfirmScreen)) {
            var buttons = mc.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast).toList();
            note("ASKED " + mc.screen.getTitle().getString());
            buttons.get(mc.screen instanceof BackupConfirmScreen ? 1 : 0).onPress();
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (age++ == 0) { note(String.format(Locale.ROOT, "OPENED: in the world after %.1f s", (System.nanoTime() - opened) / 1e9)); finish(); }
        since++;
        try { step(mc); } catch (RuntimeException broken) { note("FAIL " + broken); broken.printStackTrace(); end(); }
    }

    /** The pack's own changes to other mods (its data pack, or scripts that do the same), as the game has them now. */
    private static void changes(ServerPlayer p) {
        var recipes = p.getServer().getRecipeManager();
        for (String id : List.of("mekanism:digital_miner", "industrialforegoing:laser_drill_ore/diamond_ore", "industrialforegoing:laser_drill_ore/emerald_ore", "industrialforegoing:laser_drill_ore/ancient_debris", "industrialforegoing:laser_drill_ore/coal_ore"))
            note("RECIPE " + id + ": " + recipes.byKey(net.minecraft.resources.ResourceLocation.parse(id)).map(r -> r.value().getType() + " " + r.value().getIngredients().stream().map(i -> i.isEmpty() ? "-" : i.getItems().length == 0 ? "nothing" : BuiltInRegistries.ITEM.getKey(i.getItems()[0].getItem()).toString()).toList()).orElse("none"));
        for (var list : List.of(net.minecraft.core.registries.Registries.PROCESSOR_LIST, net.minecraft.core.registries.Registries.TEMPLATE_POOL)) p.registryAccess().registryOrThrow(list).getTags().filter(tag -> tag.getFirst().location().getNamespace().equals("lithostitched"))
                .forEach(tag -> note("LIST " + tag.getFirst().location() + ": " + tag.getSecond().stream().map(h -> h.getRegisteredName()).toList()));
        note("PACKS " + p.getServer().getPackRepository().getSelectedIds().stream().filter(id -> id.startsWith("file/")).toList());
    }

    private static void step(Minecraft mc) {
        if (step != 7 && mc.screen != null && age > 20 && age % 20 == 0) { if (!(mc.screen instanceof PauseScreen)) note("CLOSED " + mc.screen.getClass().getName()); mc.setScreen(null); }
        switch (step) {
            // Where its player last stood, unharmed and hovering, once everything round them is drawn.
            case 0 -> {
                if (since == 40) server(p -> { p.setGameMode(GameType.SPECTATOR); var at = System.getProperty("heroes.check.at", "").split(","); if (at.length == 3) p.teleportTo(p.getServer().overworld(), Double.parseDouble(at[0]), Double.parseDouble(at[1]), Double.parseDouble(at[2]), 0, 15); note("PLACE " + p.serverLevel().dimension().location() + " " + p.blockPosition().toShortString()); });
                if (since == 200) server(PackPerf::changes);
                if (since < 600 || !mc.levelRenderer.hasRenderedAllSections() && since < 1800) return;
                mc.options.hideGui = false;
                count(mc);
                capture = "1-standing";
                go(1);
            }
            case 1 -> { if (since == 10) begin("standing"); if (since >= 10) mc.player.setYRot(mc.player.getYRot() + .9F); if (since == 210) capture = "2-standing"; if (since < 810) return; finish(); weigh("standing"); go(2); }
            // Land nobody has been to: far away, flown over at 20 blocks a second.
            case 2 -> {
                if (since == 1) { ready = false; server(p -> { var w = p.getServer().overworld(); double x = p.getX() + 24_000, z = p.getZ() + 24_000; w.getChunk((int) x >> 4, (int) z >> 4); p.teleportTo(w, x, Math.max(120, w.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) x, (int) z) + 40), z, 0, 20); ready = true; }); }
                if (!ready || since < 700) return;
                count(mc);
                capture = "3-new-land";
                go(3);
            }
            case 3 -> {
                if (since == 10) begin("flying");
                if (since >= 10) { mc.player.setPos(mc.player.getX(), mc.player.getY(), mc.player.getZ() + 1); mc.player.setYRot(0); mc.player.setXRot(20); }
                if (since == 610) capture = "4-flying";
                if (since < 1210) return;
                finish();
                go(4);
            }
            case 4 -> { if (since == 1) server(p -> p.setGameMode(GameType.SURVIVAL)); if (since < 200) return; mc.setScreen(new InventoryScreen(mc.player)); go(7); }
            case 7 -> {
                if (since == 100) begin("inventory");
                if (since == 200) capture = "5-inventory";
                if (since < 500) return;
                finish();
                mc.setScreen(null);
                models(mc);
                weigh("end");
                go(8);
            }
            default -> end();
        }
    }

    private static void count(Minecraft mc) {
        Map<String, Integer> kinds = new TreeMap<>();
        mc.level.entitiesForRendering().forEach(e -> kinds.merge(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString(), 1, Integer::sum));
        note("AROUND: " + mc.level.getEntityCount() + " entities " + kinds.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(12).toList() + ", " + mc.level.getChunkSource().getLoadedChunksCount() + " chunks here, " + mc.getSingleplayerServer().overworld().getChunkSource().getLoadedChunksCount() + " on the server");
    }
}
