package com.jayptucker.heroesevolved.ability.types;

import com.jayptucker.heroesevolved.ability.*;
import com.jayptucker.heroesevolved.heavyweight.HeavyweightService;
import com.jayptucker.heroesevolved.heavyweight.HeavyweightService.Move;
import com.jayptucker.heroesevolved.intro.PowerIntroService;

import java.util.Map;

/** Heavyweight: what you lift, you weigh. Each key is five moves by how it is pressed ({@link HeavyweightService}). */
public final class HeavyweightAbility implements Ability {
    private static AbilityAction action(Move move, int tier, int energy, int cooldown) {
        return SimpleAction.builder(move.key, tier).cost(() -> energy, () -> cooldown)
                .canUse(c -> HeavyweightService.canUse(c, move))
                .activate(c -> HeavyweightService.press(c, move))
                .followUp(c -> HeavyweightService.followUp(c, move))
                .release(c -> HeavyweightService.release(c.player(), move)).build();
    }
    private static final Map<AbilitySlot, AbilityAction> ACTIONS = Map.of(
            AbilitySlot.PRIMARY, action(Move.HOLD, 1, 8, 14),
            AbilitySlot.SECONDARY, action(Move.HURL, 1, 10, 12),
            AbilitySlot.TERTIARY, action(Move.DOWN, 2, 12, 50),
            AbilitySlot.QUATERNARY, action(Move.BARGE, 3, 12, 60),
            AbilitySlot.QUINARY, action(Move.GOT, 4, 10, 40));
    @Override public AbilityDefinition definition() { return new AbilityDefinition(0, 0, 5, AbilityActivationType.INSTANT); }
    @Override public Map<AbilitySlot, AbilityAction> actions() { return ACTIONS; }
    @Override public boolean canUse(AbilityUseContext context) { return false; }
    @Override public AbilityActivationResult activate(AbilityUseContext context) { return AbilityActivationResult.REJECTED; }
    @Override public void onAwaken(AbilityUseContext context) { PowerIntroService.acquired(context.player(), context.abilityId()); }
    @Override public void onRevoked(AbilityUseContext context) { com.jayptucker.heroesevolved.newpower.Casts.forget(context.player()); }
}
