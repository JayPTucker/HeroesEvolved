package com.jayptucker.heroesevolved.ability.types;

import com.jayptucker.heroesevolved.ability.Ability;
import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.AbilityActivationResult;
import com.jayptucker.heroesevolved.ability.AbilityActivationType;
import com.jayptucker.heroesevolved.ability.AbilityDefinition;
import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.SimpleAction;
import com.jayptucker.heroesevolved.intro.PowerIntroService;
import com.jayptucker.heroesevolved.telekinesis.KineticMoves;
import com.jayptucker.heroesevolved.telekinesis.KineticMoves.Move;
import com.jayptucker.heroesevolved.telekinesis.TelekinesisService;

import java.util.Map;
import java.util.function.IntSupplier;

import static com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON;

/**
 * Telekinesis: two more hands, and they can use whatever they hold. The action ids are the old ones, so loadouts and the balance table
 * still match: Grip, Shove (id {@code telekinesis_push}), Clap (id {@code telekinesis_disarm}), Catch (id {@code telekinesis_bullet_stop})
 * and Juggle (id {@code telekinesis_storm}), each read by how its key was pressed ({@link KineticMoves}).
 */
public final class TelekinesisAbility implements Ability {
    private static AbilityAction action(Move move, int tier, IntSupplier energy, IntSupplier cooldown) {
        return SimpleAction.builder(move.key, tier).cost(energy, cooldown)
                .canUse(c -> KineticMoves.canUse(c, move))
                .activate(c -> KineticMoves.press(c, move))
                .followUp(c -> KineticMoves.followUp(c, move))
                .release(c -> KineticMoves.release(c.player(), move)).build();
    }
    private static final Map<AbilitySlot, AbilityAction> ACTIONS = Map.of(
            AbilitySlot.PRIMARY, action(Move.GRIP, 1, COMMON.telekinesisGripEnergyCost::get, COMMON.telekinesisGripCooldownTicks::get),
            AbilitySlot.SECONDARY, action(Move.SHOVE, 1, COMMON.telekinesisPushEnergyCost::get, COMMON.telekinesisPushCooldownTicks::get),
            AbilitySlot.TERTIARY, action(Move.CLAP, 2, COMMON.telekinesisDisarmEnergyCost::get, COMMON.telekinesisDisarmCooldownTicks::get),
            AbilitySlot.QUATERNARY, action(Move.CATCH, 3, COMMON.telekinesisBulletStopEnergyCost::get, COMMON.telekinesisBulletStopCooldownTicks::get),
            AbilitySlot.QUINARY, action(Move.JUGGLE, 4, COMMON.telekinesisStormEnergyCost::get, COMMON.telekinesisStormCooldownTicks::get));

    @Override public AbilityDefinition definition() { return new AbilityDefinition(0, 0, 5, AbilityActivationType.INSTANT); }
    @Override public Map<AbilitySlot, AbilityAction> actions() { return ACTIONS; }
    @Override public boolean canUse(AbilityUseContext c) { return false; }
    @Override public AbilityActivationResult activate(AbilityUseContext c) { return AbilityActivationResult.REJECTED; }
    @Override public void onAwaken(AbilityUseContext c) { PowerIntroService.acquired(c.player(), c.abilityId()); }
    @Override public void onRevoked(AbilityUseContext c) { TelekinesisService.stopAll(c.player()); }
}
