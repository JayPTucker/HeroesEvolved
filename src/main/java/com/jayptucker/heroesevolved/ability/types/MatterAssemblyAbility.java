package com.jayptucker.heroesevolved.ability.types;

import com.jayptucker.heroesevolved.ability.Ability;
import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.AbilityActivationResult;
import com.jayptucker.heroesevolved.ability.AbilityActivationType;
import com.jayptucker.heroesevolved.ability.AbilityDefinition;
import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.SimpleAction;
import com.jayptucker.heroesevolved.assembly.AssemblyMoves;
import com.jayptucker.heroesevolved.assembly.AssemblyMoves.Move;
import com.jayptucker.heroesevolved.assembly.MatterAssemblyService;
import com.jayptucker.heroesevolved.intro.PowerIntroService;

import java.util.Map;

/**
 * Matter Assembly: put two together, and it's a third thing. A piece a key, each read by how it was pressed ({@link AssemblyMoves}). The
 * action ids are the old ones, so loadouts and the balance table still match: Plate (id {@code barricade}), Blade ({@code shard_lance}),
 * Spring ({@code cage}), Wheel ({@code causeway}) and Eye ({@code cathedral}).
 */
public final class MatterAssemblyAbility implements Ability {
    private static AbilityAction action(Move move, int tier, int energy, int cooldown) {
        return SimpleAction.builder(move.key, tier).cost(() -> energy, () -> cooldown)
                .canUse(c -> AssemblyMoves.canUse(c, move))
                .activate(c -> AssemblyMoves.press(c, move))
                .followUp(c -> AssemblyMoves.followUp(c, move))
                .release(c -> AssemblyMoves.release(c.player(), move)).build();
    }
    private static final Map<AbilitySlot, AbilityAction> ACTIONS = Map.of(
            AbilitySlot.PRIMARY, action(Move.PLATE, 1, 12, 20),
            AbilitySlot.SECONDARY, action(Move.BLADE, 1, 12, 20),
            AbilitySlot.TERTIARY, action(Move.SPRING, 2, 16, 40),
            AbilitySlot.QUATERNARY, action(Move.WHEEL, 3, 18, 60),
            AbilitySlot.QUINARY, action(Move.EYE, 4, 20, 80));
    @Override public AbilityDefinition definition() { return new AbilityDefinition(0, 0, 5, AbilityActivationType.INSTANT); }
    @Override public Map<AbilitySlot, AbilityAction> actions() { return ACTIONS; }
    @Override public boolean canUse(AbilityUseContext c) { return false; }
    @Override public AbilityActivationResult activate(AbilityUseContext c) { return AbilityActivationResult.REJECTED; }
    @Override public void onAwaken(AbilityUseContext c) { PowerIntroService.acquired(c.player(), c.abilityId()); }
    @Override public void onRevoked(AbilityUseContext c) { MatterAssemblyService.forget(c.player()); }
}
