package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.guynorman.GuyAct;
import com.jayptucker.heroesevolved.guynorman.GuyBlade;
import com.jayptucker.heroesevolved.guynorman.GuyFight;
import com.jayptucker.heroesevolved.guynorman.GuyGeometry;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * Guynorman's fight in a yard of its own, each of his moves from its sketch's own camera (tools/effect-sketches/guynorman.js), so the
 * two can be laid side by side: {@code ./gradlew runClient --init-script tools/guynorman-preview.init.gradle [-Pparts=him,slam,...] [-Pfilm]};
 * shots land in {@code build/guynorman-preview/screenshots/}. {@code -Pfilm}: every tick of every scene as a frame. Places are the
 * sketches': blocks in front of him, up, and to his right.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class GuynormanPreview {
    private interface Step { boolean run(Minecraft mc, ServerPlayer p); }
    private record Shot(String name) {}
    private static final String ALL = "him,slam,sweep,yard,rods,cold,still,shove,hurl,haul,split,wedge,break,dark,down,three,eyes";
    private static final Set<String> PARTS = Set.of(System.getProperty("heroes.preview.guynorman.parts", ALL).split(","));
    private static final boolean FILM = Boolean.getBoolean("heroes.preview.guynorman.film");
    private static final Vec3 HOME = new Vec3(600.5, -60, 600.5);
    /** He faces east. */
    private static final float YAW = -90;
    private static final List<Object> SCRIPT = new ArrayList<>();
    private static final AtomicInteger STATE = new AtomicInteger();   // 0 idle, 1 running, 2 done, 3 not yet
    private static boolean started;
    private static int ticks, age, index, waitUntil, retries, expected, taken, failures, frame;
    private static String pending, filming;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.guynorman"); }
    private static void fail(String why) { failures++; PreviewQuiet.report("GUY FAIL " + why); }
    private static void run(Step s) { SCRIPT.add(s); }
    private static void then(Consumer<ServerPlayer> s) { SCRIPT.add((Step) (mc, p) -> { s.accept(p); return true; }); }
    private static void wait(int n) { SCRIPT.add(n); }
    private static void shot(String name) { SCRIPT.add(new Shot(name)); expected++; }
    private static Vec3 spot(double ahead, double up, double right) { return GuyGeometry.ahead(HOME, YAW, ahead, right).add(0, up, 0); }

    /** The sketch's own camera: round {@code (ahead, up, right)}, at its yaw and pitch, {@code dist} off. */
    private static void camera(double ahead, double up, double right, double yaw, double pitch, double dist) {
        run((mc, p) -> {
            double d = dist * 1.05, cp = Math.cos(pitch);
            Vec3 at = spot(ahead, up, right), eye = spot(ahead - Math.cos(yaw) * cp * d, up + Math.sin(pitch) * d, right - Math.sin(yaw) * cp * d);
            mc.execute(() -> { TempestCamera.fix(eye, at); mc.options.hideGui = true; mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); });
            return true;
        });
    }
    private static void eyes(boolean hud) { run((mc, p) -> { mc.execute(() -> { TempestCamera.fix(null, null); mc.options.hideGui = !hud; mc.options.setCameraType(CameraType.FIRST_PERSON); }); return true; }); }

    /** The player there, looking at him. */
    private static void you(double ahead, double right) { then(p -> put(p, ahead, 0, right)); }
    private static void put(ServerPlayer p, double ahead, double up, double right) {
        Vec3 at = spot(ahead, up, right), to = HOME.subtract(at);
        p.teleportTo(p.serverLevel(), at.x, at.y, at.z, (float) Math.toDegrees(Math.atan2(-to.x, to.z)), up > 0 ? 30 : -12);
        p.setDeltaMovement(Vec3.ZERO);
    }
    /** A fresh fight: him at {@code ahead}, in {@code part}. */
    private static void fresh(double ahead, double right, int part) {
        then(p -> {
            GuyFight.stop();
            yard(p.serverLevel());
            GuyFight f = GuyFight.begin(p.serverLevel(), HOME, List.of(p));
            if (f == null || f.him() == null) { fail("no fight"); return; }
            for (int i = 1; i < part; i++) GuyFight.nextPart();
            Vec3 at = spot(ahead, 0, right);
            f.him().teleportTo(at.x, at.y, at.z);
            f.him().face(YAW);
            GuyFight.waits(100_000);
        });
        wait(part > 1 ? 70 : 12);
        then(p -> { GuyFight f = GuyFight.now(); if (f == null || f.him() == null) return; Vec3 at = spot(ahead, 0, right); f.him().teleportTo(at.x, at.y, at.z); f.him().face(YAW); GuyFight.waits(100_000); });
        wait(8);
    }
    /** {@code what} from the start, photographed {@code at} so many ticks in (rising). */
    private static void cast(GuyAct what, String name, int... at) {
        then(p -> { if (!GuyFight.castNow(what)) fail(name + " wouldn't start"); GuyFight.waits(100_000); });
        roll(name);
        int was = 0;
        for (int t : at) { wait(t - was); was = t; if (FILM) continue; shot(name + "-" + t); }
        if (FILM) wait(Math.max(4, what.length + 20 - was));
        cut();
    }
    private static void roll(String name) { if (FILM) run((mc, p) -> { filming = name; frame = 0; return true; }); }
    private static void cut() { if (FILM) run((mc, p) -> { filming = null; return true; }); }

    /** Grass, with the paved middle and the low wall of the yard the sketches stand in. */
    private static void yard(ServerLevel level) {
        for (int x = -14; x <= 14; x++) for (int z = -14; z <= 14; z++) {
            BlockPos at = BlockPos.containing(HOME).offset(x, -1, z);
            int roll = Math.floorMod(x * 31 + z * 17 + x * z * 7, 11);
            boolean paved = Math.max(Math.abs(x), Math.abs(z)) <= 9;
            level.setBlock(at, (paved ? roll < 6 ? Blocks.STONE_BRICKS : roll < 9 ? Blocks.CRACKED_STONE_BRICKS : Blocks.ANDESITE : Blocks.GRASS_BLOCK).defaultBlockState(), 2);
            for (int y = 0; y < 8; y++) if (!level.getBlockState(at.above(1 + y)).isAir()) level.setBlock(at.above(1 + y), Blocks.AIR.defaultBlockState(), 2);
        }
    }

    private static void build() {
        run((mc, p) -> { p.setGameMode(GameType.SURVIVAL); p.setInvulnerable(false); mc.execute(() -> mc.options.hideGui = true); p.getServer().overworld().setDayTime(Long.getLong("heroes.preview.guynorman.time", 12_900L)); put(p, 5, 0, 0); return true; });
        then(p -> yard(p.serverLevel()));
        wait(60);
        if (PARTS.contains("him")) {
            fresh(0, 0, 1);
            you(2.2, -3.1);
            camera(.8, 2.6, .6, Math.PI + .42, .1, 10.5); wait(6); shot("him-one"); wait(30); shot("him-one-b");
            camera(.8, 2.6, .6, Math.PI + 1.7, .1, 10.5); wait(4); shot("him-side");
            camera(.8, 2.6, .6, .3, .1, 10.5); wait(4); shot("him-back");
            camera(-.4, 4.1, .5, Math.PI + .3, .04, 4.2); wait(4); shot("him-face");
            you(6.5, .5); eyes(true); wait(8); shot("him-eyes");
        }
        if (PARTS.contains("three")) {
            fresh(0, 0, 3); you(2.2, -3.1);
            camera(.8, 3.2, .6, Math.PI + .42, .1, 13.5); wait(6); shot("three"); wait(20); shot("three-b");
        }
        if (PARTS.contains("slam")) {
            you(4.4, 1.2); fresh(-1.6, 0, 1);
            camera(2.2, 2, 0, Math.PI + .95, .24, 13.5); wait(4);
            then(p -> { if (!GuyFight.castNow(GuyAct.SLAM)) fail("slam wouldn't start"); GuyFight.waits(100_000); });
            roll("slam");
            wait(10); shot("slam-10"); wait(12); shot("slam-22"); you(5.4, -3.4); wait(5); shot("slam-27"); wait(4); shot("slam-31"); wait(4); shot("slam-35"); wait(12); shot("slam-47"); wait(20);
            cut();
            cast(GuyAct.CLOSE, "close", 6, 12, 15, 18, 24, 40);
        }
        if (PARTS.contains("sweep")) {
            you(4.6, 0); fresh(-1.6, 0, 1); camera(1.6, 1.4, 0, Math.PI + .35, .42, 14); wait(4);
            cast(GuyAct.SWEEP, "sweep", 10, 20, GuyGeometry.SWEEP_STARTS + 4, GuyGeometry.SWEEP_STARTS + 10, 50, 62, 80, 88);
        }
        if (PARTS.contains("yard")) {
            you(5.4, .4); fresh(-3, 0, 1); camera(2.6, 2.6, .2, Math.PI + .72, .17, 14.5); wait(4);
            cast(GuyAct.YARD, "yard", 12, 30, 60, 90, 104, 110, 118, 126);
        }
        if (PARTS.contains("rods")) {
            you(5, 0); fresh(-2.4, 0, 1); camera(3.2, 1.6, 0, Math.PI + .62, .33, 15); wait(4);
            cast(GuyAct.RODS, "rods", 10, 22, 34, 50, 70, GuyGeometry.CIRCUIT - 3, GuyGeometry.CIRCUIT + 3, GuyGeometry.CIRCUIT + 10);
        }
        if (PARTS.contains("cold")) {
            you(8, 0); fresh(-3, 0, 1); camera(2.2, 1.6, 0, Math.PI + 1.0, .3, 15); wait(4);
            cast(GuyAct.COLD, "cold", 12, GuyGeometry.COLD_STARTS + 4, GuyGeometry.COLD_STARTS + 16, GuyGeometry.COLD_STARTS + 40, GuyGeometry.COLD_STARTS + 60, GuyGeometry.COLD_STARTS + 90);
        }
        if (PARTS.contains("still")) {
            you(5, 1); fresh(-1.6, 0, 3); camera(2.8, 1.9, 1, Math.PI + .7, .32, 17); wait(4);
            cast(GuyAct.STILL, "still", 14, GuyGeometry.PATCH_FILLS - 4, GuyGeometry.PATCH_FILLS + 6, GuyGeometry.PATCH_FILLS + 30, GuyGeometry.PATCH_FILLS + 44, 90);
        }
        if (PARTS.contains("shove")) { you(1.8, .5); fresh(0, 0, 1); camera(1, 2, 0, Math.PI + 1.2, .2, 11); wait(4); cast(GuyAct.SHOVE, "shove", 6, 10, 14, 20); }
        if (PARTS.contains("hurl")) { you(11, 1); fresh(-4, 0, 1); camera(3, 2.4, 0, Math.PI + 1.15, .2, 17); wait(4); cast(GuyAct.HURL, "hurl", 10, 18, 24, 28, 34, 40); }
        if (PARTS.contains("haul")) { you(9, 0); fresh(-6, 0, 1); camera(0, 2.2, 0, Math.PI + 1.3, .16, 16); wait(4); cast(GuyAct.HAUL, "haul", 12, 22, 28, 36, 46, 60); }
        if (PARTS.contains("split")) {
            you(4, -2); fresh(0, 0, 1); camera(-.1, 2.5, 2.2, Math.PI + .02, .12, 11.5); wait(4);
            cast(GuyAct.SPLIT, "split", 8, 20, 50, 80, 110, 130, 150, 165);
        }
        if (PARTS.contains("wedge")) {
            you(3, 1.5); fresh(0, 0, 1); camera(-.1, 2.5, 2.2, Math.PI + .02, .12, 11.5); wait(4);
            then(p -> GuyFight.castNow(GuyAct.SPLIT)); wait(50);
            then(p -> { if (!GuyFight.wedgeNow()) fail("nothing to wedge"); }); wait(12); shot("wedge-12"); wait(40); shot("wedge-52");
        }
        if (PARTS.contains("break")) for (GuyBlade blade : GuyBlade.values()) {
            you(5, 0); fresh(-1.2, 0, 1); camera(.4, 2.8, 1.5, Math.PI + .55, .1, 11.5); wait(4);
            then(p -> { if (!GuyFight.breakNow(blade)) fail(blade + " wouldn't break"); });
            String name = "break-" + blade.name().toLowerCase(java.util.Locale.ROOT);
            roll(name); wait(3); shot(name + "-3"); wait(11); shot(name + "-14"); wait(26); shot(name + "-40"); if (FILM) wait(60); cut();
        }
        if (PARTS.contains("dark")) { you(5, 0); fresh(-1.2, 0, 1); camera(.4, 3.4, 0, Math.PI + .85, .12, 15.5); wait(4); cast(GuyAct.DARK, "dark", 14, 34, 70); }
        if (PARTS.contains("down")) { you(5, 0); fresh(-1.2, 0, 3); camera(.4, 2.6, 0, Math.PI + .85, .16, 14); wait(4); cast(GuyAct.DOWN, "down", 12, 30, 60, 110); }
        if (PARTS.contains("eyes")) {
            you(6, 1); fresh(-1, 0, 2); eyes(true); wait(4);
            cast(GuyAct.SLAM, "eyes-slam", 14, 26, 31, 44);
            cast(GuyAct.CLOSE, "eyes-close", 12, 15);
        }
        then(p -> GuyFight.stop()); wait(4);
    }

    /** The camera's own player must outlive every blow. */
    @SubscribeEvent public static void keep(net.neoforged.neoforge.event.tick.ServerTickEvent.Post e) {
        if (!on() || age < 60) return;
        for (ServerPlayer p : e.getServer().getPlayerList().getPlayers()) { p.setHealth(p.getMaxHealth()); p.clearFire(); p.getFoodData().setFoodLevel(20); }
    }
    @SubscribeEvent public static void hurt(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent e) {
        if (on() && e.getEntity() instanceof ServerPlayer) { System.out.println("GUY hits for " + e.getAmount()); e.setAmount(Math.min(e.getAmount(), 6)); }
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            mc.options.gamma().set(.5);
            mc.options.renderDistance().set(6);
            mc.options.fov().set(57);   // the sketches' own
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Guynorman-" + System.currentTimeMillis(),
                    new LevelSettings("Guynorman preview", GameType.CREATIVE, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT), new WorldOptions(20261225L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        mc.getToasts().clear();
        age++;
        var server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        if (age == 60) {
            server.execute(() -> {
                ServerPlayer p = server.getPlayerList().getPlayer(id);
                com.jayptucker.heroesevolved.story.prologue.PrologueService.skip(p);
                com.jayptucker.heroesevolved.story.bunker.CryoChamberService.release(p);
            });
            build();
            waitUntil = age + 40;
            return;
        }
        if (age > 60 && filming != null && pending == null) pending = filming + "-t" + String.format("%04d", frame++);
        if (age < 60 || age < waitUntil || pending != null && filming == null) return;
        while (true) {
            if (index >= SCRIPT.size()) {
                if (index++ == SCRIPT.size()) {
                    System.out.println("GUY took " + taken + " of " + expected + ", " + failures + " failure(s)");
                    if (failures > 0 || taken < expected && !FILM) PreviewQuiet.report("GUY FAIL " + failures + " failure(s), " + taken + " of " + expected + " shots");
                    PreviewQuiet.quit();
                }
                return;
            }
            Object next = SCRIPT.get(index);
            if (next instanceof Integer n) { index++; waitUntil = age + n; if (n > 0) return; continue; }
            if (next instanceof Shot s) { index++; if (filming != null) continue; pending = s.name; return; }
            Step step = (Step) next;
            if (STATE.get() == 0) {
                STATE.set(1);
                server.execute(() -> {
                    boolean done = true;
                    try { done = step.run(mc, server.getPlayerList().getPlayer(id)); } catch (RuntimeException error) { fail("step " + index + ": " + error); error.printStackTrace(); }
                    STATE.set(done ? 2 : 3);
                });
                return;
            }
            if (STATE.get() == 1) return;
            if (STATE.getAndSet(0) == 3 && ++retries < 900) { waitUntil = age + 2; return; }
            index++;
        }
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        if (!on() || pending == null) return;
        var mc = Minecraft.getInstance();
        try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path dir = mc.gameDirectory.toPath().resolve("screenshots");
            Files.createDirectories(dir);
            image.writeToFile(dir.resolve(pending + ".png"));
            taken++;
        } catch (Exception error) { PreviewQuiet.report("GUY FAIL capture: " + error); }
        pending = null;
    }
}
