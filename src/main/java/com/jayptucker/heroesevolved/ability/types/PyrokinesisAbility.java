package com.jayptucker.heroesevolved.ability.types;

import com.jayptucker.heroesevolved.ability.*;
import com.jayptucker.heroesevolved.pyro.PyroMoves;
import com.jayptucker.heroesevolved.pyro.PyroMoves.Move;
import com.jayptucker.heroesevolved.pyro.PyroService;
import com.jayptucker.heroesevolved.intro.PowerIntroService;
import java.util.Map;
import java.util.function.IntSupplier;
import static com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON;

/**
 * Pyrokinesis: fire needs air. Breathe in and a burning foe goes dark; breathe out and it bursts, and the burst drags in the air
 * round it ({@link com.jayptucker.heroesevolved.pyro.Embers}). Each key is six moves by how it is pressed ({@link PyroMoves}):
 * Cinder Spear, Dragon's Breath, Firestorm, Flame Flight, Sunfall. Sneaking always breathes in.
 *
 * <p>Passives: fire can't hurt them (lava from tier 3), and cold hurts more. Rain halves their fire; water puts it out.
 */
public final class PyrokinesisAbility implements Ability {
    private static AbilityAction action(Move move, int tier, IntSupplier energy, IntSupplier cooldown) {
        return SimpleAction.builder(move.key, tier).cost(energy, cooldown)
                .canUse(c -> PyroMoves.canUse(c, move))
                .activate(c -> PyroMoves.press(c, move))
                .followUp(c -> PyroMoves.followUp(c, move))
                .release(c -> PyroMoves.release(c.player(), move)).build();
    }
    private static final Map<AbilitySlot, AbilityAction> ACTIONS = Map.of(
            AbilitySlot.PRIMARY, action(Move.SPEAR, 1, COMMON.pyroFlareEnergyCost::get, COMMON.pyroFlareCooldownTicks::get),
            AbilitySlot.SECONDARY, action(Move.BREATH, 1, COMMON.pyroPalmEnergyCost::get, COMMON.pyroPalmCooldownTicks::get),
            AbilitySlot.TERTIARY, action(Move.STORM, 2, COMMON.pyroRingEnergyCost::get, COMMON.pyroRingCooldownTicks::get),
            AbilitySlot.QUATERNARY, action(Move.FLIGHT, 3, COMMON.pyroBackdraftEnergyCost::get, COMMON.pyroBackdraftCooldownTicks::get),
            AbilitySlot.QUINARY, action(Move.SUN, 4, COMMON.pyroInfernoEnergyCost::get, COMMON.pyroInfernoCooldownTicks::get));
    @Override public AbilityDefinition definition() { return new AbilityDefinition(0, 0, 5, AbilityActivationType.INSTANT); }
    @Override public Map<AbilitySlot, AbilityAction> actions() { return ACTIONS; }
    @Override public boolean canUse(AbilityUseContext context) { return false; }
    @Override public AbilityActivationResult activate(AbilityUseContext context) { return AbilityActivationResult.REJECTED; }
    @Override public void onAwaken(AbilityUseContext context) { PowerIntroService.acquired(context.player(), context.abilityId()); }
    @Override public void onRevoked(AbilityUseContext context) { PyroService.forget(context.player()); }
    @Override public void onOverexerted(AbilityUseContext context) { PyroService.overheat(context.player()); }
}
