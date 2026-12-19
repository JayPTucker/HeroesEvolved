package com.jayptucker.heroesevolved.gui;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.FlareClient;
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

    private FlareHudOverlay() {}

    @SubscribeEvent
    public static void register(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "flare"), FlareHudOverlay::render);
        NeoForge.EVENT_BUS.addListener((CustomizeGuiOverlayEvent.BossEventProgress e) -> bossBottom = Math.max(bossBottom, e.getY() + e.getIncrement()));
    }

    private static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        int below = bossBottom;
        bossBottom = 0;
        if (mc.options.hideGui || mc.player == null || !FlareClient.active()) return;
        float partial = delta.getGameTimeDeltaPartialTick(false);
        float progress = FlareClient.progress(partial);
        FlareGeometry.Stage stage = FlareGeometry.stage(progress);
        var font = mc.font;
        int cx = g.guiWidth() / 2, top = Math.max(4, below + 2);
        long time = mc.level == null ? 0 : mc.level.getGameTime();
        boolean arrived = stage == FlareGeometry.Stage.ARRIVED;
        // Hotter in its last tenth, blinking in its last hundredth; white and amber once it has hit.
        boolean hot = progress >= FlareGeometry.LAST_HOURS;
        int colour = arrived ? ((time / 10) % 2 == 0 ? WHITE : AMBER) : hot ? (progress > .99F && (time / 6) % 2 == 0 ? WHITE : HOT) : AMBER;
        Component title = Component.translatable(arrived ? "hud.heroesevolved.flare.arrived" : "hud.heroesevolved.flare");
        String clock = arrived ? "" : FlareClient.countdown();
        int titleWidth = font.width(title);
        int clockWidth = font.width(clock) * 2;
        int width = Math.max(140, Math.max(titleWidth + 16, clockWidth + 16));
        int height = arrived ? 18 : 40;
        g.fill(cx - width / 2, top, cx + width / 2, top + height, SHADE);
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
