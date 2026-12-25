package com.jayptucker.heroesevolved.events;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.time.TimeMoves;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** The world's side of Space-Time's moves ({@link TimeMoves}): its ticks, and everything that ends them. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class SpaceTimeEvents {
    private SpaceTimeEvents() {}

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) { TimeMoves.tick(event.getServer()); }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { if (event.getEntity() instanceof ServerPlayer p) TimeMoves.forget(p); }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) { if (event.getEntity() instanceof ServerPlayer p) TimeMoves.crossed(p); }
    @SubscribeEvent public static void death(LivingDeathEvent event) { if (event.getEntity() instanceof ServerPlayer p) TimeMoves.forget(p); }
    @SubscribeEvent public static void stopping(ServerStoppingEvent event) { TimeMoves.clear(); }
}
