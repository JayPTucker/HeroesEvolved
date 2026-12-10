package com.jayptucker.heroesevolved.events;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.time.TimeStopService;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class TimeStopEvents {
    private TimeStopEvents() {
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        TimeStopService.tick(event.getServer());
    }

    @SubscribeEvent
    public static void onIncomingDamage(
            net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event
    ) {
        if (TimeStopService.storeImpact(
                event.getEntity(), event.getSource(), event.getAmount())) {
            event.setCanceled(true);
        }
    }

    /**
     * A body held still (stopped time, ice, a rewind) lands no blow by any road: the vanilla attack packet is refused
     * already (StoppedTimeInputMixin), but a fighting style's fallback punch and other mods' calls reach
     * {@code Player.attack} directly (Trello #292).
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onAttack(net.neoforged.neoforge.event.entity.player.AttackEntityEvent event) {
        if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player
                && com.jayptucker.heroesevolved.ability.service.PowerRules.immobilized(player)) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onEntityTick(EntityTickEvent.Pre event) {
        if (TimeStopService.shouldStopEntityTick(event.getEntity())) {
            event.setCanceled(true);
        }
    }
}
