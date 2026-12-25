package com.jayptucker.heroesevolved.ability.types;

import com.jayptucker.heroesevolved.ability.*;
import com.jayptucker.heroesevolved.duplication.DuplicationService;
import com.jayptucker.heroesevolved.duplication.DuplicationService.Move;
import com.jayptucker.heroesevolved.intro.PowerIntroService;

import java.util.Map;

/** Duplication: there is another of them, and it is them too. Each key is six moves by how it is pressed ({@link DuplicationService}). */
public final class DuplicationAbility implements Ability {
    private static AbilityAction action(Move move, int tier, int energy, int cooldown) {
        return SimpleAction.builder(move.key, tier).cost(() -> energy, () -> cooldown)
                .canUse(c -> DuplicationService.canUse(c, move))
                .activate(c -> DuplicationService.press(c, move))
                .followUp(c -> DuplicationService.followUp(c, move))
                .release(c -> DuplicationService.release(c.player(), move)).build();
    }
    private static final Map<AbilitySlot, AbilityAction> ACTIONS = Map.of(
            AbilitySlot.PRIMARY, action(Move.STEP, 1, 8, 10),
            AbilitySlot.SECONDARY, action(Move.ALL, 1, 14, 30),
            AbilitySlot.TERTIARY, action(Move.CHANGE, 2, 8, 20),
            AbilitySlot.QUATERNARY, action(Move.FOLD, 3, 10, 30),
            AbilitySlot.QUINARY, action(Move.SCATTER, 4, 22, 120));
    @Override public AbilityDefinition definition() { return new AbilityDefinition(0, 0, 5, AbilityActivationType.INSTANT); }
    @Override public Map<AbilitySlot, AbilityAction> actions() { return ACTIONS; }
    @Override public boolean canUse(AbilityUseContext context) { return false; }
    @Override public AbilityActivationResult activate(AbilityUseContext context) { return AbilityActivationResult.REJECTED; }
    @Override public void onAwaken(AbilityUseContext context) { PowerIntroService.acquired(context.player(), context.abilityId()); }
    @Override public void onRevoked(AbilityUseContext context) { com.jayptucker.heroesevolved.newpower.Casts.forget(context.player()); }
}
