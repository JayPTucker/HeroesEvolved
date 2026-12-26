package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.network.ClientEclipseState;
import com.jayptucker.heroesevolved.client.FlareClient;
import com.jayptucker.heroesevolved.data.EclipseCalendar;
import com.jayptucker.heroesevolved.data.EclipseSky;
import com.jayptucker.heroesevolved.data.EclipseTimeline;
import com.jayptucker.heroesevolved.events.EclipseService;
import com.jayptucker.heroesevolved.flare.SolarFlare;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.newworld.NewWorldAdmin;
import com.jayptucker.heroesevolved.render.FlareSkyRenderer;
import com.mojang.blaze3d.platform.NativeImage;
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
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The new world's Eclipse (flag {@code heroes.preview.new_eclipse}): the moon over that world's struck sun at every stage,
 * close and wide; the same with the flare half way and nearly here; the ground under totality; and then the real one, begun
 * by the server, with the old world's sky untouched by it.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class NewEclipsePreview {
    private static final int APPROACH = 2400, TOTALITY = 1200, DEPARTURE = 2400, NONE = -1;

    /** {@code since}: ticks since first contact. {@code flare}: how far the flare has come, or -1 for none. {@code ground}: looking level, at the land. */
    private record Shot(String name, int since, int fov, float flare, boolean ground) {}
    private static final List<Shot> SHOTS = new ArrayList<>();
    static {
        stages("struck", -1);
        stages("halfway", .5F);
        SHOTS.add(new Shot("nearly-here-totality", APPROACH + TOTALITY / 2, 80, .93F, false));
        SHOTS.add(new Shot("nearly-here-partial", APPROACH * 6 / 10, 80, .93F, false));
        SHOTS.add(new Shot("land-before", NONE, 80, -1, true));
        SHOTS.add(new Shot("land-partial", APPROACH * 8 / 10, 80, -1, true));
        SHOTS.add(new Shot("land-totality", APPROACH + TOTALITY / 2, 80, -1, true));
        String only = System.getProperty("heroes.preview.only", "");
        if (!only.isEmpty()) SHOTS.removeIf(s -> java.util.Arrays.stream(only.split(",")).noneMatch(s.name::contains));
    }
    private static void stages(String sun, float flare) {
        SHOTS.add(new Shot(sun + "-0-none", NONE, 50, flare, false));
        SHOTS.add(new Shot(sun + "-1-first", APPROACH / 5, 50, flare, false));
        SHOTS.add(new Shot(sun + "-2-half", APPROACH / 2, 50, flare, false));
        SHOTS.add(new Shot(sun + "-3-crescent", APPROACH * 93 / 100, 50, flare, false));
        SHOTS.add(new Shot(sun + "-4-last-light", APPROACH * 99 / 100, 50, flare, false));
        SHOTS.add(new Shot(sun + "-5-diamond", APPROACH + 8, 50, flare, false));
        SHOTS.add(new Shot(sun + "-6-totality", APPROACH + TOTALITY / 2, 50, flare, false));
        SHOTS.add(new Shot(sun + "-7-totality-close", APPROACH + TOTALITY / 2, 30, flare, false));
        SHOTS.add(new Shot(sun + "-8-return", APPROACH + TOTALITY - 8, 50, flare, false));
        SHOTS.add(new Shot(sun + "-9-departure", APPROACH + TOTALITY + DEPARTURE / 3, 50, flare, false));
    }

    private static final int FROM = 330;
    /** Ticks a shot: half under a shader pack, where the game is run slowly ({@link PreviewQuiet}). */
    private static int each = 44;
    private static int ticks, world, real = -1;
    private static boolean started;
    private static String pending;

    private static void server(Consumer<ServerPlayer> task) {
        var mc = Minecraft.getInstance();
        var id = mc.player.getUUID();
        mc.getSingleplayerServer().execute(() -> PreviewQuiet.guard("new_eclipse", () -> task.accept(mc.getSingleplayerServer().getPlayerList().getPlayer(id))));
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post e) {
        if (!Boolean.getBoolean("heroes.preview.new_eclipse")) return;
        Minecraft mc = Minecraft.getInstance();
        if (!started && ++ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("NewEclipse-" + System.currentTimeMillis(),
                    new LevelSettings("New Eclipse preview", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(77L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        world++;
        if (world == 104) server(com.jayptucker.heroesevolved.story.prologue.PrologueService::skip);
        if (world == 180) server(p -> {
            com.jayptucker.heroesevolved.story.bunker.CryoChamberService.release(p);
            p.getServer().overworld().setDayTime(3 * EclipseCalendar.TICKS_PER_DAY + 2500);
            p.serverLevel().setWeatherParameters(12000, 0, false, false);
            // (Or putting the flare halfway here plays the film of it being struck, over the sky being photographed.)
            com.jayptucker.heroesevolved.cutscene.CutsceneSettings.set(com.jayptucker.heroesevolved.cutscene.Cutscene.SPACE, false);
            NewWorldAdmin.visitNow(p);
            // (It is whole there until Lily's tour.)
            com.jayptucker.heroesevolved.flare.FlareWatch.strike(p.getServer());
            com.jayptucker.heroesevolved.flare.SunStrike.done(p.getServer());
        });
        if (world == 220) server(p -> {
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
            p.connection.teleport(p.getX(), p.getY() + 22, p.getZ(), 0, 0);
        });
        if (world == 230) {
            mc.setScreen(null);
            mc.options.hideGui = true;
            mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            mc.options.renderDistance().set(12);
        }
        if (world == FROM && com.jayptucker.heroesevolved.compat.iris.IrisLink.shadersOn()) each = 22;
        if (world < FROM) return;
        int shot = (world - FROM) / each, step = (world - FROM) % each;
        if (shot < SHOTS.size()) {
            Shot s = SHOTS.get(shot);
            aim(mc, s.ground);
            if (step == 0) {
                mc.options.fov().set(s.fov);
                ClientEclipseState.clear();
                mc.gui.getChat().clearMessages(true);
                mc.getToasts().clear();
                server(p -> { if (s.flare < 0) { if (SolarFlare.begun(p.getServer())) SolarFlare.clear(p.getServer()); } else SolarFlare.jump(p.getServer(), s.flare); });
            }
            if (step >= each / 3 && s.since != NONE && step % 4 == 2)
                ClientEclipseState.set(EclipseSky.NEW, new EclipseTimeline(mc.level.getGameTime() - s.since, APPROACH, TOTALITY, DEPARTURE), EclipseCalendar.intervalDays(), 0);
            if (step == each - 8) pending = s.name + ".png";
            if (step == each - 6 && s.name.equals("struck-0-none"))
                PreviewQuiet.check("NEW_ECLIPSE", NewWorld.is(mc.level) && FlareClient.shown(0) > .1F, "in the new world, under its struck sun (" + FlareClient.shown(0) + ")");
            return;
        }
        // The real thing: begun by the server, over this world only.
        if (real < 0) {
            real = world;
            ClientEclipseState.clear();
            mc.options.fov().set(70);
            server(p -> { if (SolarFlare.begun(p.getServer())) SolarFlare.clear(p.getServer()); EclipseService.beginTotality(p.getServer(), EclipseSky.NEW); });
        }
        int since = world - real;
        if (since < 100) aim(mc, false);
        if (since == 40) {
            pending = "real-1-over-the-new-world.png";
            PreviewQuiet.check("NEW_ECLIPSE", phase(mc) == EclipseTimeline.Phase.TOTALITY, "The server's totality is seen here: " + phase(mc));
        }
        if (since == 60) server(p -> p.teleportTo(p.getServer().overworld(), 200.5, 0, 200.5, 0, 0));
        if (since >= 100) aim(mc, false);
        if (since == 130) {
            pending = "real-2-the-old-world-meanwhile.png";
            PreviewQuiet.check("NEW_ECLIPSE", !NewWorld.is(mc.level) && phase(mc) == EclipseTimeline.Phase.NONE, "and not over the old one: " + phase(mc));
        }
        if (since == 140) PreviewQuiet.quit();
    }

    private static EclipseTimeline.Phase phase(Minecraft mc) { return ClientEclipseState.timeline().phaseAt(mc.level.getGameTime()); }

    /** At the sun, wherever a shader pack's tilt has put it; or level, with the sun over the left shoulder. */
    private static void aim(Minecraft mc, boolean ground) {
        var sun = FlareSkyRenderer.sunAt(mc.level.getDayTime());
        float yaw = (float) Math.toDegrees(Math.atan2(-sun.x, sun.z)), pitch = (float) -Math.toDegrees(Math.asin(sun.y));
        if (ground) { yaw += 40; pitch = 14; }
        mc.player.setYRot(yaw); mc.player.setXRot(pitch);
        mc.player.yRotO = yaw; mc.player.xRotO = pitch;
    }

    @SubscribeEvent
    public static void render(RenderFrameEvent.Post e) {
        if (pending == null) return;
        var mc = Minecraft.getInstance();
        try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
        } catch (Exception ex) { PreviewQuiet.report("NEW_ECLIPSE FAIL screenshot " + ex); }
        pending = null;
    }
}
