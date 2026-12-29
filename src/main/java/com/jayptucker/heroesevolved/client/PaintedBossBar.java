package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.combat.BossBars;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The bosses' own bars, as Bosses'Rise gives each of its bosses one built from its shapes: a painted frame (a generator
 * draws it: {@code tools/bar_canvas.py}), a channel filled in the phase's colour with notches every tenth, a glow map
 * tinted the same colour over the frame, a pale trail easing down after health is lost, and the name centred above.
 * Which bar is whose is {@link BossBars#of}; each boss's look is a {@link Style} ({@link WitherBossBar},
 * {@link SealBossBar}, {@link SylarBossBar}, {@link DirectorBossBar}, {@link GuynormanBossBar}). Every other bar is drawn as vanilla draws it.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class PaintedBossBar {
    /** Every painted bar's size and channel (the generators paint them alike). */
    public static final int W = 256, H = 48, CHANNEL_X = 24, CHANNEL_Y = 30, CHANNEL_W = 209, CHANNEL_H = 7;
    /** How far down the next bar starts after a painted one (vanilla's own take 19). */
    public static final int INCREMENT = H + 12, VANILLA_INCREMENT = 19;
    /** Ticks a new phase's light takes to settle after it seats. */
    private static final float SEAT_TICKS = 14;
    private static final Map<UUID, float[]> TRAIL = new HashMap<>();
    private static final Map<UUID, long[]> SEAT = new HashMap<>();

    private PaintedBossBar() {}

    /** One boss's painted bar. */
    interface Style {
        ResourceLocation frame(BossBars.Look look);
        ResourceLocation glow(BossBars.Look look);
        /** The phase's colour (RGB), for the fill and the glow. */
        int colour(BossBars.Look look, LerpingBossEvent boss);
        /** Whether a new phase seats with a flash of white through the glow (the parts of its shape locking in). */
        default boolean seats() { return true; }
        /** Drawn over the filled channel, under the glow. */
        default void channel(GuiGraphics g, int x, int y, BossBars.Look look) {}
        /** Drawn last, over the glow. {@code time} is game time with the partial tick. */
        default void over(GuiGraphics g, int x, int y, BossBars.Look look, LerpingBossEvent boss, int colour, float pulse, float time) {}
    }

    static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/gui/" + name + ".png");
    }

    private static Style style(BossBars.Look look) {
        return switch (look) {
            case WITHER -> WitherBossBar.STYLE;
            case SEAL -> SealBossBar.STYLE;
            case SYLAR, SYLAR_INHERITANCE -> SylarBossBar.STYLE;
            case NAVIGATOR -> NavigatorBossBar.STYLE;
            case DIRECTOR -> DirectorBossBar.STYLE;
            case GUYNORMAN -> GuynormanBossBar.STYLE;
            case KEEPER -> KeeperBossBar.STYLE;
            case SIGNALMAN -> SignalmanBossBar.STYLE;
        };
    }

    /** How tall this bar is on screen, with its name: what the next bar or a note under the bars must clear. */
    public static int height(LerpingBossEvent boss) {
        return BossBars.of(boss.getName()) != null ? INCREMENT : VANILLA_INCREMENT;
    }

    @SubscribeEvent public static void draw(CustomizeGuiOverlayEvent.BossEventProgress event) {
        LerpingBossEvent boss = event.getBossEvent();
        BossBars.Look look = BossBars.of(boss.getName());
        if (look == null) return;
        Style style = style(look);
        event.setCanceled(true);
        GuiGraphics g = event.getGuiGraphics();
        var mc = Minecraft.getInstance();
        int x = g.guiWidth() / 2 - W / 2, y = event.getY() + 2;
        int colour = style.colour(look, boss);
        float progress = Mth.clamp(boss.getProgress(), 0, 1);
        // A pale trail of the health just lost, easing down after the bar.
        float[] trail = TRAIL.computeIfAbsent(boss.getId(), k -> new float[]{progress});
        trail[0] = progress > trail[0] ? progress : Mth.lerp(.04F, trail[0], progress);
        long tick = mc.level == null ? 0 : mc.level.getGameTime();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false), time = tick % 24000 + partial;
        int name = mc.font.width(boss.getName());
        g.drawString(mc.font, boss.getName(), g.guiWidth() / 2 - name / 2, event.getY() - 9, 0xFFFFFF);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.blit(style.frame(look), x, y, 0, 0, W, H, W, H);
        int full = Math.round(CHANNEL_W * progress), lost = Math.round(CHANNEL_W * trail[0]);
        int cx = x + CHANNEL_X, cy = y + CHANNEL_Y;
        if (lost > full) g.fill(cx + full, cy, cx + lost, cy + CHANNEL_H, 0xFFE8E2D0);
        if (full > 0) {
            g.fill(cx, cy, cx + full, cy + CHANNEL_H, 0xFF000000 | colour);
            g.fill(cx, cy, cx + full, cy + 2, 0xFF000000 | mix(colour, 0xFFFFFF, .45F));
            g.fill(cx, cy + CHANNEL_H - 2, cx + full, cy + CHANNEL_H, 0xFF000000 | mix(colour, 0x000000, .35F));
        }
        // Notches every tenth, as vanilla's notched bar has.
        for (int i = 1; i < 10; i++) g.fill(cx + CHANNEL_W * i / 10, cy, cx + CHANNEL_W * i / 10 + 1, cy + CHANNEL_H, 0x66000000);
        style.channel(g, x, y, look);
        float pulse = .8F + .2F * Mth.sin(time * .2F);
        int glow = colour;
        if (style.seats()) {
            // A new phase (or the bar's first frame) seats: its light flashes white and settles into the colour.
            long[] seat = SEAT.computeIfAbsent(boss.getId(), k -> new long[]{colour, tick});
            if (seat[0] != colour) { seat[0] = colour; seat[1] = tick; }
            float flash = Mth.clamp(1 - (tick - seat[1] + partial) / SEAT_TICKS, 0, 1);
            if (flash > 0) { glow = mix(colour, 0xFFFFFF, .8F * flash); pulse = Math.max(pulse, 1); }
        }
        g.setColor(((glow >> 16) & 255) / 255F * pulse, ((glow >> 8) & 255) / 255F * pulse, (glow & 255) / 255F * pulse, 1);
        g.blit(style.glow(look), x, y, 0, 0, W, H, W, H);
        g.setColor(1, 1, 1, 1);
        style.over(g, x, y, look, boss, colour, pulse, time);
        RenderSystem.disableBlend();
        event.setIncrement(INCREMENT);
    }

    /** A spark of light riding the front half of each orbit ring ({rx, ry, tilt} about cx, cy, as the generator drew them). */
    static void sparks(GuiGraphics g, float cx, float cy, float[][] rings, int colour, float time) {
        for (int i = 0; i < rings.length; i++) {
            float rx = rings[i][0], ry = rings[i][1], tilt = rings[i][2];
            float a = time * (.07F + .02F * i) + i * 2.1F;
            if (Mth.sin(a) <= .05F) continue;
            float ex = Mth.cos(a) * rx, ey = Mth.sin(a) * ry;
            int px = Math.round(cx + ex * Mth.cos(tilt) - ey * Mth.sin(tilt)), py = Math.round(cy + ex * Mth.sin(tilt) + ey * Mth.cos(tilt));
            int halo = 0xB0000000 | mix(colour, 0xFFFFFF, .5F);
            g.fill(px - 1, py, px + 2, py + 1, halo);
            g.fill(px, py - 1, px + 1, py + 2, halo);
            g.fill(px, py, px + 1, py + 1, 0xFFFFFFFF);
        }
    }

    static int mix(int a, int b, float k) {
        int r = (int) Mth.lerp(k, (a >> 16) & 255, (b >> 16) & 255), gr = (int) Mth.lerp(k, (a >> 8) & 255, (b >> 8) & 255), bl = (int) Mth.lerp(k, a & 255, b & 255);
        return r << 16 | gr << 8 | bl;
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { TRAIL.clear(); SEAT.clear(); }
}
