package com.jayptucker.heroesevolved.ability.types;

import com.jayptucker.heroesevolved.ability.*;
import com.jayptucker.heroesevolved.entity.EntityCarryService;
import com.jayptucker.heroesevolved.flight.DiveBombService;
import com.jayptucker.heroesevolved.flight.FlightMoves;
import com.jayptucker.heroesevolved.flight.FlightMoves.Move;
import com.jayptucker.heroesevolved.flight.FlightService;
import com.jayptucker.heroesevolved.flight.FlightSkillService;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

import static com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON;

/** Airspeed becomes a resource: bank it in cruise, then redirect it into aerial maneuvers. */
public final class FlightAbility implements Ability {
    private static final AbilityDefinition DEFINITION = new AbilityDefinition(0, 0, 5, AbilityActivationType.TOGGLE);
    private static AbilityAction action(Move move, int tier, java.util.function.IntSupplier energy, java.util.function.IntSupplier cooldown) {
        return new AbilityAction() {
            private final AbilityActionDefinition definition = new AbilityActionDefinition(ResourceLocation.fromNamespaceAndPath("heroesevolved", move.key), "action.heroesevolved." + move.key, tier, 0, 0);
            /** With somebody in hand, the key only decides what becomes of them. */
            private boolean carrying(AbilityUseContext c) { return move == Move.HOOK && EntityCarryService.isCarrying(c.player()); }
            @Override public AbilityActionDefinition definition() { return definition; }
            @Override public int energyCost(int level) { return energy.getAsInt(); }
            @Override public int cooldownTicks(int level) { return cooldown.getAsInt(); }
            @Override public int energyCost(AbilityUseContext c) { return carrying(c) ? energy.getAsInt() / 3 : energy.getAsInt(); }
            @Override public int cooldownTicks(AbilityUseContext c) { return carrying(c) ? 10 : cooldown.getAsInt(); }
            @Override public boolean canUse(AbilityUseContext c) { return FlightMoves.canUse(c, move); }
            @Override public boolean followUp(AbilityUseContext c) { return FlightMoves.followUp(c, move); }
            @Override public AbilityActivationResult activate(AbilityUseContext c) { return FlightMoves.press(c, move) ? AbilityActivationResult.SUCCESS : AbilityActivationResult.REJECTED; }
            @Override public void release(AbilityUseContext c) { FlightMoves.release(c.player(), move); }
        };
    }
    // Keep action IDs stable: existing learned and equipped loadouts survive the rework.
    private static final Map<AbilitySlot, AbilityAction> ACTIONS = Map.of(
            AbilitySlot.PRIMARY, action(Move.FLY, 1, () -> 0, () -> 0),
            AbilitySlot.SECONDARY, action(Move.BURST, 1, COMMON.flightLaunchEnergyCost::get, COMMON.flightLaunchCooldownTicks::get),
            AbilitySlot.TERTIARY, action(Move.DROP, 2, COMMON.flightDiveEnergyCost::get, COMMON.flightDiveCooldownTicks::get),
            AbilitySlot.QUATERNARY, action(Move.HOOK, 3, COMMON.flightGrabEnergyCost::get, COMMON.flightGrabCooldownTicks::get),
            AbilitySlot.QUINARY, action(Move.TEMPEST, 4, COMMON.flightCycloneEnergyCost::get, COMMON.flightCycloneCooldownTicks::get));

    @Override public AbilityDefinition definition() { return DEFINITION; }
    @Override public Map<AbilitySlot, AbilityAction> actions() { return ACTIONS; }
    @Override public boolean canUse(AbilityUseContext context) { return false; }
    @Override public AbilityActivationResult activate(AbilityUseContext context) { return AbilityActivationResult.REJECTED; }
    @Override public void onRevoked(AbilityUseContext context) {
        FlightService.stopForPowerRemoval(context.player());
        DiveBombService.forget(context.player());
        com.jayptucker.heroesevolved.flight.SkyhookLift.forget(context.player());
        FlightSkillService.forget(context.player());
        FlightMoves.forget(context.player());
        EntityCarryService.release(context.player());
    }
    @Override public void onAwaken(AbilityUseContext context) {
        com.jayptucker.heroesevolved.intro.PowerIntroService.acquired(context.player(), context.abilityId());
    }
}
