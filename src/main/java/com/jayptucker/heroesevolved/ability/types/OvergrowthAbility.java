package com.jayptucker.heroesevolved.ability.types;

import com.jayptucker.heroesevolved.ability.*;
import com.jayptucker.heroesevolved.intro.PowerIntroService;
import com.jayptucker.heroesevolved.overgrowth.OvergrowthService;
import com.jayptucker.heroesevolved.overgrowth.OvergrowthService.Move;

import java.util.Map;

/** Overgrowth: what you plant goes on growing until you pick it. Each key is six moves by how it is pressed ({@link OvergrowthService}). */
public final class OvergrowthAbility implements Ability {
    private static AbilityAction action(Move move, int tier, int energy, int cooldown) {
        return SimpleAction.builder(move.key, tier).cost(() -> energy, () -> cooldown)
                .canUse(c -> OvergrowthService.canUse(c, move))
                .activate(c -> OvergrowthService.press(c, move))
                .followUp(c -> OvergrowthService.followUp(c, move))
                .release(c -> OvergrowthService.release(c.player(), move)).build();
    }
    private static final Map<AbilitySlot, AbilityAction> ACTIONS = Map.of(
            AbilitySlot.PRIMARY, action(Move.BURR, 1, 7, 10),
            AbilitySlot.SECONDARY, action(Move.TENDRIL, 1, 8, 16),
            AbilitySlot.TERTIARY, action(Move.SPRING, 2, 6, 14),
            AbilitySlot.QUATERNARY, action(Move.HEDGE, 3, 16, 70),
            AbilitySlot.QUINARY, action(Move.TREE, 4, 22, 100));
    @Override public AbilityDefinition definition() { return new AbilityDefinition(0, 0, 5, AbilityActivationType.INSTANT); }
    @Override public Map<AbilitySlot, AbilityAction> actions() { return ACTIONS; }
    @Override public boolean canUse(AbilityUseContext context) { return false; }
    @Override public AbilityActivationResult activate(AbilityUseContext context) { return AbilityActivationResult.REJECTED; }
    @Override public void onAwaken(AbilityUseContext context) { PowerIntroService.acquired(context.player(), context.abilityId()); }
    @Override public void onRevoked(AbilityUseContext context) { com.jayptucker.heroesevolved.newpower.Casts.forget(context.player()); }
}
