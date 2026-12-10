package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.QuietPayload;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

import java.util.List;

/**
 * What this client was told about the quiet ({@link QuietPayload}): whether the local player's powers are dampened now
 * (the top-left keys grey out, {@code gui/AbilitySlotHudOverlay}) and who wears the Haitian's necklace
 * ({@link NecklaceLayer}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientQuiet {
    private static boolean quiet;
    private static List<Integer> wearers = List.of();

    private ClientQuiet() {}

    public static void receive(QuietPayload payload) {
        quiet = payload.quiet();
        wearers = payload.wearers();
    }

    /** True while the local player's powers are dampened by anything. */
    public static boolean quiet() { return quiet; }

    /** True if {@code entity} wears the necklace. */
    public static boolean wears(Entity entity) { return wearers.contains(entity.getId()); }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { quiet = false; wearers = List.of(); }
}
