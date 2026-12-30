package com.jayptucker.heroesevolved.ability.types;

import com.jayptucker.heroesevolved.ability.*;
import com.jayptucker.heroesevolved.radiation.RadiationMoves;
import com.jayptucker.heroesevolved.radiation.RadiationMoves.Move;
import com.jayptucker.heroesevolved.radiation.RadiationService;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/** Induced Radioactivity: it won't stop building. Five ways of letting it out, paid for in Core and nothing else. */
public final class RadiationAbility implements Ability {
    private static final AbilityDefinition DEFINITION = new AbilityDefinition(0, 0, 5, AbilityActivationType.INSTANT);
    private static AbilityAction action(Move move, int tier, int cooldown) {
        return new AbilityAction() {
            private final AbilityActionDefinition definition = new AbilityActionDefinition(ResourceLocation.fromNamespaceAndPath("heroesevolved", move.key), "action.heroesevolved." + move.key, tier, 0, 0);
            @Override public AbilityActionDefinition definition() { return definition; }
            @Override public int energyCost(int level) { return 0; }
            @Override public int cooldownTicks(int level) { return cooldown; }
            @Override public boolean canUse(AbilityUseContext c) { return RadiationMoves.canUse(c, move); }
            @Override public boolean followUp(AbilityUseContext c) { return RadiationMoves.followUp(c, move); }
            @Override public AbilityActivationResult activate(AbilityUseContext c) { return RadiationMoves.press(c, move) ? AbilityActivationResult.SUCCESS : AbilityActivationResult.REJECTED; }
            @Override public void release(AbilityUseContext c) { RadiationMoves.release(c.player(), move); }
        };
    }
    // Keep action IDs stable: existing learned and equipped loadouts survive the rework.
    private static final Map<AbilitySlot, AbilityAction> ACTIONS = Map.of(
            AbilitySlot.PRIMARY, action(Move.HEAT, 1, 20),
            AbilitySlot.SECONDARY, action(Move.LEAP, 1, 16),
            AbilitySlot.TERTIARY, action(Move.PULSE, 2, 100),
            AbilitySlot.QUATERNARY, action(Move.BEAM, 3, 40),
            AbilitySlot.QUINARY, action(Move.MASS, 4, 120));

    @Override public AbilityDefinition definition() { return DEFINITION; }
    @Override public Map<AbilitySlot, AbilityAction> actions() { return ACTIONS; }
    @Override public boolean canUse(AbilityUseContext context) { return false; }
    @Override public AbilityActivationResult activate(AbilityUseContext context) { return AbilityActivationResult.REJECTED; }
    @Override public void tick(AbilityUseContext context) { RadiationService.tickPlayer(context.player(), context.gameTime()); }
    @Override public void onRevoked(AbilityUseContext context) { RadiationService.stopAll(context.player()); }
    @Override public void onAwaken(AbilityUseContext context) {
        com.jayptucker.heroesevolved.intro.PowerIntroService.acquired(context.player(), context.abilityId());
    }
    @Override public void onOverexerted(AbilityUseContext context) { RadiationService.radiationBurn(context.player()); }
}
