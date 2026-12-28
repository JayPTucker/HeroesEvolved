package com.jayptucker.heroesevolved.client.hole;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.CrossReadyPayload;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * This client's player is held by Sylar's black hole (network/HeldPayload; endgame/hole/BlackHole): once
 * whoever watched his death has seen the island eaten ({@link LastCutFilm}), they float in space in their own eyes, see his
 * powers strike the sun, and a rift takes them ({@link DriftFilm}); and when that is over the server is told this player is ready to cross into the new world (network/CrossReadyPayload;
 * newworld/Crossing). The rift's light fills the screen until they open their eyes falling
 * ({@code client/newworld/LandfallClient}), over the game's loading screen too; if the server keeps them (the hole is still
 * eating the End) it fades to black.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class HeldClient {
    /** The light through the rift, filling everything (0xRRGGBB). */
    public static final int LIGHT = 0xFFFCF2;
    /** The light stays this long while the server keeps them, then fades over as long again. */
    private static final int LIT = 40;
    /** After they are let go, the light (or the black) stays over the screen at most this long for the fall to begin. */
    private static final int COVER = 60;
    private static boolean held, told, drifted, lit;
    /** Where the drift starts from, in its ticks. */
    private static int from;
    /** Ticks since the drift ended (while held), and left of the cover after being let go. */
    private static int waited, cover;

    private HeldClient() {}

    public static boolean held() { return held; }

    /** Whether the films are over and they wait to be let into the new world. */
    public static boolean waiting() { return held && told || cover > 0; }

    /** The server's word. */
    public static void held(boolean now, int film) {
        if (!now && held && told) cover = COVER;
        held = now;
        told = false;
        if (now) {
            // Nothing to see first (as at a login): dark until they fall.
            drifted = film < 0;
            lit = false;
            from = Math.max(0, film);
            waited = cover = 0;
            HeroesEvolved.LOGGER.info("Held by the black hole{}", film >= 0 ? ", the film first" : "");
        }
    }

    /** Whether a film still plays (then the server waits). */
    private static boolean filming() { return LastCutFilm.playing() || DriftFilm.playing(); }

    /** How white what covers the screen is: 1 the rift's light, 0 black (and before the drift, or without one, black). */
    public static float light() { return lit ? 1 - Math.clamp((waited - LIT) / (float) LIT, 0, 1) : 0; }

    /** How far LOADING is on the screen: once the films are over and the light has gone, while the server gets the new world ready. */
    public static float word() { return held && told || cover > 0 ? Math.min(1 - light(), waited / 12F) : 0; }

    /** What covers the screen now (0xAARRGGBB). */
    private static int color() {
        float light = light();
        return 0xFF000000 | Math.round((LIGHT >> 16 & 255) * light) << 16 | Math.round((LIGHT >> 8 & 255) * light) << 8 | Math.round((LIGHT & 255) * light);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (cover > 0 && (--cover == 0 || com.jayptucker.heroesevolved.client.newworld.LandfallClient.on())) { cover = 0; lit = false; }
        if (held && told) waited++;
        if (!held || told || mc.level == null || mc.player == null || filming() || mc.getConnection() == null) return;
        if (!drifted) {
            drifted = lit = true;
            DriftFilm.start(from);
            return;
        }
        told = true;
        PacketDistributor.sendToServer(CrossReadyPayload.INSTANCE);
        HeroesEvolved.LOGGER.info("The films are over: ready to cross");
    }

    /** The light between the films and the fall, over everything (nothing of the empty End shows through). */
    @SubscribeEvent(priority = EventPriority.LOW) public static void over(RenderGuiEvent.Post event) {
        if (!held && cover <= 0 || filming()) return;
        event.getGuiGraphics().fill(0, 0, event.getGuiGraphics().guiWidth(), event.getGuiGraphics().guiHeight(), color());
        com.jayptucker.heroesevolved.client.newworld.LoadingWord.draw(event.getGuiGraphics(), word());
    }

    /** And over the screen the game loads the new world behind. */
    @SubscribeEvent public static void loading(net.neoforged.neoforge.client.event.ScreenEvent.Render.Post event) {
        if (cover > 0 && event.getScreen() instanceof net.minecraft.client.gui.screens.ReceivingLevelScreen) {
            event.getGuiGraphics().fill(0, 0, event.getScreen().width, event.getScreen().height, color());
            com.jayptucker.heroesevolved.client.newworld.LoadingWord.draw(event.getGuiGraphics(), word());
        }
    }

    @SubscribeEvent public static void hud(RenderGuiLayerEvent.Pre event) { if (held && !filming()) event.setCanceled(true); }

    @SubscribeEvent public static void left(ClientPlayerNetworkEvent.LoggingOut event) { held = told = drifted = lit = false; waited = cover = 0; }
}
