package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

/** The local player's lives in the fight they're in, as the server said ({@code network/BossLivesPayload}). */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientBossLives {
    private static int lost = -1;

    private ClientBossLives() {}

    public static void set(int lost) { ClientBossLives.lost = lost; }

    /** In a fight that counts lives (the heads show). */
    public static boolean fighting() { return lost >= 0; }

    /** Lives lost in it. */
    public static int lost() { return lost; }

    @SubscribeEvent
    public static void loggedOut(ClientPlayerNetworkEvent.LoggingOut event) { lost = -1; }
}
