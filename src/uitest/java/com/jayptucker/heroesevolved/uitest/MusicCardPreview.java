package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.client.effects.intro.MusicCard;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.core.registries.Registries;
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

/**
 * Photographs the music card a new player sees while Odessa loads, in a fresh world whose first player is sent into the
 * Last Day: as it fades in (muted, as every preview is, so it shows the Master-off warning), held with an ordinary
 * volume, at GUI scale 3, over the "Loading terrain" screen if one is caught, clearing, and the apartment after it.
 * Checks the card came up before the player was moved into the city. Flag {@code heroes.preview.musiccard}; screenshots
 * in {@code build/music-card-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class MusicCardPreview {
    private static boolean started, seenLoading, beforeCity;
    private static int startup, cityTicks, frames, sampled, missing;
    private static long shownAt = -1, startedAt;
    private static String capture;
    private static final java.util.Set<String> taken = new java.util.HashSet<>();

    private static boolean on() { return Boolean.getBoolean("heroes.preview.musiccard"); }

    private static void shoot(String name) {
        if (capture == null && taken.add(name)) capture = name;
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            startedAt = Util.getMillis();
            mc.options.pauseOnLostFocus = false;
            mc.options.guiScale().set(2);
            mc.resizeDisplay();
            mc.options.renderDistance().set(6);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("MusicCard-" + System.currentTimeMillis(),
                    new LevelSettings("Music card preview", GameType.SURVIVAL, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(5L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (!started) return;
        if (Util.getMillis() - startedAt > 8 * 60_000) {
            PreviewQuiet.report("MUSIC_CARD FAIL the player never reached Odessa in eight minutes");
            PreviewQuiet.quit();
            return;
        }
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        boolean inCity = mc.level != null && TimeIntroService.isCity(mc.level);
        if (shownAt < 0 && MusicCard.showing()) {
            shownAt = Util.getMillis();
            beforeCity = !inCity;
            PreviewQuiet.check("MUSIC_CARD", beforeCity, "the card comes up before the move into the city");
        }
        if (shownAt >= 0) {
            long t = Util.getMillis() - shownAt;
            if (t >= 1500) shoot("music-card-1-master-off.png");
            if (t >= 2500) MusicCard.shownVolumes = new int[] {40, 100};
            if (t >= 3200) shoot("music-card-2-volume.png");
            if (t >= 3600 && t < 4400) { mc.options.guiScale().set(3); mc.resizeDisplay(); }
            if (t >= 4000) shoot("music-card-3-scale3.png");
            if (t >= 4400 && mc.options.guiScale().get() == 3) { mc.options.guiScale().set(2); mc.resizeDisplay(); }
            if (t >= 5000) MusicCard.shownVolumes = new int[] {0, 100};
            if (t >= 5600) shoot("music-card-4-music-off.png");
            if (t >= 7500) shoot("music-card-5-clearing.png");
        }
        if (inCity && ++cityTicks == 100) shoot("music-card-6-apartment.png");
        if (cityTicks == 110) {
            PreviewQuiet.check("MUSIC_CARD", shownAt >= 0, "the card was shown");
            PreviewQuiet.report("MUSIC_CARD loading screen caught under the card: " + seenLoading);
            PreviewQuiet.quit();
        }
    }

    /** Whether the card's white icon is in the middle of the frame: the flicker check. */
    private static boolean cardIn(com.mojang.blaze3d.platform.NativeImage image) {
        int cx = image.getWidth() / 2, cy = image.getHeight() / 2, bright = 0;
        for (int y = cy - image.getHeight() / 5; y < cy; y += 2)
            for (int x = cx - 60; x <= cx + 60; x += 2) {
                int c = image.getPixelRGBA(x, y);
                if ((c & 0xFF) > 235 && (c >> 8 & 0xFF) > 235 && (c >> 16 & 0xFF) > 235) bright++;
            }
        return bright > 40;
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) {
        var mc = Minecraft.getInstance();
        // Every third frame of the hold (words fully in, before they fade), the card must be there: no flicker.
        long held = shownAt < 0 ? -1 : Util.getMillis() - shownAt;
        if (on() && held > MusicCard.FADE_MS + 200 && held < MusicCard.HOLD_MS - MusicCard.FADE_MS - 200
                && !(mc.screen instanceof ReceivingLevelScreen) && ++frames % 3 == 0) {
            try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                sampled++;
                if (!cardIn(image)) missing++;
            }
        }
        if (on() && held >= MusicCard.HOLD_MS && sampled > 0 && frames >= 0) {
            PreviewQuiet.check("MUSIC_CARD", missing == 0, "the card holds steady: missing from " + missing + " of " + sampled + " sampled frames");
            frames = Integer.MIN_VALUE;
        }
        if (on() && !seenLoading && mc.screen instanceof ReceivingLevelScreen && MusicCard.showing()) {
            seenLoading = true;
            capture = "music-card-0-over-loading-screen.png";
        }
        if (capture == null) return;
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(capture);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            System.out.println("MUSIC_CARD_CAPTURE " + capture + " t=" + (Util.getMillis() - shownAt));
        } catch (Exception ex) { throw new RuntimeException(ex); }
        capture = null;
    }
}
