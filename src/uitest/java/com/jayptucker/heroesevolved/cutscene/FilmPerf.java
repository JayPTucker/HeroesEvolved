package com.jayptucker.heroesevolved.cutscene;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.dungeon.DungeonAdmin;
import com.jayptucker.heroesevolved.dungeon.Dungeons;
import com.jayptucker.heroesevolved.dungeon.Freighter;
import com.jayptucker.heroesevolved.endgame.BladeWounds;
import com.jayptucker.heroesevolved.network.ClientScreenTintState;
import com.jayptucker.heroesevolved.newworld.Landfall;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.newworld.NewWorldAdmin;
import com.jayptucker.heroesevolved.reborn.Beat;
import com.jayptucker.heroesevolved.reborn.Reborn;
import com.jayptucker.heroesevolved.reborn.RebornAdmin;
import com.jayptucker.heroesevolved.reborn.RebornCheck;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL33;
import org.lwjgl.opengl.GL43;
import org.lwjgl.opengl.GLDebugMessageCallback;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;

/**
 * How smoothly every cutscene plays, in numbers: the films are played one after another in a world as old as a player's
 * ({@code heroes.check.worldage}: a clock kept in floats only goes coarse in an old world), and every frame is written down
 * (how long it took, the processor's and the graphics card's share, and where the camera was). Run in a whole modpack:
 * {@code py -3 tools/modpack-check.py "<instance>" --films chapterthree*4,chapterfour,death}; {@code tools/film-perf.py}
 * puts two runs side by side.
 *
 * <p>For each film it reports frames a second, the slowest hundredth, stalls, <em>how many times a second the camera really
 * moved</em> (150 frames that show ten camera positions look like ten frames), and how often it jumped back. Frames go to
 * {@code film-perf/<film>.csv}, what the render thread was doing to {@code film-perf/<film>.jfr}, and what it was in the
 * middle of in each stall to {@code film-perf/<film>.stalls.txt}.</p>
 *
 * <p>{@code heroes.check.stall}: a server that can't keep up ({@code 30/2000/12} spends 30 ms more on every tick, and stops
 * for 2 s every 12 s). {@code heroes.check.shots=n}: photographs every n ticks, for comparing the look (it slows the run).
 * {@code heroes.check.gldebug}: who causes each OpenGL error, by stack trace (it slows the run too). {@code heroes.check.rain}:
 * it rains, which other mods draw a good deal for.</p>
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class FilmPerf {
    private static final boolean ON = Boolean.getBoolean("heroes.preview.filmperf");
    private static final int STUCK = 20 * 240, SHOTS = Integer.getInteger("heroes.check.shots", 0);
    private static final long AGE = Long.getLong("heroes.check.worldage", 26_112_551L);

    private static final List<Cutscene> SCENES = new ArrayList<>();
    private static final List<Integer> PEOPLE = new ArrayList<>();
    private static int clock, titleAt = -1, age, at = -1, since, shot;
    private static int waited;
    private static volatile boolean waking = true;
    private static boolean made, crowded, seen;
    private static volatile int ticks = -1;
    private static volatile boolean showing;
    private static volatile String capture;

    private FilmPerf() {}

    // ------------------------------------------------------------------ playing them

    private static void server(Consumer<ServerPlayer> task) {
        var mc = Minecraft.getInstance();
        var id = mc.player.getUUID();
        mc.getSingleplayerServer().execute(() -> PreviewQuiet.guard("filmperf", () -> task.accept(mc.getSingleplayerServer().getPlayerList().getPlayer(id))));
    }

    private static void setUp(Minecraft mc) {
        made = true;
        if (SHOTS <= 0) PreviewQuiet.numbersOnly();
        String only = System.getProperty("heroes.check.films", "");
        for (String s : only.isBlank() ? Arrays.stream(Cutscene.values()).map(c -> c.id).toArray(String[]::new) : only.split(",")) {
            String[] film = s.split("\\*");
            Cutscene c = Cutscene.find(film[0]);
            if (c == null) { PreviewQuiet.report("FILM_PERF FAIL no film called " + film[0]); continue; }
            SCENES.add(c);
            PEOPLE.add(film.length > 1 ? Integer.parseInt(film[1]) : 1);
        }
        mc.options.pauseOnLostFocus = false;
        // Every frame it can draw: a cap would hide what a frame costs.
        mc.options.enableVsync().set(false);
        mc.options.framerateLimit().set(260);
        mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
        var rules = new GameRules();
        rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
        mc.createWorldOpenFlows().createFreshLevel("FilmPerf-" + System.currentTimeMillis(),
                new LevelSettings("Film Perf", GameType.SURVIVAL, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                // (Volume Two's own scenes are played in its first town, the freighter and Noonday, which want a world with buildings in it.)
                new WorldOptions(reborn() ? 20261222L : 73, reborn(), false),
                a -> a.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
    }

    private static boolean reborn() { return SCENES.stream().anyMatch(FilmPerf::there); }

    /** Whether {@code c} is played in a place of the new world: its first town, Noonday, a relay station, or a dungeon. */
    static boolean there(Cutscene c) {
        return RebornCheck.FILMS.contains(c) || dungeon(c) != null || switch (c) {
            case STEEL, REUNION, SUPPER, NIGHT, SIX, COUNTED, KITE, GOES, PULLS, CLIMBS, HOLDS, MENDS -> true;
            default -> false;
        };
    }
    /** The dungeon {@code c} is played in, or null. */
    private static String dungeon(Cutscene c) {
        return switch (c) {
            case GLASS -> Freighter.NAME;
            case MORNING -> com.jayptucker.heroesevolved.dungeon.Lighthouse.NAME;
            case NINE_FIFTEEN -> com.jayptucker.heroesevolved.dungeon.Tunnel.NAME;
            default -> null;
        };
    }

    private static int landing;
    private static List<com.jayptucker.heroesevolved.dungeon.Dungeon> visits;
    static volatile boolean landed;
    /** Across to the new world, down, and past each dungeon {@code scenes} play in once, as {@code reborn/RebornCheck} goes: then they have somewhere to play. */
    static void land(ServerPlayer p, List<Cutscene> scenes) {
        var server = p.getServer();
        ServerLevel world = NewWorld.world(server);
        switch (landing) {
            case 0 -> {
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 1_000_000, 4, false, false, false));
                System.out.println("FILM_PERF_LAND " + NewWorldAdmin.crossNow(p));
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "heroesevolved newworld land");
                landing++;
            }
            case 1 -> { if (!Landfall.falling(p) && p.level() == world && Reborn.on(server) && FirstTown.plan(world) != null) landing++; }
            case 2 -> {
                BladeWounds.over(p);
                RebornAdmin.to(server, Beat.TRACKER);
                visits = new ArrayList<>(Dungeons.ALL.stream().filter(d -> scenes.stream().anyMatch(c -> d.name().equals(dungeon(c)))).toList());
                landing++;
            }
            case 3 -> {
                if (visits.isEmpty()) landing++;
                else System.out.println("FILM_PERF_LAND " + DungeonAdmin.goNow(p, visits.removeFirst()));
            }
            default -> {
                if (landing++ < 8) return;
                RebornAdmin.to(server, Beat.FAR);
                p.teleportTo(server.overworld(), 200.5, -60, 200.5, 30, 5);
                landed = true;
            }
        }
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!ON) return;
        var mc = Minecraft.getInstance();
        clock++;
        if (mc.getOverlay() != null) return;
        if (!made) {
            // A fresh game folder opens the first-launch accessibility screen; go on to the title screen.
            if (clock > 60 && titleAt < 0 && mc.screen instanceof net.minecraft.client.gui.screens.AccessibilityOnboardingScreen) {
                mc.options.onboardAccessibility = false;
                mc.setScreen(new TitleScreen(true));
            }
            if (mc.screen instanceof TitleScreen) { if (titleAt < 0) titleAt = clock; if (clock == titleAt + 40) setUp(mc); }
            else if (clock % 600 == 0) PreviewQuiet.report("FILM_PERF waiting for the title screen, showing " + (mc.screen == null ? "no screen" : mc.screen.getClass().getName()));
            return;
        }
        if (mc.player == null || mc.getSingleplayerServer() == null) return;
        if (at < 0 && mc.screen instanceof net.minecraft.client.gui.screens.ReceivingLevelScreen) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        age++;
        if (at < 0 && age % 20 == 0) { ClientScreenTintState.clear(); mc.getToasts().clear(); }
        if (age == 104) server(PrologueService::skip);
        if (age == 120) server(p -> {
            CryoChamberService.release(p);
            p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(ModAbilities.TIME_MANIPULATION_ID));
            var world = p.getServer().overworld();
            p.teleportTo(world, 200.5, -60, 200.5, 30, 5);
            p.getInventory().clearContent();
            p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
            p.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
            // As old as the world they play in, whose clock every film is timed by.
            p.getServer().getWorldData().overworldData().setGameTime(AGE);
            if (Boolean.getBoolean("heroes.check.rain")) world.setWeatherParameters(0, 1_000_000, true, false);
        });
        if (age == 140) mc.options.hideGui = false;
        // The first recording rewrites a few of Java's own classes, and what was compiled with them runs slowly again for seconds: not in a film.
        if (age == 160 && !Boolean.getBoolean("heroes.check.nojfr")) try (var first = new jdk.jfr.Recording(jdk.jfr.Configuration.getConfiguration("profile"))) { first.start(); }
        catch (Exception e) { System.out.println("FILM_PERF no recording: " + e); }
        if (reborn() && !landed) {
            if (age >= 200 && age % 20 == 0) server(p -> land(p, SCENES));
            if (age > 6_000) { PreviewQuiet.report("FILM_PERF FAIL the new world was never ready (step " + landing + ")"); PreviewQuiet.quit(); age = -1_000_000; }
            if (at < 0) { waited = age; return; }
        }
        // (Nothing is shown to anyone still waking in the bunker.)
        if (at < 0 && age % 10 == 0) server(p -> waking = com.jayptucker.heroesevolved.story.bunker.BunkerService.isAwakening(p));
        if (at == -1 && age < 900_000 && age >= Math.max(400, waited + 200) && (!waking || age > waited + 2_000)) next(mc);
        if (at < 0) return;
        if (age % 2 == 0) server(p -> { ticks = Cutscenes.ticks(p); showing = Cutscenes.showing(p); });
        since++;
        Cutscene now = SCENES.get(at);
        // A chapter's title stands by in the dark until everyone has loaded: that is no part of the film.
        boolean on = CutscenePreview.filming(now) && (now != Cutscene.CHAPTER_THREE && now != Cutscene.CHAPTER_FOUR || com.jayptucker.heroesevolved.client.effects.ChapterFilm.t(0) > 0);
        if (on && !seen) { seen = true; begin(); }
        if (!on && rolling && ++offFor > 5) end(now, PEOPLE.get(at));
        if (on) offFor = 0;
        if (ticks >= 0 && PEOPLE.get(at) > 1 && !crowded && (now == Cutscene.CHAPTER_THREE || now == Cutscene.CHAPTER_FOUR)) {
            crowded = true;
            int count = PEOPLE.get(at);
            server(p -> CutscenePreview.crowd(p, now, count));
        }
        if (on) bodies(mc, now);
        if (SHOTS > 0 && ticks >= 0 && ticks / SHOTS >= shot) {
            capture = String.format(Locale.ROOT, "%s-%04d.png", now.id, ticks / SHOTS * SHOTS);
            shot = ticks / SHOTS + 1;
        }
        if (since > STUCK) { PreviewQuiet.report("FILM_PERF FAIL " + now.id + " never ended (" + ticks + " ticks in)"); PreviewQuiet.quit(); return; }
        if (since > 40 && !showing && ticks < 0 && !rolling) {
            if (!seen) PreviewQuiet.report("FILM_PERF FAIL " + now.id + " was never on the screen");
            at = -2 - at;
            since = 0;
        }
    }

    private static final Map<Integer, net.minecraft.world.entity.Pose> BODIES = new java.util.HashMap<>();
    /** Says whenever somebody in the film goes down on all fours, or gets up again: a body with no room to stand is put in the swimming pose by the game itself. */
    private static void bodies(Minecraft mc, Cutscene now) {
        for (var who : mc.level.players()) {
            var pose = who.getPose();
            var was = BODIES.put(who.getId(), pose);
            if (pose == was || was == null && pose == net.minecraft.world.entity.Pose.STANDING) continue;
            var room = who.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(who.position()).deflate(1e-7);
            var blocks = new java.util.TreeSet<String>();
            for (var at : net.minecraft.core.BlockPos.betweenClosed(net.minecraft.core.BlockPos.containing(room.minX, room.minY, room.minZ), net.minecraft.core.BlockPos.containing(room.maxX, room.maxY, room.maxZ))) {
                var state = mc.level.getBlockState(at);
                for (var box : state.getCollisionShape(mc.level, at).toAabbs()) if (box.move(at).intersects(room)) blocks.add(at.toShortString() + " " + state.getBlock());
            }
            var entities = mc.level.getEntities(who, room, e -> e.canBeCollidedWith()).stream().map(e -> e.getType().toShortString()).toList();
            System.out.println("FILM_PERF_BODY " + now.id + " tick " + ticks + " " + who.getScoreboardName() + (who == mc.player ? " (self)" : "") + " " + was + " -> " + pose + " at " + who.position()
                    + " forced " + who.getForcedPose() + " in the way: " + blocks + " " + entities);
        }
    }

    @SubscribeEvent public static void between(ClientTickEvent.Post event) {
        if (!ON || at > -2 || ++since < 60) return;
        at = -2 - at;
        if (at + 1 >= SCENES.size()) {
            for (var e : CULPRITS.entrySet()) PreviewQuiet.report("FILM_PERF_GL " + e.getValue()[0] + " times: " + e.getKey());
            PreviewQuiet.report("FILM_PERF finished");
            PreviewQuiet.quit();
            at = -1; age = 1_000_000;
            return;
        }
        next(Minecraft.getInstance());
    }

    private static void next(Minecraft mc) {
        at++;
        since = shot = offFor = 0;
        ticks = -1;
        showing = crowded = seen = false;
        int button = SCENES.get(at).ordinal();
        server(p -> com.jayptucker.heroesevolved.worldwalking.WorldwalkingPreviewLink.alone());
        server(p -> {
            System.out.println("FILM_PERF_PLAY at world age " + p.level().getGameTime() + ": " + AdminEvents.start(p.getServer(), p, AdminEvents.SHOW, button));
            showing = Cutscenes.showing(p);
        });
    }

    // ------------------------------------------------------------------ a server that can't keep up

    private static final int[] STALL = Arrays.stream(System.getProperty("heroes.check.stall", "0/0/0").split("/")).mapToInt(Integer::parseInt).toArray();
    private static int served;
    @SubscribeEvent public static void serve(ServerTickEvent.Post event) {
        if (!ON || STALL[0] + STALL[1] <= 0 || !rolling) return;
        try {
            if (STALL[0] > 0) Thread.sleep(STALL[0]);
            if (STALL[1] > 0 && ++served % Math.max(1, STALL[2] * 20) == 0) Thread.sleep(STALL[1]);
        } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    // ------------------------------------------------------------------ every frame

    /** One frame: ms since the film began, its length, processor and graphics card ms, the world's clock, the camera (x y z yaw pitch roll), heap MB. */
    private static final int WIDE = 13;
    private static final List<double[]> FRAMES = new ArrayList<>(60_000);
    private static final int[] QUERIES = new int[64];
    private static final double[][] WAITING = new double[32][];
    private static int asked;
    private static boolean rolling;
    private static int offFor;
    private static long began, last, drew;
    private static double[] frame;
    private static jdk.jfr.Recording film;

    /** What the render thread was in the middle of during a stall (a frame over 45 ms), looked at every 4 ms: the recording misses what waits in native code. */
    private static final Map<String, int[]> STALLED = new java.util.concurrent.ConcurrentHashMap<>();
    private static volatile long frameAt;
    private static Thread watch;
    private static void watch(Thread render) {
        watch = new Thread(() -> {
            while (true) {
                try { Thread.sleep(4); } catch (InterruptedException e) { return; }
                long at = frameAt;
                if (!rolling || at == 0 || System.nanoTime() - at < 45_000_000L) continue;
                var stack = new StringBuilder();
                int told = 0;
                boolean ours = false;
                for (StackTraceElement e : render.getStackTrace()) {
                    // The innermost, and the first of ours however deep.
                    boolean mine = e.getClassName().startsWith("com.jayptucker");
                    if (++told > 14 && (ours || !mine)) continue;
                    ours |= mine;
                    stack.append(" < ").append(e.getClassName().substring(e.getClassName().lastIndexOf('.') + 1)).append('.').append(e.getMethodName()).append(':').append(e.getLineNumber());
                }
                if (at == frameAt) STALLED.computeIfAbsent(String.format(Locale.ROOT, "%7.0f ms", (at - began) / 1e6) + stack, k -> new int[1])[0]++;
            }
        }, "film-perf-watch");
        watch.setDaemon(true);
        watch.start();
    }

    private static void begin() {
        if (watch == null) watch(Thread.currentThread());
        STALLED.clear();
        FRAMES.clear();
        Arrays.fill(WAITING, null);
        began = last = System.nanoTime();
        rolling = true;
        offFor = 0;
        if (!Boolean.getBoolean("heroes.check.nojfr")) try {
            film = new jdk.jfr.Recording(jdk.jfr.Configuration.getConfiguration("profile"));
            film.enable("jdk.ExecutionSample").withPeriod(java.time.Duration.ofMillis(10));
            film.start();
        } catch (Exception e) { System.out.println("FILM_PERF no recording: " + e); film = null; }
        // (Starting the recording took a moment that is no part of the film.)
        began = last = System.nanoTime();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void pre(RenderFrameEvent.Pre event) {
        if (!ON) return;
        if (Boolean.getBoolean("heroes.check.gldebug")) listen();
        frame = null;
        if (!rolling) return;
        long now = System.nanoTime();
        frame = new double[WIDE];
        frame[0] = (now - began) / 1e6;
        frame[1] = (now - last) / 1e6;
        last = frameAt = now;
        drew = now;
        if (QUERIES[0] == 0) GL15.glGenQueries(QUERIES);
        int q = asked % WAITING.length;
        if (WAITING[q] != null) WAITING[q][3] = (GL33.glGetQueryObjecti64(QUERIES[q * 2 + 1], GL15.GL_QUERY_RESULT) - GL33.glGetQueryObjecti64(QUERIES[q * 2], GL15.GL_QUERY_RESULT)) / 1e6;
        GL33.glQueryCounter(QUERIES[q * 2], GL33.GL_TIMESTAMP);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST) public static void post(RenderFrameEvent.Post event) {
        if (!ON) return;
        var mc = Minecraft.getInstance();
        if (frame != null && rolling) {
            int q = asked++ % WAITING.length;
            GL33.glQueryCounter(QUERIES[q * 2 + 1], GL33.GL_TIMESTAMP);
            WAITING[q] = frame;
            frame[2] = (System.nanoTime() - drew) / 1e6;
            var camera = mc.gameRenderer.getMainCamera();
            var look = new org.joml.Vector3f(camera.getLookVector());
            var up = camera.getUpVector();
            frame[4] = mc.level == null ? 0 : mc.level.getGameTime() + (double) event.getPartialTick().getGameTimeDeltaPartialTick(true);
            frame[5] = camera.getPosition().x; frame[6] = camera.getPosition().y; frame[7] = camera.getPosition().z;
            frame[8] = Math.toDegrees(Math.atan2(-look.x, look.z)); frame[9] = Math.toDegrees(Math.asin(Math.clamp(look.y, -1, 1)));
            frame[10] = Math.toDegrees(Math.asin(Math.clamp(up.y, -1, 1)));
            frame[11] = (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / 1048576.0;
            frame[12] = java.lang.management.ManagementFactory.getThreadMXBean().getCurrentThreadCpuTime() / 1e6;
            FRAMES.add(frame);
        }
        if (capture == null) return;
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path f = mc.gameDirectory.toPath().resolve("screenshots").resolve(capture);
            Files.createDirectories(f.getParent());
            image.writeToFile(f);
        } catch (Exception e) { System.out.println("FILM_PERF could not photograph " + capture + ": " + e); }
        capture = null;
    }

    private static void end(Cutscene c, int people) {
        rolling = false;
        String name = c.id + (people > 1 ? "x" + people : "");
        Path folder = Minecraft.getInstance().gameDirectory.toPath().resolve("film-perf");
        try {
            Files.createDirectories(folder);
            var out = new StringBuilder("ms,frame,cpu,gpu,world,x,y,z,yaw,pitch,up,heap,work\n");
            for (double[] f : FRAMES) {
                for (int i = 0; i < WIDE; i++) out.append(i > 0 ? "," : "").append(String.format(Locale.ROOT, i == 4 ? "%.4f" : "%.5f", f[i]));
                out.append('\n');
            }
            Files.writeString(folder.resolve(name + ".csv"), out);
            var stalls = new StringBuilder();
            new TreeMap<>(STALLED).forEach((k, n) -> stalls.append(n[0]).append(" x ").append(k).append('\n'));
            Files.writeString(folder.resolve(name + ".stalls.txt"), stalls);
            if (film != null) { film.stop(); film.dump(folder.resolve(name + ".jfr")); film.close(); film = null; }
        } catch (java.io.IOException e) { PreviewQuiet.report("FILM_PERF FAIL could not write " + name + ": " + e); }
        System.out.println("FILM_PERF_DONE " + name + " " + FRAMES.size() + " frames");
    }

    // ------------------------------------------------------------------ who makes an OpenGL error

    private static final Map<String, int[]> CULPRITS = new TreeMap<>();
    private static GLDebugMessageCallback listener;
    private static void listen() {
        if (listener != null) return;
        listener = GLDebugMessageCallback.create((source, type, id, severity, length, message, user) -> {
            if (type != GL43.GL_DEBUG_TYPE_ERROR) return;
            var stack = new StringBuilder(GLDebugMessageCallback.getMessage(length, message)).append(" <-");
            int told = 0;
            for (StackTraceElement e : Thread.currentThread().getStackTrace()) {
                String in = e.getClassName();
                if (in.startsWith("java.") || in.startsWith("org.lwjgl.") || in.contains("FilmPerf")) continue;
                stack.append(' ').append(in.substring(in.lastIndexOf('.') + 1)).append('.').append(e.getMethodName()).append(':').append(e.getLineNumber());
                if (++told >= 9) break;
            }
            CULPRITS.computeIfAbsent(stack.toString(), k -> new int[1])[0]++;
        });
        GL11.glEnable(GL43.GL_DEBUG_OUTPUT);
        GL11.glEnable(GL43.GL_DEBUG_OUTPUT_SYNCHRONOUS);
        GL43.glDebugMessageCallback(listener, 0);
        GL43.glDebugMessageControl(GL11.GL_DONT_CARE, GL11.GL_DONT_CARE, GL11.GL_DONT_CARE, (int[]) null, true);
    }
}
