package com.jayptucker.heroesevolved.ability.types;

import com.jayptucker.heroesevolved.ability.*;
import com.jayptucker.heroesevolved.phasing.DensityService;
import com.jayptucker.heroesevolved.phasing.GeoMoves;
import com.jayptucker.heroesevolved.phasing.GeoMoves.Move;
import java.util.Map;

/**
 * Geokinesis (the registry id stays {@code phasing} so saved worlds keep the power, and the action ids stay so loadouts and the
 * balance table still match). Every stone that goes up leaves a hole its own shape, and the hole is theirs too. Five moves, each read
 * by how its key was pressed ({@link GeoMoves}): Earth Stamp, Rock Strike, Pillar, Earth Shackle, Rising Mountain.
 */
public final class PhasingAbility implements Ability {
    private static AbilityAction action(Move move, int tier, int energy, int cooldown) {
        return SimpleAction.builder(move.key, tier).cost(() -> energy, () -> cooldown)
                .canUse(c -> GeoMoves.canUse(c, move))
                .activate(c -> GeoMoves.press(c, move))
                .followUp(c -> GeoMoves.followUp(c, move))
                .release(c -> GeoMoves.release(c.player(), move)).build();
    }
    private static final Map<AbilitySlot, AbilityAction> ACTIONS = Map.of(
            AbilitySlot.PRIMARY, action(Move.STAMP, 1, 10, 30),
            AbilitySlot.SECONDARY, action(Move.ROCK, 1, 16, 40),
            AbilitySlot.TERTIARY, action(Move.SHACKLE, 3, 24, 160),
            AbilitySlot.QUATERNARY, action(Move.PILLAR, 2, 20, 60),
            AbilitySlot.QUINARY, action(Move.MOUNTAIN, 4, 60, 20 * 30));
    @Override public AbilityDefinition definition() { return new AbilityDefinition(0, 0, 5, AbilityActivationType.INSTANT); }
    @Override public Map<AbilitySlot, AbilityAction> actions() { return ACTIONS; }
    @Override public boolean canUse(AbilityUseContext c) { return false; }
    @Override public AbilityActivationResult activate(AbilityUseContext c) { return AbilityActivationResult.REJECTED; }
    @Override public void onAwaken(AbilityUseContext c) { com.jayptucker.heroesevolved.intro.PowerIntroService.acquired(c.player(), c.abilityId()); }
    @Override public void onRevoked(AbilityUseContext c) { DensityService.forget(c.player()); }
}
