package com.jayptucker.heroesevolved.ability.types;

import com.jayptucker.heroesevolved.ability.*;
import com.jayptucker.heroesevolved.cryo.CryoMoves;
import com.jayptucker.heroesevolved.cryo.CryoMoves.Move;
import com.jayptucker.heroesevolved.cryo.CryoService;
import java.util.Map;

/**
 * Cryokinesis: ice keeps the moment. What is frozen stops halfway through what it was doing, and finishes when the ice breaks, the
 * way it has been turned. The action ids are the old ones, so loadouts and the balance table still match. Five moves, each read by
 * how its key was pressed ({@link CryoMoves}): Ice Blast, Crystal Prison, Glacial Sculpt, Glacier Ride, Whiteout.
 */
public final class CryokinesisAbility implements Ability {
    private static AbilityAction action(Move move, int tier, int energy, int cooldown) {
        return SimpleAction.builder(move.key, tier).cost(() -> energy, () -> cooldown)
                .canUse(c -> CryoMoves.canUse(c, move))
                .activate(c -> CryoMoves.press(c, move))
                .followUp(c -> CryoMoves.followUp(c, move))
                .release(c -> CryoMoves.release(c.player(), move)).build();
    }
    private static final Map<AbilitySlot, AbilityAction> ACTIONS = Map.of(
            AbilitySlot.PRIMARY, action(Move.BLAST, 1, 10, 20),
            AbilitySlot.SECONDARY, action(Move.SCULPT, 2, 20, 60),
            AbilitySlot.TERTIARY, action(Move.RIDE, 3, 25, 60),
            AbilitySlot.QUATERNARY, action(Move.PRISON, 1, 6, 8),
            AbilitySlot.QUINARY, action(Move.WHITEOUT, 4, 60, 20 * 30));
    @Override public AbilityDefinition definition() { return new AbilityDefinition(0, 0, 5, AbilityActivationType.INSTANT); }
    @Override public Map<AbilitySlot, AbilityAction> actions() { return ACTIONS; }
    @Override public boolean canUse(AbilityUseContext c) { return false; }
    @Override public AbilityActivationResult activate(AbilityUseContext c) { return AbilityActivationResult.REJECTED; }
    @Override public void onAwaken(AbilityUseContext c) { com.jayptucker.heroesevolved.intro.PowerIntroService.acquired(c.player(), c.abilityId()); }
    @Override public void onRevoked(AbilityUseContext c) { CryoService.stopAll(c.player()); }
}
