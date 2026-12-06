package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.ClientFists;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** When the local player's fists come down, what they hold rises back into view the way a newly picked item does. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class FistsClient {
    private static boolean wasUp;

    private FistsClient() {}

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        boolean up = mc.player != null && ClientFists.up(mc.player.getId());
        if (wasUp && !up && mc.player != null) {
            mc.gameRenderer.itemInHandRenderer.itemUsed(InteractionHand.MAIN_HAND);
            mc.gameRenderer.itemInHandRenderer.itemUsed(InteractionHand.OFF_HAND);
        }
        wasUp = up;
    }

    @SubscribeEvent
    public static void out(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientFists.clear();
        wasUp = false;
    }
}
