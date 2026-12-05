package com.jayptucker.heroesevolved.conjure;

import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** Whose element a coat or armour is, and whether it is still switched on. */
final class ConjureRules {
    private ConjureRules() {}

    /** The player's awakened power, or null. */
    static ResourceLocation power(ServerPlayer player) {
        return PlayerAbilityService.getData(player).assignedPower()
                .filter(e -> e.getValue().isUnlocked()).map(java.util.Map.Entry::getKey).orElse(null);
    }

    /**
     * Whether the power is still on. Only what switches a power off ends a coat or armour (a dampener, the man in the
     * gray suit, the eclipse, a power stolen in the Collection, a supercharge's backlash), not a moment frozen or held
     * in stopped time, which only stops new moves.
     */
    static boolean powerOn(ServerPlayer player) {
        ResourceLocation power = power(player);
        return power != null
                && !com.jayptucker.heroesevolved.dampener.Dampening.dampened(player)
                && !com.jayptucker.heroesevolved.company.SuppressorField.suppresses(player)
                && !com.jayptucker.heroesevolved.events.EclipseService.arePowersSuppressed(player)
                && !com.jayptucker.heroesevolved.story.sylar.CollectionArena.stolen(player)
                && !com.jayptucker.heroesevolved.amplify.Amplification.locked(player, power);
    }
}
