package com.jayptucker.heroesevolved.gui;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.FlareClient;
import com.jayptucker.heroesevolved.client.FlareWatchClient;
import com.jayptucker.heroesevolved.flare.FlareGeometry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The solar flare's countdown (flare/SolarFlare), large under the top of the screen (below any boss bars): its name, the
 * days, hours and minutes left by the world's clock, and a bar with the sun at its end; amber in the storm, red-gold in
 * the heat, and "THE FLARE HAS ARRIVED" from then on. It shows in every dimension, since it is the world's clock; hidden
 * with the HUD.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class FlareHudOverlay {
    private static final int AMBER = 0xFFFFC23A, HOT = 0xFFFF6A2A, WHITE = 0xFFFFF6D8, SHADE = 0xA0140A04, TRACK = 0x90302018;
    /** The bottom of the boss bars drawn this frame (they draw first), so the countdown sits under them. */
    private static int bossBottom;
    /** The bottom of the countdown drawn this frame, or 0: Jade's box moves down under it (compat/jade). */
    private static int bottom;
    public static int bottom() { return bottom; }

    private FlareHudOverlay() {}

    @SubscribeEvent
    public static void register(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "flare"), FlareHudOverlay::render);
        NeoForge.EVENT_BUS.addListener((CustomizeGuiOverlayEvent.BossEventProgress e) -> bossBottom = Math.max(bossBottom, e.getY() + e.getIncrement()));
    }

    /** The two and a half weeks as one small line, a sun and the time left, so it can stay up all that while. */
    private static void line(GuiGraphics g, net.minecraft.client.gui.Font font, int cx, int top) {
        String clock = FlareWatchClient.countdown();
        int width = font.width(clock) + 20, left = cx - width / 2;
        bottom = top + 14;
        g.fill(left, top, left + width, bottom, SHADE);
        g.fill(left + 4, top + 3, left + 10, top + 9, AMBER);
        g.fill(left + 5, top + 4, left + 9, top + 8, WHITE);
        g.fill(left + 6, top + 4, left + 7, top + 8, 0xFF402010);
        g.drawString(font, clock, left + 15, top + 3, AMBER, true);
        g.fill(left + 4, top + 12, left + width - 4, top + 13, TRACK);
        g.fill(left + 4, top + 12, left + 4 + Math.round((width - 8) * Mth.clamp(FlareWatchClient.progress(), 0, 1)), top + 13, AMBER);
    }

    private static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        int below = bossBottom;
        bossBottom = bottom = 0;
        // The new world's countdown, in real time, for those who know of it (flare/FlareWatch); or the old world's.
        boolean watch = FlareWatchClient.active();
        if (mc.options.hideGui || mc.player == null || !watch && !FlareClient.counting()) return;
        if (watch && !FlareWatchClient.large()) { line(g, mc.font, g.guiWidth() / 2, Math.max(4, below + 2)); return; }
        float partial = delta.getGameTimeDeltaPartialTick(false);
        float progress = watch ? FlareWatchClient.progress() : FlareClient.progress(partial);
        FlareGeometry.Stage stage = FlareGeometry.stage(progress);
        var font = mc.font;
        int cx = g.guiWidth() / 2, top = Math.max(4, below + 2);
        long time = mc.level == null ? 0 : mc.level.getGameTime();
        boolean arrived = stage == FlareGeometry.Stage.ARRIVED;
        // Hotter in its last tenth, blinking in its last hundredth; white and amber once it has hit.
        boolean hot = progress >= FlareGeometry.LAST_HOURS;
        int colour = arrived ? ((time / 10) % 2 == 0 ? WHITE : AMBER) : hot ? (progress > .99F && (time / 6) % 2 == 0 ? WHITE : HOT) : AMBER;
        Component title = Component.translatable(arrived ? "hud.heroesevolved.flare.arrived" : "hud.heroesevolved.flare");
        String clock = arrived ? "" : watch ? FlareWatchClient.countdown() : FlareClient.countdown();
        int titleWidth = font.width(title);
        int clockWidth = font.width(clock) * 2;
        int width = Math.max(140, Math.max(titleWidth + 16, clockWidth + 16));
        int height = arrived ? 18 : 40;
        bottom = top + height;
        g.fill(cx - width / 2, top, cx + width / 2, bottom, SHADE);
        g.drawCenteredString(font, title, cx, top + 4, colour);
        if (!arrived) {
            g.pose().pushPose();
            g.pose().translate(cx - clockWidth / 2F, top + 15, 0);
            g.pose().scale(2, 2, 1);
            g.drawString(font, clock, 0, 0, colour, true);
            g.pose().popPose();
            int barLeft = cx - width / 2 + 8, barRight = cx + width / 2 - 8, barY = top + height - 5;
            g.fill(barLeft, barY, barRight, barY + 2, TRACK);
            int filled = barLeft + Math.round((barRight - barLeft) * Mth.clamp(progress, 0, 1));
            g.fill(barLeft, barY, filled, barY + 2, colour);
            // The sun at its end, waiting.
            g.fill(barRight - 1, barY - 2, barRight + 3, barY + 4, hot ? WHITE : AMBER);
        }
    }
}
