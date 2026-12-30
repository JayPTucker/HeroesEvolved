package com.jayptucker.heroesevolved.ability.types;

import com.jayptucker.heroesevolved.ability.*;
import com.jayptucker.heroesevolved.speed.SpeedMoves;
import com.jayptucker.heroesevolved.speed.SpeedMoves.Move;
import com.jayptucker.heroesevolved.speed.SpeedService;
import java.util.Map;

/**
 * Superspeed: whatever they run past comes with them, and when they stop, it goes on. The action ids are the old ones, so loadouts and
 * the balance table still match. Five moves, each read by how its key was pressed ({@link SpeedMoves}): Accelerate, Blitz, Full Stop
 * (id {@code speed_snatch}), Cyclone, Wind Arms (id {@code speed_lightspeed}).
 */
public final class SuperspeedAbility implements Ability {
    private static AbilityAction action(Move move, int tier, int energy, int cooldown) {
        return SimpleAction.builder(move.key, tier).cost(() -> energy, () -> cooldown)
                .canUse(c -> SpeedMoves.canUse(c, move))
                .activate(c -> SpeedMoves.press(c, move))
                .followUp(c -> SpeedMoves.followUp(c, move))
                .release(c -> SpeedMoves.release(c.player(), move)).build();
    }
    private static final Map<AbilitySlot, AbilityAction> ACTIONS = Map.of(
            AbilitySlot.PRIMARY, action(Move.RUN, 1, 0, 0),
            AbilitySlot.SECONDARY, action(Move.BLITZ, 1, 14, 40),
            AbilitySlot.TERTIARY, action(Move.STOP, 2, 10, 30),
            AbilitySlot.QUATERNARY, action(Move.CYCLONE, 4, 30, 240),
            AbilitySlot.QUINARY, action(Move.ARMS, 3, 12, 60));
    @Override public AbilityDefinition definition() { return new AbilityDefinition(0, 0, 5, AbilityActivationType.TOGGLE); }
    @Override public Map<AbilitySlot, AbilityAction> actions() { return ACTIONS; }
    @Override public boolean canUse(AbilityUseContext c) { return false; }
    @Override public AbilityActivationResult activate(AbilityUseContext c) { return AbilityActivationResult.REJECTED; }
    @Override public void onAwaken(AbilityUseContext c) { com.jayptucker.heroesevolved.intro.PowerIntroService.acquired(c.player(), c.abilityId()); }
    @Override public void onRevoked(AbilityUseContext c) { SpeedService.forget(c.player()); }
}
