package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.data.EclipseCalendar;
import com.jayptucker.heroesevolved.data.EclipseTimeline;
import com.jayptucker.heroesevolved.network.ClientEclipseState;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;

import java.nio.file.*;
import java.util.HashMap;
import java.util.Map;

/**
 * The Eclipse moon at every stage, an Eclipse at sunset with the moon's side of the sky beside it (one moon, not two),
 * and the night moon through the Eclipse calendar's month, 200 blocks from spawn in a flat world.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class EclipsePreview {
    static final int APPROACH = 3600, TOTALITY = 4200, DEPARTURE = 3600;
    static final int NO_ECLIPSE = -1;
    static final long MORNING = 2000, SUNSET = 11500, DUSK = 14000, MIDNIGHT = 18000;

    /**
     * Day and time on the server, ticks since first contact (or none), where the camera looks, field of view, and file
     * name. A day of -1 keeps the first day.
     */
    record Shot(long day, long time, int sinceFirstContact, float yaw, float pitch, int fov, String name) {
    }

    /** Days whose night moon shows each of the eight phases with the default ten-day calendar. */
    static final long[] PHASE_DAYS = {4, 5, 6, 8, 9, 0, 1, 3};
    static final Shot[] SHOTS;

    static {
        var shots = new java.util.ArrayList<Shot>(java.util.List.of(
                new Shot(0, MORNING, APPROACH / 2, -90, -42, 70, "eclipse-partial-wide.png"),
                new Shot(0, MORNING, APPROACH / 2, -90, -42, 30, "eclipse-partial.png"),
                new Shot(0, MORNING, APPROACH * 93 / 100, -90, -42, 30, "eclipse-crescent.png"),
                new Shot(0, MORNING, APPROACH * 99 / 100, -90, -42, 30, "eclipse-last-light.png"),
                new Shot(0, MORNING, APPROACH + 8, -90, -42, 30, "eclipse-diamond-ring.png"),
                new Shot(0, MORNING, APPROACH + TOTALITY / 2, -90, -42, 30, "eclipse-totality.png"),
                new Shot(0, MORNING, APPROACH + TOTALITY / 2, -90, -42, 70, "eclipse-totality-wide.png"),
                new Shot(0, MORNING, APPROACH + TOTALITY - 8, -90, -42, 30, "eclipse-return.png"),
                new Shot(0, MORNING, APPROACH + TOTALITY + DEPARTURE / 3, -90, -42, 30, "eclipse-departure.png"),
                // An admin's Eclipse in the evening of a full-moon day: the sun sets eclipsed in the west...
                new Shot(4, SUNSET, APPROACH + TOTALITY / 2, 90, -20, 70, "sunset-eclipse-west.png"),
                // ...and the full moon that would rise in the east is not drawn beside it.
                new Shot(4, DUSK, 200, -90, -20, 40, "dusk-east-during-eclipse.png"),
                new Shot(4, DUSK, NO_ECLIPSE, -90, -20, 40, "dusk-east-no-eclipse.png")));
        for (long day : PHASE_DAYS) {
            int phase = EclipseCalendar.moonPhase(day * EclipseCalendar.TICKS_PER_DAY);
            shots.add(new Shot(day, MIDNIGHT, NO_ECLIPSE, -90, -90, 30, "moon-phase-" + phase + "-day-" + day + ".png"));
        }
        // Last, as the wall would stand in the dusk shots: totality behind a wall further off than the sky's 100 blocks,
        // its edge through the middle of the view. Half the moon must be hidden, with shaders on as without.
        shots.add(new Shot(0, MORNING, APPROACH + TOTALITY / 2, -90, -42, 70, "eclipse-behind-far-wall-wide.png"));
        shots.add(new Shot(0, MORNING, APPROACH + TOTALITY / 2, -90, -42, 30, "eclipse-behind-far-wall.png"));
        SHOTS = shots.toArray(Shot[]::new);
    }

    /** The far wall: this many blocks east of the camera, from its line of sight southward. */
    static final int WALL_DISTANCE = 160, WALL_WIDTH = 160;

    static int ticks, world;
    static boolean started;
    static String pending;
    /** Brightest pixel near the middle of each photograph, by file name. */
    static final Map<String, Integer> CENTRE_LIGHT = new HashMap<>();

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post e) {
        if (!Boolean.getBoolean("heroes.preview.eclipse")) return;
        Minecraft mc = Minecraft.getInstance();
        if (!started && ++ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.guiScale().set(3);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Eclipse-" + System.currentTimeMillis(),
                    new LevelSettings("Eclipse preview", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules,
                            WorldDataConfiguration.DEFAULT),
                    new WorldOptions(77L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT)
                            .createWorldDimensions(),
                    mc.screen);
        }
        if (mc.player == null || mc.level == null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        world++;
        var server = mc.getSingleplayerServer();
        if (world == 180) server.execute(() -> {
            var p = server.getPlayerList().getPlayer(mc.player.getUUID());
            com.jayptucker.heroesevolved.story.bunker.CryoChamberService.release(p);
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
            p.connection.teleport(200.5, -58, 200.5, -90, -42);
            p.serverLevel().setWeatherParameters(12000, 0, false, false);
        });
        if (world == 200) {
            mc.setScreen(null);
            mc.options.hideGui = true;
            // Vanilla's clouds draw in front of the sky and kept covering the bead in these fixed shots.
            mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            // Far enough to load the far wall (WALL_DISTANCE).
            mc.options.renderDistance().set(16);
            mc.gui.getChat().clearMessages(true);
            mc.getToasts().clear();
        }
        int shot = (world - 220) / 40, step = (world - 220) % 40;
        if (world >= 220 && shot < SHOTS.length) {
            Shot s = SHOTS[shot];
            mc.player.setYRot(s.yaw());
            mc.player.setXRot(s.pitch());
            mc.player.yRotO = s.yaw();
            mc.player.xRotO = s.pitch();
            if (step == 0 && s.name().equals("eclipse-behind-far-wall-wide.png")) server.execute(() -> farWall(server.overworld()));
            if (step == 0) {
                mc.options.fov().set(s.fov());
                long dayTime = s.day() * EclipseCalendar.TICKS_PER_DAY + s.time();
                server.execute(() -> server.overworld().setDayTime(dayTime));
                ClientEclipseState.clear();
            }
            // The day time reaches the client a tick or two later; the Eclipse is timed from the client's own clock.
            if (step == 10 && s.sinceFirstContact() != NO_ECLIPSE) {
                ClientEclipseState.set(new EclipseTimeline(mc.level.getGameTime() - s.sinceFirstContact() + 20,
                        APPROACH, TOTALITY, DEPARTURE), EclipseCalendar.intervalDays());
            }
            if (step == 25 && s.name().startsWith("moon-phase-")) {
                int expected = Integer.parseInt(s.name().substring("moon-phase-".length(), "moon-phase-".length() + 1));
                PreviewQuiet.check("ECLIPSE_PREVIEW", mc.level.getMoonPhase() == expected,
                        "day " + s.day() + " night moon is phase " + mc.level.getMoonPhase() + " (calendar " + expected + ")");
            }
            if (step == 30) pending = s.name();
        }
        if (world == 220 + 40 * SHOTS.length) {
            ClientEclipseState.clear();
            judge();
            PreviewQuiet.quit();
        }
    }

    /**
     * Sea lanterns (bright under any light) from the ground to well above the moon, {@link #WALL_DISTANCE} blocks east of
     * the camera (200.5, 200.5), covering everything south of its line of sight, so the wall's edge splits the view.
     */
    static void farWall(net.minecraft.server.level.ServerLevel level) {
        var lantern = net.minecraft.world.level.block.Blocks.SEA_LANTERN.defaultBlockState();
        int x = 200 + WALL_DISTANCE;
        for (int z = 200; z < 200 + WALL_WIDTH; z++)
            for (int y = -60; y < 240; y++) level.setBlock(new net.minecraft.core.BlockPos(x, y, z), lantern, 2);
    }

    /** The photographs agree with the story: one moon at dusk during an Eclipse, and the month waxes and wanes. */
    static void judge() {
        int during = CENTRE_LIGHT.getOrDefault("dusk-east-during-eclipse.png", 255);
        int without = CENTRE_LIGHT.getOrDefault("dusk-east-no-eclipse.png", 0);
        // A shader pack draws its own moon from the time of day, past vanilla's (EclipseOneMoonMixin can't hide it).
        if (com.jayptucker.heroesevolved.compat.iris.IrisLink.shadersOn())
            System.out.println("ECLIPSE_PREVIEW SKIP the rising full moon under a shader pack (the pack draws its own; brightest "
                    + during + " during, " + without + " without)");
        else PreviewQuiet.check("ECLIPSE_PREVIEW", without > during + 60,
                "the rising full moon is hidden during an Eclipse (brightest " + during + ") and shown otherwise (" + without + ")");
        int full = light(4), newMoon = light(9), crescent = light(5);
        PreviewQuiet.check("ECLIPSE_PREVIEW", full > newMoon + 60 && crescent > newMoon + 20,
                "night moons: full " + full + ", waning gibbous " + crescent + ", new " + newMoon);
    }

    static int light(long day) {
        return CENTRE_LIGHT.entrySet().stream().filter(e -> e.getKey().endsWith("-day-" + day + ".png"))
                .mapToInt(Map.Entry::getValue).findFirst().orElse(-1);
    }

    @SubscribeEvent
    public static void render(RenderFrameEvent.Post e) {
        if (pending == null) return;
        var mc = Minecraft.getInstance();
        try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            CENTRE_LIGHT.put(pending, brightestNearCentre(image));
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }
        pending = null;
    }

    static int brightestNearCentre(NativeImage image) {
        int best = 0, w = image.getWidth(), h = image.getHeight(), r = Math.min(w, h) / 6;
        for (int y = h / 2 - r; y < h / 2 + r; y++) {
            for (int x = w / 2 - r; x < w / 2 + r; x++) {
                int abgr = image.getPixelRGBA(x, y);
                int red = abgr & 0xFF, green = (abgr >> 8) & 0xFF, blue = (abgr >> 16) & 0xFF;
                best = Math.max(best, (red * 3 + green * 6 + blue) / 10);
            }
        }
        return best;
    }
}
