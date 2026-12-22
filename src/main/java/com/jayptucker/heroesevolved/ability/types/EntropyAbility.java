package com.jayptucker.heroesevolved.ability.types;

import com.jayptucker.heroesevolved.ability.*;
import com.jayptucker.heroesevolved.entropy.EntropyService;
import com.jayptucker.heroesevolved.entropy.EntropyService.Move;
import com.jayptucker.heroesevolved.intro.PowerIntroService;

import java.util.Map;

/** Entropy: everything it touches gets old, and goes on getting old. Each key is six moves by how it is pressed ({@link EntropyService}). */
public final class EntropyAbility implements Ability {
    private static AbilityAction action(Move move, int tier, int energy, int cooldown) {
        return SimpleAction.builder(move.key, tier).cost(() -> energy, () -> cooldown)
                .canUse(c -> EntropyService.canUse(c, move))
                .activate(c -> EntropyService.press(c, move))
                .followUp(c -> EntropyService.followUp(c, move))
                .release(c -> EntropyService.release(c.player(), move)).build();
    }
    private static final Map<AbilitySlot, AbilityAction> ACTIONS = Map.of(
            AbilitySlot.PRIMARY, action(Move.PRINT, 1, 7, 12),
            AbilitySlot.SECONDARY, action(Move.HAND, 1, 6, 24),
            AbilitySlot.TERTIARY, action(Move.GIVE, 2, 10, 26),
            AbilitySlot.QUATERNARY, action(Move.PASS, 3, 14, 60),
            AbilitySlot.QUINARY, action(Move.GROUND, 4, 18, 100));
    @Override public AbilityDefinition definition() { return new AbilityDefinition(0, 0, 5, AbilityActivationType.INSTANT); }
    @Override public Map<AbilitySlot, AbilityAction> actions() { return ACTIONS; }
    @Override public boolean canUse(AbilityUseContext context) { return false; }
    @Override public AbilityActivationResult activate(AbilityUseContext context) { return AbilityActivationResult.REJECTED; }
    @Override public void onAwaken(AbilityUseContext context) { PowerIntroService.acquired(context.player(), context.abilityId()); }
    @Override public void onRevoked(AbilityUseContext context) { com.jayptucker.heroesevolved.newpower.Casts.forget(context.player()); }
}
