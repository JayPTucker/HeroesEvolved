package com.jayptucker.heroesevolved.client.hole;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.EruptionFilm;
import com.jayptucker.heroesevolved.network.CrossReadyPayload;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * This client's player is held by Sylar's black hole (network/HeldPayload; endgame/hole/BlackHole): the eruption film
 * plays if the server says so (or, for whoever watched his death, once that film has shown the island eaten:
 * {@link LastCutFilm}), and when every film is over the server is told this player is ready to cross into the new world
 * (network/CrossReadyPayload; newworld/Crossing). Until it lets them go the screen stays black.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class HeldClient {
    private static boolean held, told;

    private HeldClient() {}

    public static boolean held() { return held; }

    /** The server's word. */
    public static void held(boolean now, int film) {
        held = now;
        told = false;
        if (now) {
            if (film >= 0) EruptionFilm.start(film);
            HeroesEvolved.LOGGER.info("Held by the black hole{}", film >= 0 ? ", the film first" : "");
        }
    }

    /** Whether a film still plays (then the server waits). */
    private static boolean filming() { return EruptionFilm.playing() || LastCutFilm.playing(); }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!held || told || mc.level == null || mc.player == null || filming() || mc.getConnection() == null) return;
        told = true;
        PacketDistributor.sendToServer(CrossReadyPayload.INSTANCE);
        HeroesEvolved.LOGGER.info("The films are over: ready to cross");
    }

    /** Black between the films and the fall, over everything (nothing of the empty End shows through). */
    @SubscribeEvent public static void black(RenderGuiEvent.Post event) {
        if (!held || filming()) return;
        event.getGuiGraphics().fill(0, 0, event.getGuiGraphics().guiWidth(), event.getGuiGraphics().guiHeight(), 0xFF000000);
    }

    @SubscribeEvent public static void hud(RenderGuiLayerEvent.Pre event) { if (held && !filming()) event.setCanceled(true); }

    @SubscribeEvent public static void left(ClientPlayerNetworkEvent.LoggingOut event) { held = false; told = false; }
}
