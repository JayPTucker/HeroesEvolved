package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

import java.util.Set;

/**
 * The 2.0 title screen: the sun comes up behind a world of blocks, the moon covers it, and an aurora catches all round the
 * world in the dark, with the covered sun for the O of the name ({@link TitleScene} has its beats). This lays its pieces over
 * one another, draws the name, and arranges and draws the game's own buttons.
 *
 * <p>Everyone sees it before they have played a minute, so nothing on it tells the story: no struck sun, no black hole.
 */
public final class TitleMenu {
    /** When the buttons begin to show; a click or Escape before then goes straight there. */
    public static final long CONTROLS_REVEAL_MS = 5900;
    private static final ResourceLocation WORDMARK = texture("wordmark");
    private static final ResourceLocation WORDMARK_SHADOW = texture("wordmark_shadow");
    private static final int ROW_STEP = 23;
    /** The game's own buttons, by their words. Anything else on the screen is another mod's ({@link TitleGuests}). */
    static final Set<String> OWN = Set.of("menu.singleplayer", "menu.playdemo", "menu.multiplayer", "menu.resetdemo", "menu.online",
            "fml.menu.mods", "options.language", "menu.options", "menu.quit", "options.accessibility", "title.credits");
    private static final int[] LETTER_CENTERS = {-252, -154, -55, 155, 252};
    /** The aurora's own colours, for the edge of the button the player is on. */
    private static final int TEAL = 0x1FC7B8, GREEN = 0x5EFF9A;
    private static final int STRETCHES = 8;
    /** How far the name's letters go from its middle, sideways, up and down, at full size. */
    private static final int NAME_HALF = 282, NAME_UP = 38, NAME_DOWN = 82;

    /** When the title now up began, by the game's clock: the other menus go on from it. */
    private static long began;
    /** The menu whose background has just been drawn here, and is not to be blurred. */
    private static Screen clear;

    private TitleMenu() {}

    static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/gui/title/" + name + ".png");
    }

    /** The title screen itself, {@code age} seconds after it began. */
    public static void render(GuiGraphics graphics, int width, int height, boolean demo, float age, float motion) {
        long now = Util.getNanos(), start = now - (long) (age * 1e9);
        boolean anew = start - began > 500_000_000L;
        began = start;
        TitleScene scene = TitleScene.at(width, height, menuTop(height, demo), age, motion);
        draw(graphics, scene.seen(TitleCamera.title(scene.view(), anew, now, motion)));
    }

    /**
     * Any other menu outside a world: the same sky, from that menu's own place on the Earth ({@link TitlePlace}), with the camera
     * flying there. False if there is no Earth to show, and the game's own background has to do.
     */
    public static boolean behind(GuiGraphics graphics, Screen screen) {
        if (!TitleSky.ready()) return false;
        Minecraft minecraft = Minecraft.getInstance();
        long now = Util.getNanos();
        // No title yet, as when the game was started straight into a server: as if there had been one a while ago.
        if (began == 0) began = now - 20_000_000_000L;
        float motion = minecraft.options.panoramaSpeed().get().floatValue();
        TitleScene scene = TitleScene.at(screen.width, screen.height, menuTop(screen.height, false), (now - began) / 1e9F, motion);
        draw(graphics, scene.seen(TitleCamera.menu(screen, TitleScene.room(screen.width, screen.height), now, motion)));
        clear = screen;
        return true;
    }

    /** Asked before a menu's background is blurred: not when it is ours, which is there to be seen. */
    public static boolean stayClear(Screen screen) {
        boolean ours = clear == screen;
        clear = null;
        return ours;
    }

    private static void draw(GuiGraphics graphics, TitleScene scene) {
        int width = scene.width(), height = scene.height();
        float age = scene.age();
        graphics.flush();
        RenderSystem.disableDepthTest();
        TitleStars.draw(graphics, scene);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        boolean risen = TitleEclipse.risen(scene);
        if (!risen) TitleEclipse.draw(graphics, scene);
        tint(graphics, 1);
        TitleSky.draw(graphics, scene);
        // The land under the buttons goes dark, for them to be read on.
        int dusk = Math.round(184 * TitleScene.ease(age, 3.6F, 6.4F) * scene.view().dusk());
        graphics.fillGradient(0, height / 2, width, height, 0x0001040A, dusk << 24 | 0x01040A);
        graphics.flush();
        RenderSystem.disableDepthTest();
        RenderSystem.enableBlend();
        if (risen) TitleEclipse.draw(graphics, scene);
        name(graphics, scene);
        graphics.setColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
    }

    private static void name(GuiGraphics graphics, TitleScene scene) {
        float age = scene.age(), all = Mth.clamp(scene.view().name(), 0, 1);
        if (scene.scale() <= 0 || age < 4.35F || all < 0.01F) return;

        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(scene.width() / 2.0F, scene.nameY(), 0);
        pose.scale(scene.scale(), scene.scale(), 1);
        // All the shadows first, or one letter's lies on the next.
        for (int pass = 0; pass < 2; pass++) {
            ResourceLocation picture = pass == 0 ? WORDMARK_SHADOW : WORDMARK;
            for (int i = 0; i < LETTER_CENTERS.length; i++) {
                // The letters nearest the eclipse resolve first.
                int distance = Math.min(Math.abs(i - 2), Math.abs(i - 3));
                float reveal = TitleScene.ease(age, 4.35F + distance * 0.09F, 5.65F + distance * 0.09F);
                int center = LETTER_CENTERS[i];
                float slide = (center < 0 ? -15 : 15) * (1 - reveal) * scene.motion();
                pose.pushPose();
                pose.translate(center + slide, 0, 0);
                // (A shadow as quick as its letter would come first, as a smudge.)
                tint(graphics, all * (pass == 0 ? reveal * reveal * reveal : reveal));
                graphics.blit(picture, -64, -62, 128, 128, i * 256, 0, 256, 256, 1280, 384);
                pose.popPose();
            }
            tint(graphics, all * TitleScene.ease(age, 5.1F, 6.05F));
            graphics.blit(picture, -192, 34, 384, 64, 0, 256, 768, 128, 1280, 384);
        }
        pose.popPose();
    }

    static void tint(GuiGraphics graphics, float alpha) {
        graphics.setColor(1, 1, 1, alpha);
    }

    public static void arrange(TitleScreen screen, boolean demo) {
        ScreenRectangle block = buttons(screen.width, screen.height, demo);
        int width = block.width(), x = block.left(), y = block.top();
        int half = (width - 4) / 2;
        int bottom = block.bottom() - 20;
        int options = (width - 52) / 2;
        for (GuiEventListener listener : screen.children()) {
            if (!(listener instanceof AbstractButton button)) continue;
            switch (key(button)) {
                case "menu.singleplayer", "menu.playdemo" -> place(button, x, y, width);
                case "menu.multiplayer", "menu.resetdemo" -> place(button, x, y + ROW_STEP, width);
                case "menu.online" -> place(button, x, y + 2 * ROW_STEP, half);
                case "fml.menu.mods" -> place(button, x + width - half, y + 2 * ROW_STEP, half);
                case "options.language" -> place(button, x, bottom, 20);
                case "menu.options" -> place(button, x + 24, bottom, options);
                case "menu.quit" -> place(button, x + width - 24 - options, bottom, options);
                case "options.accessibility" -> place(button, x + width - 20, bottom, 20);
                default -> {}
            }
        }
        TitleGuests.begin();
    }

    /** Before every frame of the title: what other mods have put in the way goes to its corner. */
    public static void settle(TitleScreen screen, boolean demo) {
        TitleGuests.settle(screen, buttons(screen.width, screen.height, demo), nameArea(screen.width, screen.height, demo));
    }

    /** Where the title's buttons stand. */
    public static ScreenRectangle buttons(int width, int height, boolean demo) {
        int wide = Math.min(216, width - 16);
        return new ScreenRectangle((width - wide) / 2, menuTop(height, demo), wide, (demo ? 2 : 3) * ROW_STEP + 20);
    }

    /** Where the name stands, with the eclipse in it. */
    public static ScreenRectangle nameArea(int width, int height, boolean demo) {
        TitleScene scene = TitleScene.at(width, height, menuTop(height, demo), 60, 0);
        int half = Math.round(NAME_HALF * scene.scale());
        int top = Math.round(scene.nameY() - NAME_UP * scene.scale()), bottom = Math.round(scene.nameY() + NAME_DOWN * scene.scale());
        return new ScreenRectangle(width / 2 - half, top, 2 * half, bottom - top);
    }

    private static int menuTop(int height, boolean demo) {
        return Math.max(0, Math.min(Math.round(height * 0.53F), height - (demo ? 96 : 119)));
    }

    private static void place(AbstractButton button, int x, int y, int width) {
        button.setPosition(x, y);
        button.setWidth(width);
    }

    static String key(AbstractWidget button) {
        return button.getMessage().getContents() instanceof TranslatableContents translated ? translated.getKey() : "";
    }

    public static boolean drawButton(GuiGraphics graphics, Font font, AbstractButton button, float opacity) {
        String key = key(button);
        boolean primary = key.equals("menu.singleplayer") || key.equals("menu.playdemo");
        boolean guest = TitleGuests.guest(button);
        if (!guest && !OWN.contains(key)) return false;

        boolean focused = button.active && button.isHoveredOrFocused();
        int text = button.active ? 0xFFF0F8FF : 0xFF9AA8B3;
        // Another mod's keeps the colour it chose for its words.
        if (guest && button.active && button.getFGColor() != 0xFFFFFF) text = 0xFF000000 | button.getFGColor();
        int x = button.getX(), y = button.getY();
        int right = x + button.getWidth(), bottom = y + button.getHeight();
        graphics.fill(x, y, right, bottom, fade(focused ? 0xE6072026 : 0xBE030811, opacity));
        if (focused) {
            graphics.fillGradient(x + 1, y + 1, right - 1, bottom - 1, TEAL, fade(0x46000000 | TEAL, opacity));
            aurora(graphics, x, y, right, bottom, opacity);
        } else {
            graphics.renderOutline(x, y, button.getWidth(), button.getHeight(), fade(primary ? 0xB08FB9BE : 0x7A5A8390, opacity));
        }
        // (A picture in place of words, such as Create's goggles, knows no fading in: it waits until its button is half there.)
        if (opacity > 0.5F || !button.getMessage().getString().isEmpty()) button.renderString(graphics, font, fade(text, opacity));
        return true;
    }

    /** The edge of the button they are on: the aurora's light, running round it. */
    private static void aurora(GuiGraphics graphics, int left, int top, int right, int bottom, float opacity) {
        float time = (Util.getMillis() % 3_600_000) / 1000F * Minecraft.getInstance().options.panoramaSpeed().get().floatValue();
        int wide = right - left;
        for (int i = 0; i < STRETCHES; i++) {
            int from = left + wide * i / STRETCHES, to = left + wide * (i + 1) / STRETCHES;
            int a = fade(light(i, time), opacity), b = fade(light(i + 1, time), opacity);
            sideways(graphics, from, top, to, top + 1, a, b);
            sideways(graphics, from, bottom - 1, to, bottom, a, b);
        }
        graphics.fill(left, top + 1, left + 1, bottom - 1, fade(light(0, time), opacity));
        graphics.fill(right - 1, top + 1, right, bottom - 1, fade(light(STRETCHES, time), opacity));
    }

    private static int light(int stretch, float time) {
        return 0xFF000000 | FastColor.ARGB32.lerp(0.5F + 0.5F * Mth.sin(stretch * 0.8F - time * 0.9F), TEAL, GREEN);
    }

    /** A strip that goes from one colour to another along its length ({@code fillGradient} only goes down). */
    private static void sideways(GuiGraphics graphics, int left, int top, int right, int bottom, int from, int to) {
        var matrix = graphics.pose().last().pose();
        var strip = graphics.bufferSource().getBuffer(RenderType.gui());
        strip.addVertex(matrix, left, top, 0).setColor(from);
        strip.addVertex(matrix, left, bottom, 0).setColor(from);
        strip.addVertex(matrix, right, bottom, 0).setColor(to);
        strip.addVertex(matrix, right, top, 0).setColor(to);
    }

    private static int fade(int argb, float opacity) {
        return (argb & 0xFFFFFF) | (Mth.ceil((argb >>> 24) * opacity) << 24);
    }
}
