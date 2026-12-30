package com.jayptucker.heroesevolved.ability.types;

import com.jayptucker.heroesevolved.ability.Ability;
import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.AbilityActivationResult;
import com.jayptucker.heroesevolved.ability.AbilityActivationType;
import com.jayptucker.heroesevolved.ability.AbilityDefinition;
import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.SimpleAction;
import com.jayptucker.heroesevolved.telepathy.TelepathyMoves;
import com.jayptucker.heroesevolved.telepathy.TelepathyMoves.Move;
import com.jayptucker.heroesevolved.telepathy.TelepathyService;
import com.jayptucker.heroesevolved.telepathy.TelepathySkills;

import java.util.Map;
import java.util.function.IntSupplier;

import static com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON;

/**
 * Telepathy: every mind has one thought in it. Take it out, and put it in somebody else. The action ids are the old ones, so loadouts
 * and the balance table still match: Read Mind, Take (id {@code telepathy_suggestion}), Give (id {@code telepathy_nightmare}), Mind Link
 * and Puppet, each read by how its key was pressed ({@link TelepathyMoves}).
 */
public final class TelepathyAbility implements Ability {
    private static AbilityAction action(Move move, int tier, IntSupplier energy, IntSupplier cooldown) {
        return SimpleAction.builder(move.key, tier).cost(energy, cooldown)
                .canUse(c -> TelepathyMoves.canUse(c, move))
                .activate(c -> TelepathyMoves.press(c, move))
                .followUp(c -> TelepathyMoves.followUp(c, move))
                .release(c -> TelepathyMoves.release(c.player(), move)).build();
    }
    private static final Map<AbilitySlot, AbilityAction> ACTIONS = Map.of(
            AbilitySlot.PRIMARY, action(Move.READ, 1, COMMON.telepathyReadEnergyCost::get, () -> 10),
            AbilitySlot.SECONDARY, action(Move.TAKE, 1, COMMON.telepathySuggestionEnergyCost::get, COMMON.telepathySuggestionCooldownTicks::get),
            AbilitySlot.TERTIARY, action(Move.LINK, 3, COMMON.telepathyLinkEnergyCost::get, () -> 20),
            AbilitySlot.QUATERNARY, action(Move.PUPPET, 4, COMMON.telepathyPuppetEnergyCost::get, COMMON.telepathyPuppetCooldownTicks::get),
            AbilitySlot.QUINARY, action(Move.GIVE, 2, COMMON.telepathyNightmareEnergyCost::get, COMMON.telepathyNightmareCooldownTicks::get));
    @Override public AbilityDefinition definition() { return new AbilityDefinition(0, 0, 5, AbilityActivationType.INSTANT); }
    @Override public Map<AbilitySlot, AbilityAction> actions() { return ACTIONS; }
    @Override public boolean canUse(AbilityUseContext c) { return false; }
    @Override public AbilityActivationResult activate(AbilityUseContext c) { return AbilityActivationResult.REJECTED; }
    @Override public void onAwaken(AbilityUseContext c) { com.jayptucker.heroesevolved.intro.PowerIntroService.acquired(c.player(), c.abilityId()); }
    @Override public void onRevoked(AbilityUseContext c) { TelepathyService.stopAll(c.player()); TelepathySkills.leave(c.player()); }
    @Override public void onOverexerted(AbilityUseContext c) { TelepathyService.overload(c.player()); }
}
