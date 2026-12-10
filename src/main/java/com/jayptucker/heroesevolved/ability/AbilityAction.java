package com.jayptucker.heroesevolved.ability;

import net.minecraft.resources.ResourceLocation;

public interface AbilityAction {
    record Recovery(long until, int ticks) {}
    /** The recovery actually blocking this action, including a power's internal move or exposure timer. */
    default Recovery recovery(AbilityUseContext context, int balancedTicks) {
        return new Recovery(com.jayptucker.heroesevolved.cooldown.CooldownService.getExpirationGameTime(
                context.player(), cooldownId(context)), balancedTicks);
    }
    AbilityActionDefinition definition();

    boolean canUse(AbilityUseContext context);

    AbilityActivationResult activate(AbilityUseContext context);

    /** Handles an explicit follow-up press with its own validation and cost; never called during cleanup. */
    default boolean followUp(AbilityUseContext context) {
        return false;
    }

    /**
     * Lets toggle-style actions end an existing effect without paying their
     * activation cost or starting a second cooldown. Shift is the shared
     * "end active ability" modifier used by the input layer.
     */
    default boolean deactivate(AbilityUseContext context) {
        return false;
    }

    /** Opt-in for a normal second press to release a field before cooldown/energy checks. */
    default boolean deactivateOnPress(AbilityUseContext context) {
        return false;
    }

    /**
     * Called when the action's key is let go. Held actions (channels) end
     * here; most actions ignore it. Releases are never trusted to happen:
     * channels must also stop on their own (energy, a time limit, death).
     */
    default void release(AbilityUseContext context) {
    }

    default int energyCost(int powerLevel) {
        return definition().energyCostForLevel(powerLevel);
    }

    /** Allows actions with alternate inputs to determine their real cost. */
    default int energyCost(AbilityUseContext context) {
        return energyCost(context.abilityLevel());
    }

    /**
     * Stamina on top of the balanced cost that depends on what this use will do (Fold Space's distance). It is
     * already in final stamina: the balance table doesn't scale it again, but the skill and rank discounts do.
     */
    default int travelCost(AbilityUseContext context) {
        return 0;
    }

        default int cooldownTicks(int powerLevel) {
        return definition().cooldownTicksForLevel(powerLevel);
    }

    default int cooldownTicks(AbilityUseContext context) {
        return cooldownTicks(context.abilityLevel());
    }

    /**
     * The action that prices this press: itself, or a Shift mode priced as the move it was when it had a key of its own
     * ({@link Ability#modes}; Space-Time's Freeze on H). The press then pays that action's balance row, its practice
     * discount (counted from its own unlock), its rank's discount and its recovery, and its use ranks it up.
     */
    default AbilityAction priced(AbilityUseContext context) {
        return this;
    }

    /** Alternate input modes can keep independent cooldowns. */
    default ResourceLocation cooldownId(AbilityUseContext context) {
        return definition().id();
    }
}
