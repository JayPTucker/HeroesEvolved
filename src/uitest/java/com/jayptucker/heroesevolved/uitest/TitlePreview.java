package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.client.TitleGuests;
import com.jayptucker.heroesevolved.client.TitleMenu;
import com.jayptucker.heroesevolved.client.TitleSky;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screens.options.ChatOptionsScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.options.SkinCustomizationScreen;
import net.minecraft.client.gui.screens.options.SoundOptionsScreen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.client.gui.screens.options.controls.ControlsScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.progress.StoringChunkProgressListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.ModListScreen;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The title screen, photographed at moments of its intro and long after, in windows of several shapes and at several GUI
 * scales; or filmed from the first black frame ({@code tools/title-preview.init.gradle}). It holds the game's clock itself, so every
 * moment is exact however slow the computer is. It makes no world.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class TitlePreview {
    private static final boolean ON = Boolean.getBoolean("heroes.preview.title");
    /** Seconds of film; 0 for photographs. */
    private static final float FILM = seconds(System.getProperty("heroes.preview.film", ""));
    /** (Another preview's {@code -Pfilm=true} comes here too, since every driver is loaded in every run.) */
    private static float seconds(String film) { return film.matches("[\\d.]+") ? Float.parseFloat(film) : 0; }
    /** Where the film starts, in seconds: a part of it can be filmed again, under the numbers it had. */
    private static final float FROM = Float.parseFloat(System.getProperty("heroes.preview.from", "0"));
    private static final int FPS = Integer.getInteger("heroes.preview.fps", 30);
    private static final String ONLY = System.getProperty("heroes.preview.only", "");

    /** Films the menus instead of the intro: from the title into each of them and back. */
    private static final boolean TOUR = Boolean.getBoolean("heroes.preview.tour");

    /**
     * A photograph: the window, its GUI scale (0: as large as fits), how long after the title came up, whether a button is chosen,
     * and the menu opened from the title, if it is of one.
     */
    private record Shot(String name, int width, int height, int scale, float age, boolean chosen, Consumer<Minecraft> opens) {
        Shot(String name, int width, int height, int scale, float age, boolean chosen) {
            this(name, width, height, scale, age, chosen, null);
        }
    }

    private static final Map<String, Consumer<Minecraft>> MENUS = new LinkedHashMap<>();
    static {
        MENUS.put("worlds", mc -> mc.setScreen(new SelectWorldScreen(mc.screen)));
        MENUS.put("create", mc -> CreateWorldScreen.openFresh(mc, mc.screen));
        MENUS.put("players", mc -> mc.setScreen(new JoinMultiplayerScreen(mc.screen)));
        MENUS.put("options", mc -> mc.setScreen(new OptionsScreen(mc.screen, mc.options)));
        MENUS.put("options-video", mc -> mc.setScreen(new VideoSettingsScreen(mc.screen, mc, mc.options)));
        MENUS.put("options-controls", mc -> mc.setScreen(new ControlsScreen(mc.screen, mc.options)));
        MENUS.put("options-skin", mc -> mc.setScreen(new SkinCustomizationScreen(mc.screen, mc.options)));
        MENUS.put("options-chat", mc -> mc.setScreen(new ChatOptionsScreen(mc.screen, mc.options)));
        MENUS.put("options-sound", mc -> mc.setScreen(new SoundOptionsScreen(mc.screen, mc.options)));
        MENUS.put("mods", mc -> mc.setScreen(new ModListScreen(mc.screen)));
        MENUS.put("language", mc -> mc.setScreen(new LanguageSelectScreen(mc.screen, mc.options, mc.getLanguageManager())));
        MENUS.put("accessibility", mc -> mc.setScreen(new AccessibilityOptionsScreen(mc.screen, mc.options)));
        MENUS.put("entering", mc -> mc.setScreen(new GenericMessageScreen(Component.translatable("selectWorld.data_read"))));
        MENUS.put("loading", mc -> mc.setScreen(new LevelLoadingScreen(StoringChunkProgressListener.createFromGameruleRadius(2))));
    }
    /** The tour, in seconds after the title is up and still: a menu's name opens it, "title" goes back, "+name" puts the title's cursor on a button. */
    private record Stop(float at, String what) {}
    private static final List<Stop> STOPS = List.of(new Stop(0.7F, "+menu.singleplayer"), new Stop(1.4F, "worlds"), new Stop(4.6F, "title"),
            new Stop(6.4F, "+menu.multiplayer"), new Stop(6.9F, "players"), new Stop(10.1F, "title"),
            new Stop(11.9F, "+menu.options"), new Stop(12.4F, "options"), new Stop(15.0F, "options-video"), new Stop(17.2F, "options"), new Stop(18.4F, "title"),
            new Stop(20.2F, "+fml.menu.mods"), new Stop(20.7F, "mods"), new Stop(23.9F, "title"),
            new Stop(25.7F, "+menu.singleplayer"), new Stop(26.2F, "worlds"), new Stop(28.2F, "entering"), new Stop(33.0F, "end"));
    private static final float STILL = 9;
    private static TitleScreen title;
    private static int stop;

    /** Some menus draw frames of their own while they open. */
    private static void open(Minecraft mc, Consumer<Minecraft> menu) {
        opening = true;
        menu.accept(mc);
        opening = false;
    }

    private static final List<Shot> SHOTS = new ArrayList<>();
    private static volatile long clock;
    private static long began;
    private static int next, frame, waited;
    private static boolean started, sized, opening;

    private TitlePreview() {}

    private static void plan() {
        float[] beats = {0.12F, 0.5F, 1.1F, 1.8F, 2.4F, 2.9F, 3.3F, 3.9F, 4.5F, 5.1F, 5.8F, 6.4F};
        for (float beat : beats) add(new Shot(String.format(Locale.ROOT, "intro-%.2f", beat), 1280, 720, 0, beat, false));
        add(new Shot("menu-1080p", 1920, 1080, 3, 14, true));
        // (With another mod's button there, the pointer is on it, for its look and its words.)
        add(new Shot("menu-1440p", 2560, 1440, 3, 14, false));
        add(new Shot("menu-1080p-later", 1920, 1080, 3, 130, false));
        add(new Shot("menu-small", 854, 480, 0, 14, true));
        add(new Shot("menu-scale-2", 1280, 720, 2, 14, true));
        add(new Shot("menu-square", 1000, 900, 0, 14, true));
        add(new Shot("menu-tall", 700, 1000, 0, 14, true));
        add(new Shot("menu-wide", 1900, 800, 0, 14, true));
        // Two hours and a half on: nothing has run out of precision or of world.
        add(new Shot("menu-hours", 1280, 720, 0, 9000, false));
        // Beside other mods: stand-ins that put their buttons where Quark, Create and Supplementaries do, a wide one, and one in a corner of its own.
        add(new Shot("guests-1440p", 2560, 1440, 3, 14, false));
        add(new Shot("guests-1080p", 1920, 1080, 3, 14, false));
        add(new Shot("guests-small", 854, 480, 0, 14, false));
        add(new Shot("guests-tall", 700, 1000, 0, 14, false));
        MENUS.forEach((name, opens) -> add(new Shot("place-" + name, 1920, 1080, 3, 14, false, opens)));
        for (String name : List.of("worlds", "players", "options", "mods")) add(new Shot("place-" + name + "-square", 1000, 900, 0, 14, false, MENUS.get(name)));
    }

    /** Hangs a button beside the one with these words, as other mods do. */
    private static void hang(ScreenEvent.Init.Post event, String beside, String words, int width, boolean onLeft) {
        event.getListenersList().stream().filter(AbstractWidget.class::isInstance).map(AbstractWidget.class::cast)
                .filter(widget -> widget.getMessage().getString().equals(Component.translatable(beside).getString())).findFirst()
                .ifPresent(widget -> event.addListener(Button.builder(Component.literal(words), b -> {})
                        .bounds(onLeft ? widget.getX() - 4 - width : widget.getX() + widget.getWidth() + 4, widget.getY(), width, 20).build()));
    }

    // (Lowest, as Supplementaries is: after everything else has listened.)
    @SubscribeEvent(priority = EventPriority.LOWEST) public static void guests(ScreenEvent.Init.Post event) {
        if (!ON || !started || FILM > 0 || !(event.getScreen() instanceof TitleScreen) || next >= SHOTS.size() || !SHOTS.get(next).name.startsWith("guests")) return;
        hang(event, "fml.menu.mods", "q", 20, true);
        hang(event, "menu.multiplayer", "", 20, true);
        hang(event, "fml.menu.mods", "s", 20, false);
        hang(event, "menu.quit", "Join our server", 120, false);
        hang(event, "menu.singleplayer", "e", 20, false);
        event.addListener(Button.builder(Component.literal("Dark mode"), b -> {}).bounds(4, event.getScreen().height - 64, 60, 20).build());
    }

    /** What other mods have put on the title is off our buttons and the name, whole in the window, off one another, and can be clicked. */
    static void apart(String what, TitleScreen title) {
        var demo = Minecraft.getInstance().isDemo();
        var buttons = TitleMenu.buttons(title.width, title.height, demo);
        var name = TitleMenu.nameArea(title.width, title.height, demo);
        var guests = title.children().stream().filter(TitleGuests::guest).map(AbstractWidget.class::cast).filter(widget -> widget.visible).toList();
        for (AbstractWidget guest : guests) {
            var at = guest.getRectangle();
            String who = what + ": " + guest.getClass().getSimpleName() + " \"" + guest.getMessage().getString() + "\" at " + at.left() + "," + at.top() + " " + at.width() + "x" + at.height()
                    + (guest.getTooltip() == null ? "" : ", signed");
            PreviewQuiet.check("TITLE_PREVIEW", !at.overlaps(buttons) && !at.overlaps(name), who + " is out of the way");
            PreviewQuiet.check("TITLE_PREVIEW", at.left() >= 0 && at.top() >= 0 && at.right() <= title.width && at.bottom() <= title.height
                    && title.children().stream().filter(AbstractWidget.class::isInstance).map(AbstractWidget.class::cast)
                    .noneMatch(other -> other != guest && other.visible && other.getRectangle().overlaps(at)), who + " has room of its own");
            PreviewQuiet.check("TITLE_PREVIEW", title.getChildAt((at.left() + at.right()) / 2.0, (at.top() + at.bottom()) / 2.0).orElse(null) == guest, who + " can be clicked");
        }
    }

    private static void add(Shot shot) {
        if (ONLY.isEmpty() || List.of(ONLY.split(",")).stream().anyMatch(shot.name::contains)) SHOTS.add(shot);
    }

    @SubscribeEvent public static void before(RenderFrameEvent.Pre event) {
        if (!ON || opening) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.getOverlay() != null) return;
        if (!started) {
            if (mc.screen == null) return;
            started = true;
            plan();
            world(mc, "New World", 2);
            world(mc, "Odessa", 30);
            world(mc, "The Bunker", 71);
            mc.options.onboardAccessibility = false;
            TitleSky.hold(Float.parseFloat(System.getProperty("heroes.preview.fine", "1")));
            clock = Util.getNanos();
            Util.timeSource = () -> clock;
            again(mc);
        }
        if (FILM > 0) {
            // (The tour starts with the intro done; the reveal's clock starts at the first frame, so that one is at nothing.)
            clock = began + (long) (1e9 * ((double) frame / FPS + (TOUR && frame > 0 ? STILL : 0)));
            if (TOUR) tour(mc);
            return;
        }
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
        if (waited >= 8 && mc.screen instanceof TitleScreen title && (shot.name.equals("menu-1440p") || shot.name.equals("guests-1440p"))) {
            title.children().stream().filter(TitleGuests::guest).map(AbstractWidget.class::cast).reduce((first, last) -> last).ifPresent(guest -> point(mc, guest));
            // (A button says its words only after a moment.)
            clock += waited * 1_000_000L;
        }
        // (A page of the options is opened from the options.)
        if (waited == 7 && shot.name.startsWith("place-options-")) open(mc, MENUS.get("options"));
        if (waited == 8 && shot.opens != null) open(mc, shot.opens);
        // (Long enough unseen, and the menu opens with its camera there already.)
        if (waited >= 10 && shot.opens != null) clock = began + (long) (1e9 * (shot.age + 6)) + (waited - 10) * 1_000_000L;
    }

    private static void point(Minecraft mc, AbstractWidget at) {
        double scale = mc.getWindow().getGuiScale();
        try {
            for (String axis : List.of("xpos", "ypos")) {
                var field = net.minecraft.client.MouseHandler.class.getDeclaredField(axis);
                field.setAccessible(true);
                field.setDouble(mc.mouseHandler, scale * (axis.equals("xpos") ? at.getX() + at.getWidth() / 2.0 : at.getY() + at.getHeight() / 2.0));
            }
        } catch (ReflectiveOperationException e) {
            PreviewQuiet.report("TITLE_PREVIEW FAIL the pointer can't be moved: " + e);
        }
    }

    private static void tour(Minecraft mc) {
        float at = (float) frame / FPS;
        if (frame == 0) return;
        if (title == null) title = (TitleScreen) mc.screen;
        if (stop == STOPS.size() || STOPS.get(stop).at > at) return;
        String what = STOPS.get(stop++).what;
        if (what.equals("title")) {
            title.clearFocus();
            mc.setScreen(title);
        } else if (what.startsWith("+")) {
            title.children().stream().filter(b -> b instanceof AbstractButton button
                    && button.getMessage().equals(Component.translatable(what.substring(1)))).findFirst().ifPresent(title::setFocused);
        } else if (MENUS.containsKey(what)) {
            open(mc, MENUS.get(what));
        }
    }

    /** A world to choose, or the list of them goes straight on to making one. */
    private static void world(Minecraft mc, String name, int hours) {
        CompoundTag data = new CompoundTag(), version = new CompoundTag(), root = new CompoundTag();
        version.putString("Name", "1.21.1");
        version.putInt("Id", 3955);
        version.putString("Series", "main");
        data.put("Version", version);
        data.putInt("DataVersion", 3955);
        data.putInt("version", 19133);
        data.putString("LevelName", name);
        data.putLong("LastPlayed", System.currentTimeMillis() - hours * 3_600_000L);
        data.putInt("GameType", 0);
        root.put("Data", data);
        try {
            var folder = mc.gameDirectory.toPath().resolve("saves").resolve(name);
            Files.createDirectories(folder);
            NbtIo.writeCompressed(root, folder.resolve("level.dat"));
        } catch (java.io.IOException e) {
            PreviewQuiet.report("TITLE_PREVIEW FAIL no world to choose: " + e);
        }
    }

    /** The title comes up anew. */
    private static void again(Minecraft mc) {
        clock += 1_000_000_000L;
        began = clock;
        mc.setScreen(new TitleScreen(true));
    }

    @SubscribeEvent public static void after(RenderFrameEvent.Post event) {
        if (!ON || !started || opening) return;
        Minecraft mc = Minecraft.getInstance();
        if (FILM > 0) {
            // (Its first frame starts the reveal's own clock.)
            FilmRoll.shoot(mc, String.format(Locale.ROOT, "%05d.jpg", ++frame), "film-" + frame + ".png");
            if (frame == 1) frame = Math.max(1, Math.round(FROM * FPS));
            if (frame < FILM * FPS) return;
            FilmRoll.written();
            PreviewQuiet.quit();
            return;
        }
        Shot shot = SHOTS.get(next);
        if (waited++ < (shot.opens == null ? 10 : 14)) return;
        var window = mc.getWindow();
        PreviewQuiet.check("TITLE_PREVIEW", window.getWidth() == shot.width && window.getHeight() == shot.height,
                shot.name + " in a window " + window.getWidth() + "x" + window.getHeight() + ", scale " + window.getGuiScale());
        PreviewQuiet.check("TITLE_PREVIEW", mc.screen instanceof TitleScreen == (shot.opens == null), shot.name + " shows " + mc.screen);
        if (mc.screen instanceof TitleScreen up) {
            apart(shot.name, up);
            if (shot.name.startsWith("guests")) PreviewQuiet.check("TITLE_PREVIEW", up.children().stream().filter(TitleGuests::guest).count() >= 6, shot.name + " has its guests");
        }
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
