package com.jayptucker.heroesevolved.ability.types;

import com.jayptucker.heroesevolved.ability.*;
import com.jayptucker.heroesevolved.intro.PowerIntroService;
import com.jayptucker.heroesevolved.vibe.Guards;
import com.jayptucker.heroesevolved.vibe.VibeBreaches;
import com.jayptucker.heroesevolved.vibe.VibeMoves;
import com.jayptucker.heroesevolved.vibe.VibeMoves.Move;
import com.jayptucker.heroesevolved.vibe.VibeService;

import java.util.Map;

/** Cisco Ramon's dimensional vibrations, from The Flash. How each key is pressed picks the move ({@link VibeMoves}). */
public final class VibeAbility implements Ability {
    private static final AbilityDefinition DEFINITION = new AbilityDefinition(0, 0, 5, AbilityActivationType.INSTANT);

    private static SimpleAction.Builder action(Move move, int tier, int energy, int cooldown) {
        return SimpleAction.builder(move.key, tier).cost(() -> energy, () -> cooldown)
                .canUse(c -> VibeMoves.canUse(c, move))
                .activate(c -> VibeMoves.press(c, move))
                .followUp(c -> VibeMoves.followUp(c, move))
                .release(c -> VibeMoves.release(c, move));
    }
    private static final Map<AbilitySlot, AbilityAction> ACTIONS = Map.of(
            AbilitySlot.PRIMARY, action(Move.BLAST, 1, 4, 10).build(),
            // A farther door costs a little more.
            AbilitySlot.SECONDARY, action(Move.BREACH, 1, 20, 130).travel(VibeBreaches::travelCost).build(),
            AbilitySlot.TERTIARY, action(Move.READ, 2, 12, 100).build(),
            // Shift with one up leaves it standing where it is, free.
            AbilitySlot.QUATERNARY, action(Move.GUARD, 3, 21, 170).deactivate(c -> Guards.plant(c.player())).build(),
            // Rift Fall (the id is Frequency Lock's, so loadouts and the balance table carry over).
            AbilitySlot.QUINARY, action(Move.FALL, 4, 42, 340).build());

    @Override public AbilityDefinition definition() { return DEFINITION; }
    @Override public Map<AbilitySlot, AbilityAction> actions() { return ACTIONS; }
    @Override public boolean canUse(AbilityUseContext context) { return false; }
    @Override public AbilityActivationResult activate(AbilityUseContext context) { return AbilityActivationResult.REJECTED; }

    @Override public void onAwaken(AbilityUseContext c) { PowerIntroService.acquired(c.player(), c.abilityId()); }
    @Override public void onRevoked(AbilityUseContext c) { VibeService.forget(c.player()); }
}
