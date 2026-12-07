package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.VoiceConsentPayload;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

/**
 * Tells the server, on joining, whether this player lets Sylar copy their voice (the Effects settings answer; the
 * settings button sends every change). The server forgets it when they leave, so it is sent on every join.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class SylarVoiceClient {
    private SylarVoiceClient() {}

    @SubscribeEvent public static void login(ClientPlayerNetworkEvent.LoggingIn event) { VoiceConsentPayload.send(); }
}
