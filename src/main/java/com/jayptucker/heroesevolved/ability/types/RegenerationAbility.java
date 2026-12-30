package com.jayptucker.heroesevolved.ability.types;

import com.jayptucker.heroesevolved.ability.Ability;
import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.AbilityActivationResult;
import com.jayptucker.heroesevolved.ability.AbilityActivationType;
import com.jayptucker.heroesevolved.ability.AbilityDefinition;
import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.SimpleAction;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.combat.PlayerCombatData;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.regeneration.RegenMoves;
import com.jayptucker.heroesevolved.regeneration.RegenMoves.Move;
import com.jayptucker.heroesevolved.regeneration.RegenerationService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import java.util.Map;

/**
 * Regeneration: what breaks them grows back ready for it. The action ids are the old ones, so loadouts and the balance table still match.
 * Five moves, each read by how its key was pressed ({@link RegenMoves}): Rapid Mending, Blood Gift, Indestructible, Blood Bond, Second
 * Life. And always, with nothing pressed: they mend when they're left alone, flush poison, fall for half, and can't be killed.
 */
public final class RegenerationAbility implements Ability {
    private static AbilityAction action(Move move, int tier, int energy, int cooldown) {
        return SimpleAction.builder(move.key, tier).cost(() -> energy, () -> cooldown)
                .canUse(c -> RegenMoves.canUse(c, move))
                .activate(c -> RegenMoves.press(c, move))
                .followUp(c -> RegenMoves.followUp(c, move))
                .release(c -> RegenMoves.release(c.player(), move)).build();
    }
    private static final Map<AbilitySlot, AbilityAction> ACTIONS = Map.of(
            AbilitySlot.PRIMARY, action(Move.MEND, 1, 14, 100),
            AbilitySlot.SECONDARY, action(Move.GIFT, 1, 12, 80),
            AbilitySlot.TERTIARY, action(Move.STRIKE, 2, 14, 30),
            AbilitySlot.QUATERNARY, action(Move.BOND, 3, 22, 200),
            AbilitySlot.QUINARY, action(Move.LIFE, 4, 46, 20 * 40));

    @Override public AbilityDefinition definition() { return new AbilityDefinition(0, 0, 5, AbilityActivationType.PASSIVE); }
    @Override public Map<AbilitySlot, AbilityAction> actions() { return ACTIONS; }
    /** Whether they'd mend by themselves now: hurt, left alone for a while, and with the stamina for it. */
    @Override public boolean canUse(AbilityUseContext c) {
        if (c.player().getHealth() >= c.player().getMaxHealth()) return false;
        PlayerCombatData combat = c.player().getData(ModDataAttachments.PLAYER_COMBAT.get());
        return !combat.wasDamagedWithin(c.gameTime(), HeroesEvolvedConfig.COMMON.regenerationDamageDelayTicks.get())
                && PlayerEnergyService.getEnergy(c.player()) >= HeroesEvolvedConfig.COMMON.regenerationEnergyCost.get();
    }
    @Override public AbilityActivationResult activate(AbilityUseContext c) { return AbilityActivationResult.REJECTED; }
    @Override public void onAwaken(AbilityUseContext c) { com.jayptucker.heroesevolved.intro.PowerIntroService.acquired(c.player(), c.abilityId()); }
    @Override public void onRevoked(AbilityUseContext c) { RegenerationService.forget(c.player()); }

    @Override public void tick(AbilityUseContext c) {
        if (c.gameTime() % 10 == 0) RegenerationService.syncHud(c.player(), c.abilityLevel());
        if (c.gameTime() % HeroesEvolvedConfig.COMMON.regenerationIntervalTicks.get() != 0) return;
        // Toxins are flushed even mid-fight; only healing waits for a lull.
        RegenerationService.purgeToxinsPassively(c.player(), c.abilityLevel());
        // A forced blood draw leaves the body drained: it cannot regrow for a while.
        if (!canUse(c) || c.player().hasEffect(com.jayptucker.heroesevolved.registry.ModItems.DRAINED)) return;
        int cost = HeroesEvolvedConfig.COMMON.regenerationEnergyCost.get();
        if (!PlayerEnergyService.tryConsume(c.player(), cost)) return;
        c.player().heal(RegenerationService.passiveHealAmount(c.abilityLevel()));
        MasteryService.awardEnergySpent(c.player(), cost);
    }
}
