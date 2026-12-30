package com.jayptucker.heroesevolved.ability.types;

import com.jayptucker.heroesevolved.ability.*;
import com.jayptucker.heroesevolved.intro.PowerIntroService;
import com.jayptucker.heroesevolved.shapeshift.ShapeMoves;
import com.jayptucker.heroesevolved.shapeshift.ShapeMoves.Move;
import com.jayptucker.heroesevolved.shapeshift.ShapeshiftInstinct;
import com.jayptucker.heroesevolved.shapeshift.ShapeshiftService;
import java.util.Map;

/**
 * Shapeshifting: you never have to change all of you. The action ids are the old ones, so loadouts and the balance table still match.
 * Morph is the whole of you; Arm, Legs, Hide and Head are a part each, from any creature you've met, and each is read by how its key was
 * pressed ({@link ShapeMoves}).
 */
public final class ShapeshiftingAbility implements Ability {
    private static AbilityAction action(Move move, int tier, java.util.function.BiFunction<AbilityUseContext, Integer, AbilityAction.Recovery> recovery) {
        SimpleAction.Builder b = SimpleAction.builder(move.key, tier).cost(() -> move.energy, () -> move.cooldown)
                .canUse(c -> ShapeMoves.canUse(c, move))
                .activate(c -> ShapeMoves.press(c, move))
                .followUp(c -> ShapeMoves.followUp(c, move))
                .release(c -> ShapeMoves.release(c.player(), move));
        return (recovery == null ? b : b.recovery(recovery)).build();
    }
    private static final Map<AbilitySlot, AbilityAction> ACTIONS = Map.of(
            AbilitySlot.PRIMARY, action(Move.MORPH, 1, (c, ticks) -> ShapeshiftService.recovery(c.player(), ticks)),
            // In a whole creature's shape a tap is its own attack, which keeps a wait of its own.
            AbilitySlot.SECONDARY, action(Move.ARM, 1, (c, ticks) -> ShapeshiftInstinct.recovery(c.player(), ticks)),
            AbilitySlot.TERTIARY, action(Move.LEGS, 2, null),
            AbilitySlot.QUATERNARY, action(Move.HIDE, 3, null),
            AbilitySlot.QUINARY, action(Move.HEAD, 4, null));

    @Override public AbilityDefinition definition() { return new AbilityDefinition(0, 0, 5, AbilityActivationType.INSTANT); }
    @Override public Map<AbilitySlot, AbilityAction> actions() { return ACTIONS; }
    @Override public boolean canUse(AbilityUseContext context) { return false; }
    @Override public AbilityActivationResult activate(AbilityUseContext context) { return AbilityActivationResult.REJECTED; }
    @Override public void onAwaken(AbilityUseContext c) { PowerIntroService.acquired(c.player(), c.abilityId()); }
    @Override public void onRevoked(AbilityUseContext c) { ShapeshiftService.forget(c.player()); }
}
