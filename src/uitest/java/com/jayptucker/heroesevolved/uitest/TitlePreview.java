package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.client.TitleSky;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.screens.TitleScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The title screen, photographed at moments of its intro and long after, in windows of several shapes and at several GUI
 * scales; or filmed from the first black frame ({@code tools/title-preview.init.gradle}). It holds the game's clock itself, so every
 * moment is exact however slow the computer is. It makes no world.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class TitlePreview {
    private static final boolean ON = Boolean.getBoolean("heroes.preview.title");
    /** Seconds of film; 0 for photographs. */
    private static final float FILM = Float.parseFloat(System.getProperty("heroes.preview.film", "0"));
    /** Where the film starts, in seconds: a part of it can be filmed again, under the numbers it had. */
    private static final float FROM = Float.parseFloat(System.getProperty("heroes.preview.from", "0"));
    private static final int FPS = Integer.getInteger("heroes.preview.fps", 30);
    private static final String ONLY = System.getProperty("heroes.preview.only", "");

    /** A photograph: the window, its GUI scale (0: as large as fits), how long after the title came up, whether a button is chosen. */
    private record Shot(String name, int width, int height, int scale, float age, boolean chosen) {}

    private static final List<Shot> SHOTS = new ArrayList<>();
    private static volatile long clock;
    private static long began;
    private static int next, frame, waited;
    private static boolean started, sized;

    private TitlePreview() {}

    private static void plan() {
        float[] beats = {0.12F, 0.5F, 1.1F, 1.8F, 2.4F, 2.9F, 3.3F, 3.9F, 4.5F, 5.1F, 5.8F, 6.4F};
        for (float beat : beats) add(new Shot(String.format(Locale.ROOT, "intro-%.2f", beat), 1280, 720, 0, beat, false));
        add(new Shot("menu-1080p", 1920, 1080, 3, 14, true));
        add(new Shot("menu-1080p-later", 1920, 1080, 3, 130, false));
        add(new Shot("menu-small", 854, 480, 0, 14, true));
        add(new Shot("menu-scale-2", 1280, 720, 2, 14, true));
        add(new Shot("menu-square", 1000, 900, 0, 14, true));
        add(new Shot("menu-tall", 700, 1000, 0, 14, true));
        add(new Shot("menu-wide", 1900, 800, 0, 14, true));
        // Two hours and a half on: nothing has run out of precision or of world.
        add(new Shot("menu-hours", 1280, 720, 0, 9000, false));
    }

    private static void add(Shot shot) {
        if (ONLY.isEmpty() || List.of(ONLY.split(",")).stream().anyMatch(shot.name::contains)) SHOTS.add(shot);
    }

    @SubscribeEvent public static void before(RenderFrameEvent.Pre event) {
        if (!ON) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.getOverlay() != null) return;
        if (!started) {
            if (mc.screen == null) return;
            started = true;
            plan();
            mc.options.onboardAccessibility = false;
            TitleSky.hold(Float.parseFloat(System.getProperty("heroes.preview.fine", "1")));
            clock = Util.getNanos();
            Util.timeSource = () -> clock;
            again(mc);
        }
        if (FILM > 0) { clock = began + (long) (1e9 * frame / FPS); return; }
        Shot shot = SHOTS.get(next);
        var window = mc.getWindow();
        if (!sized) {
            sized = true;
            waited = 0;
            mc.options.guiScale().set(shot.scale);
            window.setWindowed(shot.width, shot.height);
        }
        // (The window takes its new size when it next hears from the system.)
        if (waited == 4) { mc.resizeDisplay(); again(mc); }
        if (waited >= 6) clock = began + (long) (1e9 * shot.age);
        if (waited == 8 && mc.screen instanceof TitleScreen title && shot.chosen)
            title.children().stream().filter(AbstractButton.class::isInstance).findFirst().ifPresent(title::setFocused);
    }

    /** The title comes up anew. */
    private static void again(Minecraft mc) {
        clock += 1_000_000_000L;
        began = clock;
        mc.setScreen(new TitleScreen(true));
    }

    @SubscribeEvent public static void after(RenderFrameEvent.Post event) {
        if (!ON || !started) return;
        Minecraft mc = Minecraft.getInstance();
        if (FILM > 0) {
            // (Its first frame starts the reveal's own clock.)
            FilmRoll.shoot(mc, String.format(Locale.ROOT, "%05d.jpg", ++frame), "film-" + frame + ".png");
            if (frame == 1) frame = Math.max(1, Math.round(FROM * FPS));
            if (frame == FPS * 8) still(mc, "film-menu.png");
            if (frame < FILM * FPS) return;
            FilmRoll.written();
            PreviewQuiet.quit();
            return;
        }
        if (waited++ < 10) return;
        Shot shot = SHOTS.get(next);
        var window = mc.getWindow();
        PreviewQuiet.check("TITLE_PREVIEW", window.getWidth() == shot.width && window.getHeight() == shot.height,
                shot.name + " in a window " + window.getWidth() + "x" + window.getHeight() + ", scale " + window.getGuiScale());
        PreviewQuiet.check("TITLE_PREVIEW", mc.screen instanceof TitleScreen, shot.name + " shows the title screen");
        still(mc, shot.name + ".png");
        sized = false;
        if (++next == SHOTS.size()) PreviewQuiet.quit();
    }

    private static void still(Minecraft mc, String name) {
        var to = mc.gameDirectory.toPath().resolve("screenshots").resolve(name);
        try (NativeImage shot = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Files.createDirectories(to.getParent());
            shot.writeToFile(to);
        } catch (java.io.IOException e) {
            PreviewQuiet.report("TITLE_PREVIEW FAIL " + name + " was not written: " + e);
        }
    }
}
