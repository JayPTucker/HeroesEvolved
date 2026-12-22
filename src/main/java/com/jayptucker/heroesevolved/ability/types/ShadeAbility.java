package com.jayptucker.heroesevolved.ability.types;

import com.jayptucker.heroesevolved.ability.*;
import com.jayptucker.heroesevolved.intro.PowerIntroService;
import com.jayptucker.heroesevolved.shade.ShadeService;
import com.jayptucker.heroesevolved.shade.ShadeService.Move;

import java.util.Map;

/** Shade: what your shadow touches, you touch. Each key is six moves by how it is pressed ({@link ShadeService}). */
public final class ShadeAbility implements Ability {
    private static AbilityAction action(Move move, int tier, int energy, int cooldown) {
        return SimpleAction.builder(move.key, tier).cost(() -> energy, () -> cooldown)
                .canUse(c -> ShadeService.canUse(c, move))
                .activate(c -> ShadeService.press(c, move))
                .followUp(c -> ShadeService.followUp(c, move))
                .release(c -> ShadeService.release(c.player(), move)).build();
    }
    private static final Map<AbilitySlot, AbilityAction> ACTIONS = Map.of(
            AbilitySlot.PRIMARY, action(Move.UNDERHAND, 1, 10, 14),
            AbilitySlot.SECONDARY, action(Move.GO_UNDER, 1, 9, 24),
            AbilitySlot.TERTIARY, action(Move.STAY_PUT, 2, 12, 50),
            AbilitySlot.QUATERNARY, action(Move.LIGHTS_OUT, 3, 12, 40),
            AbilitySlot.QUINARY, action(Move.HAND_SHADOWS, 4, 18, 60));
    @Override public AbilityDefinition definition() { return new AbilityDefinition(0, 0, 5, AbilityActivationType.INSTANT); }
    @Override public Map<AbilitySlot, AbilityAction> actions() { return ACTIONS; }
    @Override public boolean canUse(AbilityUseContext context) { return false; }
    @Override public AbilityActivationResult activate(AbilityUseContext context) { return AbilityActivationResult.REJECTED; }
    @Override public void onAwaken(AbilityUseContext context) { PowerIntroService.acquired(context.player(), context.abilityId()); }
    @Override public void onRevoked(AbilityUseContext context) { ShadeService.lost(context.player()); com.jayptucker.heroesevolved.newpower.Casts.forget(context.player()); }
}
