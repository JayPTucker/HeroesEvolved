package com.jayptucker.heroesevolved.aerolite;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.Airborne;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Aerolite's game events on both sides. A player over a lift takes no fall (their fall distance is cleared on both
 * sides each tick, and a landing there is cancelled), and on a server they are excused from the floating kick
 * ({@link Airborne#moved}) while it holds them up. Plain item entities over a lift ride it ({@link AeroliteLift#carry(ItemEntity)}).
 * The player's own climb and the armour's drift run on their client ({@code client/aerolite/AeroliteClient}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class AeroliteEvents {
    private AeroliteEvents() {}

    @SubscribeEvent
    public static void playerTick(PlayerTickEvent.Pre event) {
        Player player = event.getEntity();
        if (player.isSpectator() || !AeroliteLift.over(player)) return;
        player.resetFallDistance();
        if (player instanceof ServerPlayer server) Airborne.moved(server);
    }

    @SubscribeEvent
    public static void itemTick(EntityTickEvent.Pre event) {
        if (event.getEntity() instanceof ItemEntity item) AeroliteLift.carry(item);
    }

    @SubscribeEvent
    public static void fall(LivingFallEvent event) {
        if (AeroliteLift.over(event.getEntity())) event.setCanceled(true);
    }
}
