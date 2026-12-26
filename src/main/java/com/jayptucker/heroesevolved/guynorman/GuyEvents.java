package com.jayptucker.heroesevolved.guynorman;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** What {@link GuyFight} hears of the world: its ticks, who would have died of him, and who knocks a friend out of stopped time. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class GuyEvents {
    private GuyEvents() {}

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) { GuyFight.tick(); }
    @SubscribeEvent public static void stop(ServerStoppingEvent event) { GuyFight.stop(); }
    @SubscribeEvent public static void left(PlayerEvent.PlayerLoggedOutEvent event) { if (GuyFight.now() != null && event.getEntity() instanceof ServerPlayer p) GuyFight.now().free(p); }

    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void dies(LivingDeathEvent event) {
        if (GuyFight.now() == null || !(event.getEntity() instanceof ServerPlayer p) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        if (GuyFight.carry(p)) event.setCanceled(true);
    }
    /** A friend's blow gets somebody out of it, whatever the rules on hitting friends are: it isn't a blow. */
    @SubscribeEvent(priority = EventPriority.HIGH) public static void knocks(AttackEntityEvent event) {
        if (GuyFight.now() != null && event.getTarget() instanceof ServerPlayer p && GuyFight.knocked(p, event.getEntity())) event.setCanceled(true);
    }
}
