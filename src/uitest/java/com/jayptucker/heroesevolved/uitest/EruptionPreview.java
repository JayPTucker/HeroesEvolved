package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.client.effects.EruptionFilm;
import com.jayptucker.heroesevolved.flare.EruptionGeometry;
import com.jayptucker.heroesevolved.flare.SolarFlare;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;

/**
 * The eruption film (flare/EruptionGeometry, client/effects/EruptionFilm and setpiece/EruptionArt), as the console's
 * Start the countdown plays it for everyone online: photographs through all five shots, then the sky once it is over,
 * then a replay skipped by holding Sneak (the film stops here; the server keeps its watcher safe to the end). Run with
 * {@code ./gradlew runClient --init-script tools/eruption-preview.init.gradle}; shots land in
 * {@code build/eruption-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class EruptionPreview {
    /** Film ticks to photograph: two or more in every shot, and the cuts' blacks and the strike's white. */
    private static final int[] AT = {8, 30, 50, 70, 92, 110, 150, 200, 226, 250, 262, 268, 285, 320, 345, 372, 385, 420, 460, 480, 540, 600, 632};
    private static boolean started, filmSeen, skipped;
    private static int ticks, age, photos, startAt = -1, replayAt = -1, lastFilm = -1;
    private static String pending;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.eruption"); }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            try { action.accept(server.getPlayerList().getPlayer(id)); }
            catch (RuntimeException error) { PreviewQuiet.report("ERUPTION_PREVIEW FAIL step at " + age + ": " + error); error.printStackTrace(); }
        });
    }

    private static void shot(String name) { pending = "eruption-" + name + ".png"; }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Eruption-" + System.currentTimeMillis(),
                    new LevelSettings("Eruption preview", GameType.SURVIVAL, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(91L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (age >= 100) mc.getToasts().clear();
        ++age;
        if (age == 104) { server(mc, PrologueService::skip); return; }
        if (age == 110) {
            server(mc, p -> {
                CryoChamberService.release(p);
                p.setGameMode(GameType.SURVIVAL);
                p.removeAllEffects();
                var world = p.getServer().overworld();
                world.setWeatherParameters(24000, 0, false, false);
                world.setDayTime(2500);
                p.teleportTo(world, 150.5, -60, 96.5, -90, -25);
                SolarFlare.clear(p.getServer());
            });
            return;
        }
        if (age == 170) { mc.options.guiScale().set(2); mc.resizeDisplay(); mc.options.hideGui = false; mc.setScreen(null); }
        if (age == 180) {
            startAt = age;
            server(mc, p -> {
                System.out.println("ERUPTION_PREVIEW " + SolarFlare.start(p.getServer()));
                if (!SolarFlare.watching(p)) PreviewQuiet.report("ERUPTION_PREVIEW FAIL the film isn't keeping its watcher safe");
            });
        }
        if (startAt < 0) return;
        float t = EruptionFilm.t(0);
        if (t >= 0 && replayAt < 0) {
            filmSeen = true;
            int film = (int) t;
            for (int i = lastFilm + 1; i <= film; i++)
                for (int k = 0; k < AT.length; k++) if (i == AT[k] && film - i < 2) shot(String.format("%02d-t%03d-%s", k + 1, AT[k], EruptionGeometry.shot(AT[k]).name().toLowerCase()));
            lastFilm = film;
        }
        int after = startAt + EruptionGeometry.LENGTH + 30;
        // The sky once it is over: the storm's sun in the east.
        if (age == after) server(mc, p -> { p.setYRot(-90); p.setXRot(-30); p.connection.teleport(p.getX(), p.getY(), p.getZ(), -90, -30); });
        if (age == after + 30) shot("24-after-the-film");
        // A replay from the console, skipped by holding Sneak.
        if (age == after + 40) { replayAt = age; server(mc, p -> System.out.println("ERUPTION_PREVIEW " + com.jayptucker.heroesevolved.admin.AdminEvents.start(p.getServer(), p, "flare", 3))); }
        if (replayAt >= 0 && age == replayAt + 70) shot("25-replay-skip-hint");
        if (replayAt >= 0 && age == replayAt + 72) mc.options.keyShift.setDown(true);
        if (replayAt >= 0 && age == replayAt + 84) shot("26-replay-skip-held");
        if (replayAt >= 0 && age == replayAt + 100) {
            mc.options.keyShift.setDown(false);
            skipped = !EruptionFilm.playing();
            server(mc, p -> {
                if (!SolarFlare.watching(p)) PreviewQuiet.report("ERUPTION_PREVIEW FAIL a skip ended the watcher's protection early");
            });
        }
        if (replayAt >= 0 && age == replayAt + 110) shot("27-after-skip");
        if (replayAt >= 0 && age == replayAt + 130) {
            boolean pass = filmSeen && skipped && photos >= AT.length + 4;
            if (!filmSeen) PreviewQuiet.report("ERUPTION_PREVIEW FAIL the film never played");
            if (!skipped) PreviewQuiet.report("ERUPTION_PREVIEW FAIL holding Sneak didn't skip the replay");
            if (photos < AT.length + 4) PreviewQuiet.report("ERUPTION_PREVIEW FAIL only " + photos + " photos");
            System.out.println("ERUPTION_PREVIEW_RESULT " + (pass ? "PASS" : "FAIL") + ": " + photos + " photos, skipped " + skipped);
            server(mc, p -> SolarFlare.clear(p.getServer()));
            PreviewQuiet.quit();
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
            System.out.println("ERUPTION_CAPTURE " + pending);
        } catch (Exception ex) { PreviewQuiet.report("ERUPTION_PREVIEW FAIL capture " + pending + ": " + ex); }
        pending = null;
    }
}
