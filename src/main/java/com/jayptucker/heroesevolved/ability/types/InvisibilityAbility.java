package com.jayptucker.heroesevolved.ability.types;

import com.jayptucker.heroesevolved.ability.*;
import com.jayptucker.heroesevolved.invisibility.ForceMoves;
import com.jayptucker.heroesevolved.invisibility.ForceMoves.Move;
import com.jayptucker.heroesevolved.invisibility.InvisibilityService;
import java.util.Map;

/**
 * Invisibility: nothing it makes can break until it's been seen, and that goes for whoever makes it. The action ids are the old ones,
 * so loadouts and the balance table still match. Five moves, each read by how its key was pressed ({@link ForceMoves}): Fade, Lens
 * Shield, Force Push, Bubble, Force Nova.
 */
public final class InvisibilityAbility implements Ability {
    private static AbilityAction action(Move move, int tier, int energy, int cooldown) {
        return SimpleAction.builder(move.key, tier).cost(() -> energy, () -> cooldown)
                .canUse(c -> ForceMoves.canUse(c, move))
                .activate(c -> ForceMoves.press(c, move))
                .followUp(c -> ForceMoves.followUp(c, move))
                .release(c -> ForceMoves.release(c.player(), move)).build();
    }
    private static final Map<AbilitySlot, AbilityAction> ACTIONS = Map.of(
            AbilitySlot.PRIMARY, action(Move.FADE, 1, 6, 10),
            AbilitySlot.SECONDARY, action(Move.LENS, 1, 10, 20),
            AbilitySlot.TERTIARY, action(Move.PUSH, 2, 12, 24),
            AbilitySlot.QUATERNARY, action(Move.BUBBLE, 3, 24, 140),
            AbilitySlot.QUINARY, action(Move.NOVA, 4, 60, 20 * 30));
    @Override public AbilityDefinition definition() { return new AbilityDefinition(0, 0, 5, AbilityActivationType.INSTANT); }
    @Override public Map<AbilitySlot, AbilityAction> actions() { return ACTIONS; }
    @Override public boolean canUse(AbilityUseContext c) { return false; }
    @Override public AbilityActivationResult activate(AbilityUseContext c) { return AbilityActivationResult.REJECTED; }
    @Override public void onAwaken(AbilityUseContext c) { com.jayptucker.heroesevolved.intro.PowerIntroService.acquired(c.player(), c.abilityId()); }
    @Override public void onRevoked(AbilityUseContext c) { InvisibilityService.forget(c.player()); }
}
