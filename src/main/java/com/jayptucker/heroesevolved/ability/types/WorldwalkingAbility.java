package com.jayptucker.heroesevolved.ability.types;

import com.jayptucker.heroesevolved.ability.*;
import com.jayptucker.heroesevolved.intro.PowerIntroService;
import com.jayptucker.heroesevolved.worldwalking.WorldwalkingService;
import com.jayptucker.heroesevolved.worldwalking.WorldwalkingService.Move;

import java.util.Map;

/** Worldwalking: the shards of Hiro's sword, and the old world behind every cut. Each key is five moves by how it is pressed ({@link WorldwalkingService}). */
public final class WorldwalkingAbility implements Ability {
    private static AbilityAction action(Move move, int tier, int energy, int cooldown) {
        return SimpleAction.builder(move.key, tier).cost(() -> energy, () -> cooldown)
                .canUse(c -> WorldwalkingService.canUse(c, move))
                .activate(c -> WorldwalkingService.press(c, move))
                .followUp(c -> WorldwalkingService.followUp(c, move))
                .release(c -> WorldwalkingService.release(c.player(), move)).build();
    }
    private static final Map<AbilitySlot, AbilityAction> ACTIONS = Map.of(
            AbilitySlot.PRIMARY, action(Move.CUT, 1, 9, 12),
            AbilitySlot.SECONDARY, action(Move.STEP, 1, 8, 16),
            AbilitySlot.TERTIARY, action(Move.SHEATHE, 2, 10, 24),
            AbilitySlot.QUATERNARY, action(Move.EXILE, 3, 16, 70),
            AbilitySlot.QUINARY, action(Move.GROUND, 4, 16, 90));
    @Override public AbilityDefinition definition() { return new AbilityDefinition(0, 0, 5, AbilityActivationType.INSTANT); }
    @Override public Map<AbilitySlot, AbilityAction> actions() { return ACTIONS; }
    @Override public boolean canUse(AbilityUseContext context) { return false; }
    @Override public AbilityActivationResult activate(AbilityUseContext context) { return AbilityActivationResult.REJECTED; }
    @Override public void onAwaken(AbilityUseContext context) { PowerIntroService.acquired(context.player(), context.abilityId()); }
    @Override public void onRevoked(AbilityUseContext context) { com.jayptucker.heroesevolved.newpower.Casts.forget(context.player()); }
}
