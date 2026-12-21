package com.jayptucker.heroesevolved.ability.types;

import com.jayptucker.heroesevolved.ability.*;
import com.jayptucker.heroesevolved.aurora.AuroraService;
import com.jayptucker.heroesevolved.aurora.AuroraService.Move;
import com.jayptucker.heroesevolved.intro.PowerIntroService;

import java.util.Map;

/** Aurora: the planet's magnetic field. Each key is five moves by how it is pressed ({@link AuroraService}). */
public final class AuroraAbility implements Ability {
    private static AbilityAction action(Move move, int tier, int energy, int cooldown) {
        return SimpleAction.builder(move.key, tier).cost(() -> energy, () -> cooldown)
                .canUse(c -> AuroraService.canUse(c, move))
                .activate(c -> AuroraService.press(c, move))
                .followUp(c -> AuroraService.followUp(c, move))
                .release(c -> AuroraService.release(c.player(), move)).build();
    }
    private static final Map<AbilitySlot, AbilityAction> ACTIONS = Map.of(
            AbilitySlot.PRIMARY, action(Move.PULL, 1, 8, 24),
            AbilitySlot.SECONDARY, action(Move.RIBBONS, 1, 10, 60),
            AbilitySlot.TERTIARY, action(Move.VOLLEY, 2, 10, 24),
            AbilitySlot.QUATERNARY, action(Move.REPULSE, 3, 14, 70),
            AbilitySlot.QUINARY, action(Move.FIELD, 4, 12, 50));
    @Override public AbilityDefinition definition() { return new AbilityDefinition(0, 0, 5, AbilityActivationType.INSTANT); }
    @Override public Map<AbilitySlot, AbilityAction> actions() { return ACTIONS; }
    @Override public boolean canUse(AbilityUseContext context) { return false; }
    @Override public AbilityActivationResult activate(AbilityUseContext context) { return AbilityActivationResult.REJECTED; }
    @Override public void onAwaken(AbilityUseContext context) { PowerIntroService.acquired(context.player(), context.abilityId()); }
    @Override public void onRevoked(AbilityUseContext context) { com.jayptucker.heroesevolved.newpower.Casts.forget(context.player()); }
}
