package com.jayptucker.heroesevolved.events;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.speed.SpeedService;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class SpeedEvents {
    @SubscribeEvent public static void eat(LivingEntityUseItemEvent.Tick e) {
        if (e.getEntity() instanceof net.minecraft.world.entity.player.Player player
                && e.getItem().has(net.minecraft.core.component.DataComponents.FOOD)
                && e.getItem().getUseAnimation() == net.minecraft.world.item.UseAnim.EAT
                && com.jayptucker.heroesevolved.speed.SpeedMovement.accelerating(player)
                && e.getDuration() > 1)
            // Vanilla consumes the final tick and applies hunger, effects, and stack changes once.
            e.setDuration(Math.max(1, e.getDuration() - 3));
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post e) { SpeedService.tick(e.getServer()); }
    @SubscribeEvent(priority = EventPriority.HIGH) public static void hurt(LivingIncomingDamageEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && SpeedService.dodge(p, e.getSource())) { e.setCanceled(true); return; }
        if (e.getSource().getDirectEntity() instanceof ServerPlayer attacker
                && e.getSource().is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK) && !SpeedService.inPowerHit()
                // What the wake does isn't a punch; a blow of their own fighting is.
                && (!com.jayptucker.heroesevolved.combat.StyleHits.dealing() || com.jayptucker.heroesevolved.speed.SpeedStyle.striking()))
            e.setAmount(SpeedService.punch(attacker, e.getEntity(), e.getAmount()));
    }
    // A speedster under Accelerate lands on their feet from any height.
    @SubscribeEvent public static void fall(LivingFallEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && SpeedService.active(p)) { e.setDistance(0); e.setDamageMultiplier(0); }
    }
    @SubscribeEvent public static void attack(net.neoforged.neoforge.event.entity.player.AttackEntityEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) SpeedService.beforePunch(p, e.getTarget());
    }
    // On the balls of their feet: nothing hears them go by, and it has to be a lot nearer to see them.
    @SubscribeEvent public static void step(net.neoforged.neoforge.event.VanillaGameEvent e) {
        if (e.getCause() instanceof ServerPlayer p && com.jayptucker.heroesevolved.speed.SpeedMoves.hushed(p)
                && (e.getVanillaEvent().is(net.minecraft.world.level.gameevent.GameEvent.STEP) || e.getVanillaEvent().is(net.minecraft.world.level.gameevent.GameEvent.HIT_GROUND) || e.getVanillaEvent().is(net.minecraft.world.level.gameevent.GameEvent.SWIM))) e.setCanceled(true);
    }
    @SubscribeEvent public static void seen(net.neoforged.neoforge.event.entity.living.LivingEvent.LivingVisibilityEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && com.jayptucker.heroesevolved.speed.SpeedMoves.hushed(p)) e.modifyVisibility(.4);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e) { if (e.getEntity() instanceof ServerPlayer p) SpeedService.forget(p); }
    // A death or a portal ends the run but not the minute behind it: Overrun can still go back into it.
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e) { if (e.getEntity() instanceof ServerPlayer p) SpeedService.interrupt(p); }
    @SubscribeEvent public static void death(LivingDeathEvent e) { if (e.getEntity() instanceof ServerPlayer p) SpeedService.interrupt(p); }
    @SubscribeEvent public static void stop(ServerStoppingEvent e) { SpeedService.clear(); }
}
