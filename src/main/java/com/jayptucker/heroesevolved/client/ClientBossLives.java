package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

/** The local player's lives in the fight they're in, as the server said ({@code network/BossLivesPayload}). */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientBossLives {
    private static int fight = -1, lost;

    private ClientBossLives() {}

    public static void set(int fight, int lost) {
        ClientBossLives.fight = fight;
        ClientBossLives.lost = lost;
    }

    /** In a fight that counts lives (the heads show). */
    public static boolean fighting() { return fight >= 0; }

    /** Lives lost in it. */
    public static int lost() { return lost; }

    @SubscribeEvent
    public static void loggedOut(ClientPlayerNetworkEvent.LoggingOut event) { fight = -1; lost = 0; }
}
