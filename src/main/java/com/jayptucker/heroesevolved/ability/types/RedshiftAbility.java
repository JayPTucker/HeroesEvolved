package com.jayptucker.heroesevolved.ability.types;

import com.jayptucker.heroesevolved.ability.*;
import com.jayptucker.heroesevolved.intro.PowerIntroService;
import com.jayptucker.heroesevolved.redshift.RedshiftService;
import com.jayptucker.heroesevolved.redshift.RedshiftService.Move;

import java.util.Map;

/** Redshift: they outrun their own light, and it catches up. Each key is five moves by how it is pressed ({@link RedshiftService}). */
public final class RedshiftAbility implements Ability {
    private static AbilityAction action(Move move, int tier, int energy, int cooldown) {
        return SimpleAction.builder(move.key, tier).cost(() -> energy, () -> cooldown)
                .canUse(c -> RedshiftService.canUse(c, move))
                .activate(c -> RedshiftService.press(c, move))
                .followUp(c -> RedshiftService.followUp(c, move))
                .release(c -> RedshiftService.release(c.player(), move)).build();
    }
    private static final Map<AbilitySlot, AbilityAction> ACTIONS = Map.of(
            AbilitySlot.PRIMARY, action(Move.FLYBY, 1, 8, 14),
            AbilitySlot.SECONDARY, action(Move.ORBIT, 1, 8, 16),
            AbilitySlot.TERTIARY, action(Move.STOP, 2, 10, 20),
            AbilitySlot.QUATERNARY, action(Move.WAKE, 3, 14, 60),
            AbilitySlot.QUINARY, action(Move.BOW, 4, 16, 80));
    @Override public AbilityDefinition definition() { return new AbilityDefinition(0, 0, 5, AbilityActivationType.INSTANT); }
    @Override public Map<AbilitySlot, AbilityAction> actions() { return ACTIONS; }
    @Override public boolean canUse(AbilityUseContext context) { return false; }
    @Override public AbilityActivationResult activate(AbilityUseContext context) { return AbilityActivationResult.REJECTED; }
    @Override public void onAwaken(AbilityUseContext context) { PowerIntroService.acquired(context.player(), context.abilityId()); }
    @Override public void onRevoked(AbilityUseContext context) { com.jayptucker.heroesevolved.newpower.Casts.forget(context.player()); }
}
