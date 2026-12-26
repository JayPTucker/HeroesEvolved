package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.client.FlareClient;
import com.jayptucker.heroesevolved.compat.iris.IrisLink;
import com.jayptucker.heroesevolved.data.EclipseCalendar;
import com.jayptucker.heroesevolved.flare.FlareGeometry;
import com.jayptucker.heroesevolved.network.FlarePayload;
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
import net.neoforged.neoforge.client.event.ViewportEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;

/**
 * The new world's struck sun (flag {@code heroes.preview.sun}), as someone standing there sees it and close up, on every
 * stage of its flare: waking, half way, its last day, its last hours and after the hit; low over the land; and two frames
 * of it a moment apart, to see it move. Square as it comes; run it again with {@code tools/shaders.init.gradle} for the
 * round one.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class SunPreview {
    /** {@code flare}: how far the flare has come, or -1 for the sun before anyone knows. {@code hour}: the world's time. */
    private record Shot(String name, float flare, int fov, long hour) {}
    private static final long MORNING = 2500, LOW = 11900;
    private static final List<Shot> ALL = List.of(
            new Shot("sun-01-waking", -1, 70, MORNING), new Shot("sun-02-waking-close", -1, 22, MORNING),
            new Shot("sun-03-waking-moment-later", -1, 22, MORNING), new Shot("sun-04-low", -1, 70, LOW),
            new Shot("sun-05-low-close", -1, 30, LOW), new Shot("sun-06-halfway-close", .5F, 30, MORNING),
            new Shot("sun-07-last-day-close", FlareGeometry.CLOSE, 30, MORNING), new Shot("sun-08-last-hours", .93F, 70, MORNING),
            new Shot("sun-09-last-hours-close", .97F, 30, MORNING), new Shot("sun-10-hit-close", 1, 50, MORNING));
    /** Only the shots whose names hold one of these, while its drawing is being worked on: {@code -Psun=02,10}. */
    private static final List<String> ONLY = List.of(System.getProperty("heroes.preview.sun.only", "").split(","));
    private static final List<Shot> SHOTS = ALL.stream().filter(s -> ONLY.stream().anyMatch(s.name()::contains)).toList();
    /** Ticks each shot has, and the one it is taken on: a slow machine runs ten ticks between two frames, and photographed the next shot. */
    private static final int EACH = 32, TAKEN = 20;
    /** {@code from}: the tick this client stood in the new world with its land in sight; the shots count from there. */
    private static int ticks, world, from = -1, shot = -1;
    private static boolean started;
    private static String pending;

    private static void server(Consumer<ServerPlayer> task) {
        var mc = Minecraft.getInstance();
        var id = mc.player.getUUID();
        mc.getSingleplayerServer().execute(() -> PreviewQuiet.guard("sun", () -> task.accept(mc.getSingleplayerServer().getPlayerList().getPlayer(id))));
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post e) {
        if (!Boolean.getBoolean("heroes.preview.sun")) return;
        Minecraft mc = Minecraft.getInstance();
        if (!started && ++ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Sun-" + System.currentTimeMillis(),
                    new LevelSettings("Sun preview", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(77L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        world++;
        if (world == 104) server(com.jayptucker.heroesevolved.story.prologue.PrologueService::skip);
        if (world == 180) server(p -> {
            com.jayptucker.heroesevolved.story.bunker.CryoChamberService.release(p);
            p.serverLevel().setWeatherParameters(12000, 0, false, false);
            com.jayptucker.heroesevolved.cutscene.CutsceneSettings.set(com.jayptucker.heroesevolved.cutscene.Cutscene.SPACE, false);
            NewWorldAdmin.visitNow(p);
        });
        if (from < 0) {
            // A slow machine takes its time over the crossing: count from when it is done, not from a fixed tick.
            if (world > 200 && NewWorld.is(mc.level) && mc.screen == null && mc.level.hasChunkAt(mc.player.blockPosition())) {
                from = world + 90;
                mc.options.hideGui = true;
                mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
                mc.options.renderDistance().set(8);
                server(p -> {
                    p.getAbilities().flying = true;
                    p.onUpdateAbilities();
                    p.connection.teleport(p.getX(), p.getY() + 22, p.getZ(), 0, 0);
                });
            }
            return;
        }
        if (world < from) return;
        shot = (world - from) / EACH;
        int step = (world - from) % EACH;
        if (shot >= SHOTS.size()) {
            PreviewQuiet.report("SUN shader pack " + (IrisLink.shadersOn() ? "on, its sun " + (IrisLink.roundSun() ? "round" : "square") : "off: the sun is square"));
            PreviewQuiet.quit();
            return;
        }
        Shot s = SHOTS.get(shot);
        long hour = 3 * EclipseCalendar.TICKS_PER_DAY + s.hour;
        if (step == 0) server(p -> p.getServer().overworld().setDayTime(hour));
        mc.level.setDayTime(hour);
        // This client's own word for how far it has come: the countdown itself is the server's, over two real weeks.
        FlareClient.set(s.flare < 0 ? FlarePayload.Sun.SIGNS : FlarePayload.Sun.NEW, (long) (Math.max(0, s.flare) * 1_000_000), 1_000_000, 0, false, 0);
        mc.gui.getChat().clearMessages(true);
        // The bunker's red alarm, still fading when a slow machine gets here.
        com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
        mc.getToasts().clear();
        var sun = FlareSkyRenderer.sunAt(hour);
        float yaw = (float) Math.toDegrees(Math.atan2(-sun.x, sun.z)), pitch = (float) -Math.toDegrees(Math.asin(sun.y));
        mc.player.setYRot(yaw); mc.player.setXRot(pitch);
        mc.player.yRotO = yaw; mc.player.xRotO = pitch;
        if (step == TAKEN) pending = s.name + ".png";
        if (step == TAKEN && shot == 0) PreviewQuiet.check("SUN", NewWorld.is(mc.level) && FlareClient.shown(0) > .1F && FlareClient.scarred(), "in the new world, under its struck sun (" + FlareClient.shown(0) + ")");
    }

    /** Close shots are closer than the game's own slider goes. */
    @SubscribeEvent
    public static void lens(ViewportEvent.ComputeFov e) {
        if (Boolean.getBoolean("heroes.preview.sun") && shot >= 0 && shot < SHOTS.size()) e.setFOV(SHOTS.get(shot).fov());
    }

    @SubscribeEvent
    public static void render(RenderFrameEvent.Post e) {
        if (pending == null) return;
        var mc = Minecraft.getInstance();
        try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
        } catch (Exception ex) { PreviewQuiet.report("SUN FAIL screenshot " + ex); }
        pending = null;
    }
}
