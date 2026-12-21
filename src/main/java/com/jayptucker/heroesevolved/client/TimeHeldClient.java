package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

/**
 * A small note at the top of the screen, below any boss bars, while changed time holds you (the server's TimeHeld): you can't move, or your body lags
 * behind your thoughts, almost as if someone is messing with time. It names nobody and fades in and out; the quiet hint in
 * chat is still sent.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class TimeHeldClient {
    /** Ticks the note takes to fade in, and out once time lets you go. */
    private static final int FADE = 10;
    /** Toasts in the top right are this wide (Toast.width's default) and this tall a slot. */
    private static final int TOAST_WIDTH = 160, TOAST_SLOT = 32;
    private static int state, shown, fade;
    /** Where the note is drawn, eased toward where it should be as toasts come and go; below zero, not placed yet. */
    private static float drawnY = -1;

    private TimeHeldClient() {}

    public static void set(int next) {
        if (next != 0 && next != OUTSIDE) shown = next;
        state = next;
    }

    /** The server's TimeHeld.OUTSIDE: outside time by your own Stopped Clock. Held, with no note. */
    private static final int OUTSIDE = 3;

    /** What the server last said holds this player: 0 free, 1 slowed, 2 stopped (for previews). */
    public static int state() { return state & ~JOIN; }

    /** Added to the state for a time user who could join the time holding them (the server's TimeHeld.JOIN). */
    private static final int JOIN = 4;

    /** Whether the note is on screen, even fading (field notes make way for it). */
    public static boolean showing() { return fade > 0 && shown != 0 && state != OUTSIDE; }

    /** How far the note has faded in, 0 to 1. */
    public static float alpha() { return fade / (float) FADE; }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        fade = Math.clamp(fade + (state != 0 && state != OUTSIDE ? 1 : -1), 0, FADE);
        if (fade == 0) drawnY = -1;
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { state = shown = fade = 0; drawnY = -1; }

    /** Whether stopped time holds this player now (not only slows them). */
    public static boolean stopped() { return state() == 2 || state == OUTSIDE; }

    /**
     * Stopped time holds the body on this side too (Trello #292). The server refuses a frozen player's moves, hits and
     * uses, but a client that kept walking was put back over and over, and one that kept clicking still swung.
     */
    @SubscribeEvent public static void movement(net.neoforged.neoforge.client.event.MovementInputUpdateEvent event) {
        if (!stopped() || event.getEntity() != Minecraft.getInstance().player) return;
        var input = event.getInput();
        input.forwardImpulse = 0; input.leftImpulse = 0; input.jumping = false; input.shiftKeyDown = false;
        input.up = input.down = input.left = input.right = false;
    }

    @SubscribeEvent public static void hold(net.neoforged.neoforge.event.tick.PlayerTickEvent.Pre event) {
        if (stopped() && event.getEntity() instanceof net.minecraft.client.player.LocalPlayer self) {
            self.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            self.setSprinting(false);
            self.fallDistance = 0;
        }
    }

    /** No swing, use or block touched while time stands still around you. */
    @SubscribeEvent public static void keys(net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered event) {
        if (stopped() && Minecraft.getInstance().player != null) { event.setSwingHand(false); event.setCanceled(true); }
    }

    static void draw(GuiGraphics g, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (fade == 0 || shown == 0 || mc.options.hideGui || mc.player == null) return;
        float alpha = Math.clamp((fade + (state != 0 ? partial : -partial)) / FADE, 0, 1);
        boolean stopped = (shown & ~JOIN) == 2;
        Component text = Component.translatable(stopped ? "time.heroesevolved.held.stop" : "time.heroesevolved.held.slow")
                .withStyle(net.minecraft.ChatFormatting.ITALIC);
        // A speedster or traveller is told how to move in it: their own slow or stop joins it.
        if ((shown & JOIN) != 0) text = text.copy().append(" ").append(Component.translatable("time.heroesevolved.held.join").withStyle(net.minecraft.ChatFormatting.ITALIC));
        // At the top, clear of chat (where the hints in grey land as time changes) and below any boss bars, wrapped
        // to a short width: at a large GUI scale one line once ran off both sides of the screen.
        var lines = mc.font.split(text, Math.min(g.guiWidth() - 24, 300));
        int width = 0;
        for (var line : lines) width = Math.max(width, mc.font.width(line));
        // A painted boss bar (Sylar's in the frozen city) is taller than vanilla's.
        int bosses = 0;
        for (var boss : ((com.jayptucker.heroesevolved.mixin.BossOverlayAccess) mc.gui.getBossOverlay()).heroes$events().values())
            bosses += PaintedBossBar.height(boss);
        int target = 8 + bosses, x = (g.guiWidth() - width) / 2;
        // Toasts are drawn over the whole HUD down the top right, and the advancement for being frozen pops up there just
        // as this note does: when the note would reach under them, it sits below them until they go.
        int toasts = ((com.jayptucker.heroesevolved.mixin.ToastsAccess) mc.getToasts()).heroes$occupied().length() * TOAST_SLOT;
        if (toasts > 0 && x + width + 6 > g.guiWidth() - TOAST_WIDTH - 4) target = Math.max(target, toasts + 8);
        drawnY = drawnY < 0 ? target : drawnY + (target - drawnY) * 0.25F;
        int y = Math.round(drawnY);
        int back = Math.round(alpha * 0x70) << 24 | 0x0C0A14;
        g.fill(x - 6, y - 4, x + width + 6, y + lines.size() * 10 + 3, back);
        // Cold violet while time is stopped, amber while it is slowed: the same colours the screen takes.
        int colour = Math.max(4, Math.round(alpha * 255)) << 24 | (stopped ? 0xCDBEFF : 0xFFD58A);
        for (var line : lines) {
            g.drawString(mc.font, line, (g.guiWidth() - mc.font.width(line)) / 2, y, colour, false);
            y += 10;
        }
    }

    @EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Layers {
        @SubscribeEvent public static void register(RegisterGuiLayersEvent e) {
            e.registerAboveAll(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "time_held"),
                    (g, delta) -> draw(g, delta.getGameTimeDeltaPartialTick(false)));
        }
    }
}
