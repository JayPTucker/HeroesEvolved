package com.jayptucker.heroesevolved.gui;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.gui.screen.HeroScreen;
import com.jayptucker.heroesevolved.input.ModKeyMappings;
import com.jayptucker.heroesevolved.network.ClientLoadout;
import com.jayptucker.heroesevolved.network.ClientSuper;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * The Super meter drawn as the title screen's eclipse: a black square in front of the sun, its corona and streamers
 * blazing round it in the dark. The square's edge (the chromosphere) lights up as the meter fills, starting from the
 * class's corner (Offense top right, Defense bottom right, Support bottom left; the empty top-left corner is the
 * power's own) and going clockwise. Full is totality: the corona flares in the class's colour and pulses, and a
 * bright bead (the diamond ring) flashes on the class's corner.
 *
 * <p>{@link #hud} draws it as a tile the size of an ability tile, at the end of the row, with the Super key in the same
 * band the tiles' keys sit in; the Build page draws the same eclipse large ({@link #eclipse}, {@link #rim},
 * {@link #bead}).</p>
 */
public final class SuperGauge {
    /** The title's eclipse: a black square in a corona, and the streamers behind it. */
    private static final ResourceLocation CORONA = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/gui/title/corona.png");
    private static final ResourceLocation HALO = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/gui/title/eclipse_halo.png");
    /** The square is this share of the corona texture's width; the streamers spread this much wider (as on the title). */
    private static final float SQUARE = 166F / 512F, STREAMERS = 1.35F;
    /** The HUD tile's width (an ability tile's), and the black square's side in it. */
    public static final int WIDTH = 24, FACE = 10;
    /** The dark sky inside the tile, so the corona reads over a bright day, and the moon's face. */
    public static final int SKY = 0xFF04060B, FACE_BLACK = 0xFF030507;

    private SuperGauge() {}

    /** The corner a class's rim starts from, clockwise from the top left: Offense 1, Defense 2, Support 3. */
    public static int corner(String role) {
        return switch (role) {
            case "offense" -> 1;
            case "defense" -> 2;
            case "support" -> 3;
            default -> 0;
        };
    }

    /**
     * The HUD gauge: a tile {@link #WIDTH} wide and {@code height} tall at {@code x, y} with the Super key in its top
     * band, like the ability tiles. Draws nothing before the Super opens ({@code SuperMeter.UNLOCK}); a dim eclipse
     * with a "?" if no class is chosen by then.
     */
    public static boolean hud(GuiGraphics g, String power, int x, int y, int height) {
        if (!visible(power)) return false;
        var mc = Minecraft.getInstance();
        var font = mc.font;
        String role = ClientSuper.role();
        boolean chosen = !role.isEmpty();
        int powerColor = PowerUiColors.fill(power), roleColor = chosen ? HeroScreen.roleColor(role) : PowerUiColors.MUTED_EDGE;
        float charge = chosen ? ClientSuper.shown() / 100F : 0;
        boolean full = chosen && ClientSuper.full(), running = ClientSuper.running();
        float time = time();
        float pulse = .5F + .5F * Mth.sin(time * .25F);

        // The tile, framed like its neighbours: the class's colour once the Super is ready.
        var palette = PowerUiColors.forPower(power);
        int edge = !chosen ? PowerUiColors.MUTED_EDGE : full || running ? roleColor : palette.edge();
        g.fill(x, y, x + WIDTH, y + height, palette.surface());
        g.renderOutline(x, y, WIDTH, height, edge);
        g.fill(x + 1, y + 10, x + WIDTH - 1, y + 11, PowerUiColors.FRAME);
        var mapping = ModKeyMappings.SUPER;
        String key = mapping.isUnbound() ? "SUPER" : mapping.getTranslatedKeyMessage().getString();
        float scale = Math.clamp((WIDTH - 4F) / Math.max(1, font.width(key)), .5F, 1F);
        g.pose().pushPose();
        g.pose().translate(x + WIDTH / 2F, y + 2, 0);
        g.pose().scale(scale, scale, 1);
        g.drawCenteredString(font, key, 0, 0, full ? 0xFFFFFFFF : chosen ? PowerUiColors.TEXT : PowerUiColors.MUTED_TEXT);
        g.pose().popPose();

        // The sky, and the eclipse in it, clipped to the tile's body.
        int left = x + 1, top = y + 11, right = x + WIDTH - 1, bottom = y + height - 1;
        g.fill(left, top, right, bottom, SKY);
        int cx = x + WIDTH / 2, cy = top + (bottom - top) / 2 - 1;
        // Faint in the power's colour while filling, a blaze in the class's colour at totality.
        int glow = !chosen ? 0xFF8A93A3 : full || running ? roleColor : powerColor;
        float strength = !chosen ? .22F : full ? .8F + .2F * pulse : running ? .6F + .3F * Mth.sin(time * .9F) : .28F + .5F * charge;
        float flare = full ? Math.max(0, 1 - ClientSuper.sinceFull() / 14F) : 0;
        g.enableScissor(left, top, right, bottom);
        eclipse(g, cx, cy, FACE, glow, strength, time);
        g.disableScissor();

        // The chromosphere: the square's edge, lit from the class's corner as the meter fills.
        rim(g, cx, cy, FACE, corner(role), 1, chosen ? 0x38FFFFFF : 0x22FFFFFF, 1);
        if (chosen) rim(g, cx, cy, FACE, corner(role), full ? 1 : charge, lighten(full ? roleColor : powerColor, .45F), 1);
        if (chosen) {
            float[] at = head(cx, cy, FACE, corner(role), full ? 0 : charge);
            g.enableScissor(left, top, right, bottom);
            // Becoming full, the diamond ring bursts (bigger and brighter) and settles into its pulse.
            glare(g, at[0], at[1], FACE * (1 + 1.5F * flare), full ? .7F + .3F * pulse + flare : charge > 0 ? .25F + .45F * charge : 0);
            g.disableScissor();
        }
        if (full) bead(g, cx, cy, FACE, corner(role), pulse, 1);
        if (!full && !running) {
            String middle = chosen ? Integer.toString((int) ClientSuper.shown()) : "?";
            g.pose().pushPose();
            g.pose().translate(cx, cy - 1.5F, 0);
            g.pose().scale(.5F, .5F, 1);
            g.drawCenteredString(font, middle, 0, 0, chosen ? PowerUiColors.TEXT : PowerUiColors.MUTED_TEXT);
            g.pose().popPose();
        }
        // The Super Level: five dots under the eclipse, one lit for each level reached.
        if (chosen) {
            int most = com.jayptucker.heroesevolved.combat.SuperMeter.TOP, rank = Math.clamp(ClientSuper.rank(), 0, most);
            int dots = most * 3 - 1, dx = cx - dots / 2, dy = bottom - 2;
            for (int r = 0; r < most; r++) g.fill(dx + r * 3, dy, dx + r * 3 + 2, dy + 1,
                    r < rank ? full ? roleColor : PowerUiColors.TEXT : 0x55FFFFFF);
        }
        return true;
    }

    /** Whether the HUD shows the gauge: once the Super opens at Power Level 15, as a dim "?" if no class is chosen. */
    public static boolean visible(String power) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || power.isEmpty()) return false;
        return ClientLoadout.get().level() >= com.jayptucker.heroesevolved.combat.SuperMeter.UNLOCK;
    }

    /** Ticks for the streamers' slow turn and the pulses: real time, so they move on title-screen previews too. */
    public static float time() {
        return Util.getMillis() / 50F;
    }

    /**
     * The title's eclipse centred on {@code cx, cy}: a black square {@code side} across, the streamers and corona round
     * it added as light in {@code color} (lifted toward white so dark colours still glow) at {@code strength}. Draw it
     * on something dark: light added to a bright sky is lost.
     */
    public static void eclipse(GuiGraphics g, float cx, float cy, float side, int color, float strength, float time) {
        float size = side / SQUARE, a = Math.clamp(strength, 0, 1);
        int light = lighten(color, .5F);
        float r = ((light >> 16) & 255) / 255F, gr = ((light >> 8) & 255) / 255F, b = (light & 255) / 255F;
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        // The streamers in their own aurora colours, as on the title, turning slowly.
        g.setColor(1, 1, 1, .6F * a);
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().mulPose(Axis.ZP.rotation(.16F * Mth.sin(time * .034F) + time * .004F));
        float streamers = size * STREAMERS;
        g.pose().scale(streamers / 64F, streamers / 64F, 1);
        g.blit(HALO, -32, -32, 64, 64, 0, 0, 512, 512, 512, 512);
        g.pose().popPose();
        // The corona as the title draws it (laid over, not added), then added again in the colour so it blazes.
        RenderSystem.defaultBlendFunc();
        for (int pass = 0; pass < 2; pass++) {
            if (pass == 1) RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            g.setColor(r, gr, b, (pass == 0 ? 1 : .6F) * a);
            g.pose().pushPose();
            g.pose().translate(cx - size / 2, cy - size / 2, 0);
            g.pose().scale(size / 64F, size / 64F, 1);
            g.blit(CORONA, 0, 0, 64, 64, 0, 0, 512, 512, 512, 512);
            g.pose().popPose();
        }
        g.setColor(1, 1, 1, 1);
        RenderSystem.defaultBlendFunc();
        // The moon's face stays black whatever the light round it.
        float half = side / 2;
        g.pose().pushPose();
        g.pose().translate(cx - half, cy - half, 0);
        g.pose().scale(side / 64F, side / 64F, 1);
        g.fill(0, 0, 64, 64, FACE_BLACK);
        g.pose().popPose();
    }

    /** The title's glare: a bright point with a level streak, the light breaking past the moon's edge. */
    private static final ResourceLocation FIRST_LIGHT = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/gui/title/first_light.png");

    /**
     * The glare at {@code px, py} for a square {@code side} across, at {@code strength}: a streaked flare and its bright
     * core, added as light, as the title draws it on the eclipse's corner.
     */
    public static void glare(GuiGraphics g, float px, float py, float side, float strength) {
        float a = Math.clamp(strength, 0, 1), k = side * 2.4F;
        if (a <= 0) return;
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        float[][] passes = {{2.45F, 1.65F, .45F}, {1, 1, 1}};
        for (float[] pass : passes) {
            g.setColor(1, 1, 1, pass[2] * a);
            g.pose().pushPose();
            g.pose().translate(px, py, 0);
            g.pose().scale(k * pass[0] / 64F, k * pass[1] / 64F, 1);
            g.blit(FIRST_LIGHT, -32, -32, 64, 64, 0, 0, 512, 512, 512, 512);
            g.pose().popPose();
        }
        g.setColor(1, 1, 1, 1);
        RenderSystem.defaultBlendFunc();
    }

    /** Where a rim lit for {@code fraction} from corner {@code start} has got to: its head, on the square's edge. */
    public static float[] head(int cx, int cy, int side, int start, float fraction) {
        float along = Math.clamp(fraction, 0, 1) * 4;
        int edge = Math.min(3, (int) along);
        float t = along - edge;
        int half = side / 2;
        int[][] corners = {{cx - half, cy - half}, {cx + half, cy - half}, {cx + half, cy + half}, {cx - half, cy + half}};
        int[] a = corners[(start + edge) % 4], b = corners[(start + edge + 1) % 4];
        return new float[] {a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t};
    }

    /**
     * The diamond ring: a bright bead with short rays on corner {@code corner} of the square (0 top left, clockwise),
     * flashing with {@code pulse}; {@code size} 1 on the HUD, larger on the Build page.
     */
    public static void bead(GuiGraphics g, int cx, int cy, int side, int corner, float pulse, int size) {
        int half = side / 2, s = Math.max(1, size);
        int bx = corner == 1 || corner == 2 ? cx + half : cx - half - s, by = corner == 2 || corner == 3 ? cy + half : cy - half - s;
        int core = (((int) (190 + 65 * pulse)) << 24) | 0xFFFFFF, ray = (((int) (90 + 110 * pulse)) << 24) | 0xFFF6E0;
        int reach = 2 * s + (int) (2 * s * pulse);
        g.fill(bx - reach, by, bx + s + reach, by + s, ray);
        g.fill(bx, by - reach, bx + s, by + s + reach, ray);
        g.fill(bx - s / 2, by - s / 2, bx + s + s / 2, by + s + s / 2, core);
    }

    /** {@code color} moved {@code amount} of the way to white. */
    public static int lighten(int color, float amount) {
        int r = (color >> 16) & 255, gr = (color >> 8) & 255, b = color & 255;
        r += (int) ((255 - r) * amount);
        gr += (int) ((255 - gr) * amount);
        b += (int) ((255 - b) * amount);
        return 0xFF000000 | r << 16 | gr << 8 | b;
    }

    /**
     * The rim of a square {@code side} across centred on {@code cx, cy}, lit for {@code fraction} of its length from
     * corner {@code start} (0 top left, then clockwise), {@code thickness} pixels wide just outside the square.
     */
    public static void rim(GuiGraphics g, int cx, int cy, int side, int start, float fraction, int color, int thickness) {
        float left = Math.clamp(fraction, 0, 1) * 4 * side;
        if (left <= 0) return;
        int half = side / 2;
        int[][] corners = {{cx - half, cy - half}, {cx + half, cy - half}, {cx + half, cy + half}, {cx - half, cy + half}};
        for (int i = 0; i < 4 && left > 0; i++) {
            int[] a = corners[(start + i) % 4], b = corners[(start + i + 1) % 4];
            float run = Math.min(side, left);
            left -= run;
            int dx = Integer.signum(b[0] - a[0]), dy = Integer.signum(b[1] - a[1]);
            int ex = Math.round(a[0] + dx * run), ey = Math.round(a[1] + dy * run);
            // Each edge is drawn just outside the face, on the side away from the middle.
            int ox = dy == 0 ? 0 : (a[0] < cx ? -thickness : 0), oy = dx == 0 ? 0 : (a[1] < cy ? -thickness : 0);
            int x0 = Math.min(a[0], ex) + ox, x1 = Math.max(a[0], ex) + ox + (dy == 0 ? 0 : thickness);
            int y0 = Math.min(a[1], ey) + oy, y1 = Math.max(a[1], ey) + oy + (dx == 0 ? 0 : thickness);
            // Corners are filled so a turning rim reads as one line.
            if (dx != 0) { x0 -= thickness; x1 += thickness; }
            g.fill(x0, y0, x1, y1, color);
        }
    }
}
