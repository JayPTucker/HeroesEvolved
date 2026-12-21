package com.jayptucker.heroesevolved.client.effects;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.setpiece.FlightContrails;
import com.jayptucker.heroesevolved.client.effects.setpiece.SurfaceWake;
import com.jayptucker.heroesevolved.network.ClientFlightVisualState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * Forgets every flyer's drawn state when the client's world unloads. The contrails it once laid down as particle
 * streaks, one a tick, are drawn whole every frame by {@link FlightContrails} now (December 2026).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class FlightVaporClient {
    private FlightVaporClient() {}

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            FlightContrails.clear(); SurfaceWake.clear(); ClientFlightVisualState.clear(); AbilityEffectRenderer.clear();
        }
    }
}
