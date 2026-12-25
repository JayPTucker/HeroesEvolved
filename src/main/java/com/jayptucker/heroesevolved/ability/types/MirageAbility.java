package com.jayptucker.heroesevolved.ability.types;

import com.jayptucker.heroesevolved.ability.*;
import com.jayptucker.heroesevolved.intro.PowerIntroService;
import com.jayptucker.heroesevolved.mirage.MirageService;
import com.jayptucker.heroesevolved.mirage.MirageService.Move;

import java.util.Map;

/** Mirage: it's only real if they believe it. Each key is six moves by how it is pressed ({@link MirageService}). */
public final class MirageAbility implements Ability {
    private static AbilityAction action(Move move, int tier, int energy, int cooldown) {
        return SimpleAction.builder(move.key, tier).cost(() -> energy, () -> cooldown)
                .canUse(c -> MirageService.canUse(c, move))
                .activate(c -> MirageService.press(c, move))
                .followUp(c -> MirageService.followUp(c, move))
                .release(c -> MirageService.release(c.player(), move)).build();
    }
    private static final Map<AbilitySlot, AbilityAction> ACTIONS = Map.of(
            AbilitySlot.PRIMARY, action(Move.CRY_WOLF, 1, 9, 16),
            AbilitySlot.SECONDARY, action(Move.COME_TRUE, 1, 6, 16),
            AbilitySlot.TERTIARY, action(Move.FALSE_FRONT, 2, 12, 40),
            AbilitySlot.QUATERNARY, action(Move.TURNCOAT, 3, 12, 40),
            AbilitySlot.QUINARY, action(Move.TALL_TALE, 4, 18, 60));
    @Override public AbilityDefinition definition() { return new AbilityDefinition(0, 0, 5, AbilityActivationType.INSTANT); }
    @Override public Map<AbilitySlot, AbilityAction> actions() { return ACTIONS; }
    @Override public boolean canUse(AbilityUseContext context) { return false; }
    @Override public AbilityActivationResult activate(AbilityUseContext context) { return AbilityActivationResult.REJECTED; }
    @Override public void onAwaken(AbilityUseContext context) { PowerIntroService.acquired(context.player(), context.abilityId()); }
    @Override public void onRevoked(AbilityUseContext context) { MirageService.lost(context.player()); com.jayptucker.heroesevolved.newpower.Casts.forget(context.player()); }
}
