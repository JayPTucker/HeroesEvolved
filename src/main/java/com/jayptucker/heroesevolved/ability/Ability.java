package com.jayptucker.heroesevolved.ability;
import java.util.Map;
import java.util.Optional;

public interface Ability {
    AbilityDefinition definition();

    default Map<AbilitySlot, AbilityAction> actions() {
        // Regeneration has no manually activated actions yet,
        // so existing powers remain valid without changes.
        return Map.of();
    }

    /**
     * Moves a key reaches with Shift that are priced as their own balance row (Space-Time's Freeze on H, Trello #271):
     * not on a key of their own, but listed so the balance dump and review price them by the key's band. Each is
     * performed by its key's action, which names it in {@link AbilityAction#balanceId}.
     */
    default Map<AbilitySlot, AbilityAction> modes() {
        return Map.of();
    }

    default Optional<AbilityAction> action(AbilitySlot slot) {
        return Optional.ofNullable(actions().get(slot));
    }

    default int energyCost(int level) {
        return definition().energyCostForLevel(level);
    }

    default int cooldownTicks(int level) {
        return definition().cooldownTicksForLevel(level);
    }

    boolean canUse(AbilityUseContext context);

    AbilityActivationResult activate(AbilityUseContext context);

    default void deactivate(AbilityUseContext context) {

    }

    /**
     * Called before an administrator or future gameplay system removes this
     * ability from a player. Stateful powers can clean up here.
     */
    default void onRevoked(AbilityUseContext context) {

    }

    /**
     * Called once when a dormant ability becomes awakened through gameplay.
     * Individual powers may provide a dramatic first-use reaction here.
     */
    default void onAwaken(AbilityUseContext context) {

    }

    /**
     * Called after an action of this power was used through overexertion,
     * for power-specific consequences on top of the shared ones.
     */
    default void onOverexerted(AbilityUseContext context) {

    }

    default void tick(AbilityUseContext context) {
        
    }
}
