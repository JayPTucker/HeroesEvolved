package com.jayptucker.heroesevolved.events;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.sonic.Notes;
import com.jayptucker.heroesevolved.sonic.SonicService;
import com.jayptucker.heroesevolved.sonic.SonicSkills;
import com.jayptucker.heroesevolved.sonic.Walls;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LightningBolt;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class SonicEvents {
    @SubscribeEvent public static void tick(ServerTickEvent.Post event) { SonicService.tick(event.getServer()); }
    /** An explosion, or thunder: any note near enough to it sends one more ring. (A bell is {@code sonic/Listening}'s.) */
    @SubscribeEvent public static void explosion(ExplosionEvent.Detonate event) { if (event.getLevel() instanceof ServerLevel level) SonicService.loudSound(level, event.getExplosion().center()); }
    @SubscribeEvent public static void thunder(EntityJoinLevelEvent event) { if (event.getEntity() instanceof LightningBolt bolt && event.getLevel() instanceof ServerLevel level) SonicService.loudSound(level, bolt.position()); }
    /** A mob that's walking to a hum, or that can't hear anybody, picks nobody new until it can. */
    @SubscribeEvent public static void target(LivingChangeTargetEvent event) {
        var to = event.getNewAboutToBeSetTarget();
        if (to != null && (Notes.lured(event.getEntity()) || SonicSkills.hushed(event.getEntity()) || Walls.muffles(event.getEntity(), to))) event.setCanceled(true);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { if (event.getEntity() instanceof ServerPlayer player) SonicService.forget(player); }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) { if (event.getEntity() instanceof ServerPlayer player) SonicService.forget(player); }
    @SubscribeEvent public static void stop(ServerStoppingEvent event) { SonicService.clear(); }
}
