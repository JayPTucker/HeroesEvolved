package com.jayptucker.heroesevolved.ability.types;

import com.jayptucker.heroesevolved.ability.*;
import com.jayptucker.heroesevolved.sonic.SonicMoves;
import com.jayptucker.heroesevolved.sonic.SonicMoves.Move;
import com.jayptucker.heroesevolved.sonic.SonicService;
import java.util.Map;

/**
 * Sonic Resonance: one note's a nudge, and where two of them cross, it breaks. The action ids are the old ones, so loadouts and the
 * balance table still match. Five moves, each read by how its key was pressed ({@link SonicMoves}): Canary Cry, Listen (id
 * {@code sonic_vault}), Resonant Note, Wall of Sound, Crescendo.
 */
public final class SonicResonanceAbility implements Ability {
    private static AbilityAction action(Move move, int tier, int energy, int cooldown) {
        return SimpleAction.builder(move.key, tier).cost(() -> energy, () -> cooldown)
                .canUse(c -> SonicMoves.canUse(c, move))
                .activate(c -> SonicMoves.press(c, move))
                .followUp(c -> SonicMoves.followUp(c, move))
                .release(c -> SonicMoves.release(c.player(), move)).build();
    }
    private static final Map<AbilitySlot, AbilityAction> ACTIONS = Map.of(
            AbilitySlot.PRIMARY, action(Move.CRY, 1, 12, 16),
            AbilitySlot.SECONDARY, action(Move.LISTEN, 1, 5, 20),
            AbilitySlot.TERTIARY, action(Move.NOTE, 2, 12, 24),
            AbilitySlot.QUATERNARY, action(Move.WALL, 3, 24, 160),
            AbilitySlot.QUINARY, action(Move.CRESCENDO, 4, 60, 20 * 30));
    @Override public AbilityDefinition definition() { return new AbilityDefinition(0, 0, 5, AbilityActivationType.INSTANT); }
    @Override public Map<AbilitySlot, AbilityAction> actions() { return ACTIONS; }
    @Override public boolean canUse(AbilityUseContext c) { return false; }
    @Override public AbilityActivationResult activate(AbilityUseContext c) { return AbilityActivationResult.REJECTED; }
    @Override public void onAwaken(AbilityUseContext c) { com.jayptucker.heroesevolved.intro.PowerIntroService.acquired(c.player(), c.abilityId()); }
    @Override public void onRevoked(AbilityUseContext c) { SonicService.forget(c.player()); }
}
