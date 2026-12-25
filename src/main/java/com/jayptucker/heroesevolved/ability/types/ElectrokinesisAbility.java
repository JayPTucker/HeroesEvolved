package com.jayptucker.heroesevolved.ability.types;

import com.jayptucker.heroesevolved.ability.*;
import com.jayptucker.heroesevolved.electro.ElectroMoves;
import com.jayptucker.heroesevolved.electro.ElectroMoves.Move;
import com.jayptucker.heroesevolved.electro.ElectroService;
import com.jayptucker.heroesevolved.intro.PowerIntroService;

import java.util.Map;
import java.util.function.IntSupplier;

import static com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON;

/**
 * Electrokinesis: it always takes the shortest way through you. Strikes join foes on one line, and closing the circuit hits
 * everyone on it at once ({@link com.jayptucker.heroesevolved.electro.Circuit}). Each key is six moves by how it is pressed
 * ({@link ElectroMoves}): Chain Lightning, Ball Lightning, Dead Short, Ride the Lightning, Thunderstrike.
 */
public final class ElectrokinesisAbility implements Ability {
    private static AbilityAction action(Move move, int tier, IntSupplier energy, IntSupplier cooldown) {
        return SimpleAction.builder(move.key, tier).cost(energy, cooldown)
                .canUse(c -> ElectroMoves.canUse(c, move))
                .activate(c -> ElectroMoves.press(c, move))
                .followUp(c -> ElectroMoves.followUp(c, move))
                .release(c -> ElectroMoves.release(c.player(), move)).build();
    }
    private static final Map<AbilitySlot, AbilityAction> ACTIONS = Map.of(
            AbilitySlot.PRIMARY, action(Move.CHAIN, 1, COMMON.electroChainEnergyCost::get, COMMON.electroChainCooldownTicks::get),
            AbilitySlot.SECONDARY, action(Move.BALL, 1, COMMON.electroBallEnergyCost::get, COMMON.electroBallCooldownTicks::get),
            AbilitySlot.TERTIARY, action(Move.SHORT, 2, COMMON.electroStormEnergyCost::get, COMMON.electroStormCooldownTicks::get),
            AbilitySlot.QUATERNARY, action(Move.RIDE, 3, COMMON.electroRideEnergyCost::get, COMMON.electroRideCooldownTicks::get),
            AbilitySlot.QUINARY, action(Move.STRIKE, 4, COMMON.electroThunderstrikeEnergyCost::get, COMMON.electroThunderstrikeCooldownTicks::get));
    @Override public AbilityDefinition definition() { return new AbilityDefinition(0, 0, 5, AbilityActivationType.INSTANT); }
    @Override public Map<AbilitySlot, AbilityAction> actions() { return ACTIONS; }
    @Override public boolean canUse(AbilityUseContext context) { return false; }
    @Override public AbilityActivationResult activate(AbilityUseContext context) { return AbilityActivationResult.REJECTED; }
    @Override public void onAwaken(AbilityUseContext context) { PowerIntroService.acquired(context.player(), context.abilityId()); }
    @Override public void onRevoked(AbilityUseContext context) {
        com.jayptucker.heroesevolved.newpower.Casts.forget(context.player());
        ElectroMoves.forget(context.player());
    }
    @Override public void onOverexerted(AbilityUseContext context) { ElectroService.uncontrolledDischarge(context.player()); }
}
