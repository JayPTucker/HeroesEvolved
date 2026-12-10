package com.jayptucker.heroesevolved.events;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.electro.ElectroService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class ElectroEvents {
    private ElectroEvents() {
    }

    @SubscribeEvent
    public static void onServerTick(
            net.neoforged.neoforge.event.tick.ServerTickEvent.Post event
    ) {
        ElectroService.tick(event.getServer());
    }

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        // Lightning feeds an electrokinetic instead of hurting them.
        if (event.getEntity() instanceof ServerPlayer victim
                && event.getSource().is(DamageTypeTags.IS_LIGHTNING)
                && hasAwakenedElectrokinesis(victim)
                && !EclipseService.arePowersSuppressed(victim)
                && ElectroService.absorbLightning(victim)) {
            event.setCanceled(true);
            return;
        }

        // Static Touch: a direct melee blow, not an arrow or a power.
        if (event.getSource().getEntity() instanceof ServerPlayer attacker
                && event.getSource().getDirectEntity() == attacker
                && !ElectroService.isDealingPowerDamage()
                && event.getSource().is(net.minecraft.world.damagesource
                        .DamageTypes.PLAYER_ATTACK)
                && hasAwakenedElectrokinesis(attacker)
                && !EclipseService.arePowersSuppressed(attacker)) {
            int level = PlayerProgressionService.getLevel(attacker);
            // Vanilla resets attack strength before the damage lands, so it
            // cannot be read here; the energy cost limits spam-clicking.
            if (level >= ElectroService.STATIC_TOUCH_UNLOCK_LEVEL) {
                float bonus = ElectroService.staticTouch(
                        attacker, event.getEntity(), level);
                event.setAmount(event.getAmount() + bonus);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        // Whoever can use Charge keeps it: an electrokinetic, or an empath carrying Electrokinesis (its Echoes build and
        // spend the same Charge). It builds, fades and bleeds into water for both; a copy let go takes its Charge with it.
        if (com.jayptucker.heroesevolved.ability.PowerResources.holds(player, com.jayptucker.heroesevolved.ability.PowerResources.Resource.CHARGE)) {
            if (!EclipseService.arePowersSuppressed(player)) ElectroService.playerTick(player);
        } else if (ElectroService.charge(player) > 0 && com.jayptucker.heroesevolved.mimicry.MimicryService.borrower(player)) {
            ElectroService.drainCharge(player);
        }
    }

    @SubscribeEvent
    public static void tracking(net.neoforged.neoforge.event.entity.player.PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer watcher) ElectroService.tracking(watcher, event.getTarget());
    }

    @SubscribeEvent
    public static void logout(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) ElectroService.forget(player);
    }

    @SubscribeEvent
    public static void dimension(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) ElectroService.forget(player);
    }

    @SubscribeEvent
    public static void death(net.neoforged.neoforge.event.entity.living.LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) ElectroService.forget(player);
    }

    @SubscribeEvent
    public static void stop(net.neoforged.neoforge.event.server.ServerStoppingEvent event) {
        ElectroService.clear();
    }

    public static boolean hasAwakenedElectrokinesis(ServerPlayer player) {
        return PlayerAbilityService.getData(player).assignedPower()
                .filter(entry -> entry.getKey()
                        .equals(ModAbilities.ELECTROKINESIS_ID)
                        && entry.getValue().isUnlocked())
                .isPresent();
    }
}
