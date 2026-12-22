package com.jayptucker.heroesevolved.ability.types;

import com.jayptucker.heroesevolved.ability.*;
import com.jayptucker.heroesevolved.intro.PowerIntroService;
import com.jayptucker.heroesevolved.sunborn.SunbornService;
import com.jayptucker.heroesevolved.sunborn.SunbornService.Move;

import java.util.Map;

/** Sunborn: stored sunlight, given back as light. Each key is five moves by how it is pressed ({@link SunbornService}). */
public final class SunbornAbility implements Ability {
    private static AbilityAction action(Move move, int tier, int energy, int cooldown) {
        return SimpleAction.builder(move.key, tier).cost(() -> energy, () -> cooldown)
                .canUse(c -> SunbornService.canUse(c, move))
                .activate(c -> SunbornService.press(c, move))
                .followUp(c -> SunbornService.followUp(c, move))
                .release(c -> SunbornService.release(c.player(), move)).build();
    }
    private static final Map<AbilitySlot, AbilityAction> ACTIONS = Map.of(
            AbilitySlot.PRIMARY, action(Move.SUNSHOT, 1, 6, 9),
            AbilitySlot.SECONDARY, action(Move.GLASS, 1, 8, 26),
            AbilitySlot.TERTIARY, action(Move.FLASH, 2, 12, 100),
            AbilitySlot.QUATERNARY, action(Move.SUNSPOT, 3, 16, 90),
            AbilitySlot.QUINARY, action(Move.PRISM, 4, 12, 80));
    @Override public AbilityDefinition definition() { return new AbilityDefinition(0, 0, 5, AbilityActivationType.INSTANT); }
    @Override public Map<AbilitySlot, AbilityAction> actions() { return ACTIONS; }
    @Override public boolean canUse(AbilityUseContext context) { return false; }
    @Override public AbilityActivationResult activate(AbilityUseContext context) { return AbilityActivationResult.REJECTED; }
    @Override public void onAwaken(AbilityUseContext context) { PowerIntroService.acquired(context.player(), context.abilityId()); }
    @Override public void onRevoked(AbilityUseContext context) { com.jayptucker.heroesevolved.newpower.Casts.forget(context.player()); }
}
