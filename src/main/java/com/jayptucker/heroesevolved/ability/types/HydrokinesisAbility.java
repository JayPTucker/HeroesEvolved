package com.jayptucker.heroesevolved.ability.types;

import com.jayptucker.heroesevolved.ability.*;
import com.jayptucker.heroesevolved.hydro.HydroMoves;
import com.jayptucker.heroesevolved.hydro.HydroMoves.Move;
import com.jayptucker.heroesevolved.hydro.HydroService;
import com.jayptucker.heroesevolved.intro.PowerIntroService;
import java.util.Map;
import java.util.function.IntSupplier;
import static com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON;

/**
 * Hydrokinesis: one body of water, and it is always somewhere ({@link com.jayptucker.heroesevolved.hydro.Waters}). Every move starts
 * where it is and leaves it where it ends; called home, it comes through everyone in between. Each key is six moves by how it is
 * pressed ({@link HydroMoves}): Water Whip, Call the Tide, Crashing Wave, Octopus Form, Maelstrom.
 */
public final class HydrokinesisAbility implements Ability {
    private static AbilityAction action(Move move, int tier, IntSupplier energy, IntSupplier cooldown) {
        return SimpleAction.builder(move.key, tier).cost(energy, cooldown)
                .canUse(c -> HydroMoves.canUse(c, move))
                .activate(c -> HydroMoves.press(c, move))
                .followUp(c -> HydroMoves.followUp(c, move))
                .release(c -> HydroMoves.release(c.player(), move)).build();
    }
    private static final Map<AbilitySlot, AbilityAction> ACTIONS = Map.of(
            AbilitySlot.PRIMARY, action(Move.WHIP, 1, COMMON.hydroWhipEnergyCost::get, COMMON.hydroWhipCooldownTicks::get),
            AbilitySlot.SECONDARY, action(Move.CALL, 1, COMMON.hydroRiderEnergyCost::get, COMMON.hydroRiderCooldownTicks::get),
            AbilitySlot.TERTIARY, action(Move.WAVE, 2, COMMON.hydroWaveEnergyCost::get, COMMON.hydroWaveCooldownTicks::get),
            AbilitySlot.QUATERNARY, action(Move.OCTOPUS, 3, COMMON.hydroOctopusEnergyCost::get, COMMON.hydroOctopusCooldownTicks::get),
            AbilitySlot.QUINARY, action(Move.WHIRL, 4, COMMON.hydroMaelstromEnergyCost::get, COMMON.hydroMaelstromCooldownTicks::get));
    @Override public AbilityDefinition definition() { return new AbilityDefinition(0, 0, 5, AbilityActivationType.INSTANT); }
    @Override public Map<AbilitySlot, AbilityAction> actions() { return ACTIONS; }
    @Override public boolean canUse(AbilityUseContext context) { return false; }
    @Override public AbilityActivationResult activate(AbilityUseContext context) { return AbilityActivationResult.REJECTED; }
    @Override public void onAwaken(AbilityUseContext context) { PowerIntroService.acquired(context.player(), context.abilityId()); }
    @Override public void onRevoked(AbilityUseContext context) { HydroService.forget(context.player()); }
}
