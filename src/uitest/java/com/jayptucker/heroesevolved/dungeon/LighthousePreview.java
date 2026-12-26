package com.jayptucker.heroesevolved.dungeon;

import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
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
import java.util.ArrayDeque;
import java.util.function.Consumer;

import static com.jayptucker.heroesevolved.dungeon.LighthouseGeometry.*;

/**
 * The lighthouse with no sea, photographed where it really stands in the new world: from outside by day and by night, every floor of the
 * house and of the cellar, its mirrors as they turn, and the light that comes down. Run with
 * {@code ./gradlew runClient --init-script tools/lighthouse-preview.init.gradle}; shots land in {@code build/lighthouse-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class LighthousePreview {
    private static final String TAG = "LIGHTHOUSE_PREVIEW";
    private static final Dungeon PLAN = Dungeons.byName(Lighthouse.NAME);
    /** Only the cellar wants the first town and its story: choosing it takes a while. */
    private static final boolean TOWN = System.getProperty("heroes.preview.scenes", ".*").startsWith("cellar");
    private record Step(int after, Runnable run) {}
    private static final ArrayDeque<Step> STEPS = new ArrayDeque<>();
    private static boolean started, planned;
    private static int ticks, age, wait, photos;
    private static String pending;
    private static volatile Run run;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.lighthouse"); }

    // ------------------------------------------------------------------ the driver

    private static void then(int wait, Runnable step) { STEPS.add(new Step(wait, step)); }
    private static void server(int wait, Consumer<ServerPlayer> action) {
        then(wait, () -> {
            var mc = Minecraft.getInstance();
            var id = mc.player.getUUID();
            var server = mc.getSingleplayerServer();
            server.execute(() -> PreviewQuiet.guard("server step", () -> action.accept(server.getPlayerList().getPlayer(id))));
        });
    }
    /** Looks from one spot of its own numbers to another, and photographs it {@code settle} ticks later. */
    private static void shot(int settle, String name, double x, double y, double z, double lx, double ly, double lz) {
        then(0, () -> TempestCamera.fix(run.world(x, y, z), run.world(lx, ly, lz)));
        snap(settle, name);
    }
    /** The same, from an angle and a distance off the middle of the tower to another. */
    private static void round(int settle, String name, double deg, double r, double y, double toDeg, double toR, double toY) {
        double a = Math.toRadians(deg), b = Math.toRadians(toDeg);
        shot(settle, name, MX + Math.cos(a) * r, y, MZ + Math.sin(a) * r, MX + Math.cos(b) * toR, toY, MZ + Math.sin(b) * toR);
    }
    private static void snap(int wait, String name) { then(wait, () -> pending = name + ".png"); then(2, () -> {}); }
    private static void put(int wait, double x, double y, double z, float yaw) {
        server(wait, p -> { Vec3 at = run.world(x, y, z); p.teleportTo(run.level, at.x, at.y, at.z, yaw, 0); p.setDeltaMovement(Vec3.ZERO); Dungeons.rightly(p, at); });
    }
    private static void mode(GameType type) {
        server(0, p -> {
            p.setGameMode(type);
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 200_000, 4, false, false, false));
            p.setHealth(p.getMaxHealth());
            if (type == GameType.CREATIVE) { p.getAbilities().flying = true; p.onUpdateAbilities(); }
        });
    }
    private static void time(int of) { server(0, p -> p.getServer().overworld().setDayTime(of)); then(20, () -> {}); }

    // ------------------------------------------------------------------ the scenes

    private static void scene(String name, Runnable scene) { if (name.matches(System.getProperty("heroes.preview.scenes", ".*"))) scene.run(); }

    private static void plan() {
        scene("outside", LighthousePreview::outside);
        scene("rooms", LighthousePreview::rooms);
        scene("under", LighthousePreview::under);
        scene("far", LighthousePreview::far);
        then(10, () -> {
            PreviewQuiet.report(TAG + " photographed " + photos);
            PreviewQuiet.quit();
        });
    }

    private static void outside() {
        mode(GameType.CREATIVE);
        put(0, 4.5, 30, MZ, -90);
        shot(120, "a1-from-the-jetty", -14, 28, 6, 40, 52, MZ);
        shot(10, "a2-the-door", 14, 26.7, 19.5, 34, 28, MZ);
        shot(10, "a3-from-the-field", -20, 34, 74, CX, 56, MZ);
        shot(10, "a4-the-lamp-room", 14, 80, -16, CX, 72, MZ);
        time(18_000);
        shot(40, "a5-night", -20, 34, 74, CX, 56, MZ);
        shot(10, "a6-night-jetty", -4, 27, 14, 40, 50, MZ);
        time(5_000);
    }
    private static void rooms() {
        time(18_000);
        mode(GameType.SPECTATOR);
        put(0, CX - 6, GROUND + 2, CZ, -90);
        round(80, "b1-hall", 178, 9.2, GROUND + 4.6, 330, 4, GROUND + 3);
        round(6, "b2-hall-stair", 150, 8.6, GROUND + 5.5, 0, 9, GROUND + 3);
        round(6, "b3-hall-mirror", 200, 8, GROUND + 3.4, 90, 4, GROUND + 2.4);
        server(0, p -> Lighthouse.mirror(run, 0).round(1.6F));
        round(50, "b4-mirror-half", 200, 8, GROUND + 3.4, 90, 4, GROUND + 2.4);
        server(0, p -> Lighthouse.mirror(run, 0).round(3));
        round(50, "b5-mirror-round", 200, 8, GROUND + 3.4, 90, 4, GROUND + 2.4);
        put(0, CX - 5, HOUSE[1] + 2, CZ - 3, -90);
        round(40, "b6-bunks", 250, 8.6, HOUSE[1] + 5, 60, 5, HOUSE[1] + 2);
        put(0, CX - 5, HOUSE[2] + 2, CZ - 3, -90);
        round(40, "b7-watch", 120, 8.6, HOUSE[2] + 5, 290, 6, HOUSE[2] + 4);
        put(0, CX - 5, LAMP + 2, CZ - 3, -90);
        round(40, "b8-lamp-room", 150, 10.8, LAMP + 5, 330, 5, LAMP + 3);
        round(6, "b9-lamp-room-low", 60, 10.6, LAMP + 2.6, 240, 6, LAMP + 4);
    }
    /** Its light from as far off as the first town is, all the way round, and then from its own field. */
    private static void far() {
        mode(GameType.CREATIVE);
        time(18_000);
        put(0, CX + 390, GROUND + 80, MZ, 90);
        for (int i = 0; i < 6; i++) shot(i == 0 ? 160 : 66, "d" + (i + 1) + "-from-the-town", CX + 390, GROUND + 80, MZ, CX, LAMP, MZ);
        put(0, 4.5, 30, MZ, -90);
        for (int i = 0; i < 4; i++) shot(i == 0 ? 120 : 100, "e" + (i + 1) + "-from-the-field", -20, 34, 74, CX, 60, MZ);
    }
    private static void under() {
        mode(GameType.SPECTATOR);
        put(0, CX + 5, 2, CZ, 90);
        server(0, p -> { for (int i = 0; i < 3; i++) Lighthouse.mirror(run, i).round(0); });
        round(60, "c1-store-dark", 20, 9, 5, 190, 8, 2);
        server(0, p -> Lighthouse.mirror(run, 0).round(3));
        round(50, "c2-store-lit", 20, 9, 5, 190, 8, 2);
        server(0, p -> { for (int i = 0; i < 3; i++) Lighthouse.mirror(run, i).round(3); if (Lighthouse.plate(run, 0) != null) Lighthouse.plate(run, 0).round(2); });
        round(50, "c3-store-plate", 20, 7, 2.6, 200, 6, 6);
        put(0, CX + 5, 10, CZ, 90);
        round(30, "c4-oil", 60, 9.5, 13, 230, 8, 10);
        put(0, CX + 5, 18, CZ, 90);
        round(30, "c5-works", 60, 9.5, 21, 230, 8, 19);
    }

    // ------------------------------------------------------------------ the clock

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(14);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Lighthouse-" + System.currentTimeMillis(),
                    new LevelSettings("Lighthouse preview", GameType.CREATIVE, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(77L, TOWN, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (age >= 100) mc.getToasts().clear();
        ++age;
        var server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        if (age == 104) { server.execute(() -> PrologueService.skip(server.getPlayerList().getPlayer(id))); return; }
        if (age == 110) {
            server.execute(() -> PreviewQuiet.guard("build", () -> {
                ServerPlayer p = server.getPlayerList().getPlayer(id);
                CryoChamberService.release(p);
                p.setGameMode(GameType.CREATIVE);
                p.removeAllEffects();
                p.getAbilities().flying = true; p.onUpdateAbilities();
                ServerLevel level = server.getLevel(NewWorld.WORLD);
                server.overworld().setDayTime(5_000);
                level.setWeatherParameters(24000, 0, false, false);
                p.teleportTo(level, .5, 160, .5, -90, 0);
                p.getAbilities().flying = true; p.onUpdateAbilities();
                if (TOWN) com.jayptucker.heroesevolved.town.FirstTown.await(level);
                long from = System.nanoTime();
                Dungeons.placeNow(level, PLAN, p.position());
                PreviewQuiet.report(TAG + " a place chosen in " + (System.nanoTime() - from) / 1_000_000 + " ms");
                // (Forty places at random: now and then none of them is wide and dry enough.)
                for (int i = 0; i < 6 && Dungeons.run(Lighthouse.NAME) == null; i++) PreviewQuiet.report(TAG + " " + DungeonAdmin.goNow(p, PLAN) + " (" + (System.nanoTime() - from) / 1_000_000 + " ms)");
                run = Dungeons.run(Lighthouse.NAME);
                PreviewQuiet.check(TAG, run != null, "it stands somewhere in the new world: " + DungeonAdmin.status(server));
            }));
            return;
        }
        if (age == 200) { mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN); mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); }
        if (age < 240) return;
        if (run == null) { if (age > 2400) { PreviewQuiet.report(TAG + " FAIL it was never built"); PreviewQuiet.quit(); } return; }
        if (!planned) { planned = true; plan(); }
        if (mc.level.dimension() != NewWorld.WORLD) return;
        wait++;
        while (!STEPS.isEmpty() && wait >= STEPS.peek().after()) {
            Step step = STEPS.poll();
            wait = 0;
            PreviewQuiet.guard("step", step.run());
            if (!STEPS.isEmpty() && STEPS.peek().after() > 0) break;
        }
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        if (pending == null) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            photos++;
            System.out.println(TAG + " capture " + pending);
        } catch (Exception ex) { PreviewQuiet.report(TAG + " FAIL capture " + pending + ": " + ex); }
        pending = null;
    }
}
