package com.jayptucker.heroesevolved.ability.types;

import com.jayptucker.heroesevolved.ability.*;
import com.jayptucker.heroesevolved.mimicry.MimicEvents;
import com.jayptucker.heroesevolved.mimicry.MimicMoves;
import com.jayptucker.heroesevolved.mimicry.MimicryService;
import java.util.Map;

/**
 * Empathic Mimicry: whatever they see done, they can do. Their five keys are their own ({@link MimicMoves}) until they're being somebody they
 * remember, and then they're that somebody's (the echoes: one step weaker than its owner's). See {@link MimicryService}.
 */
public final class MimicryAbility implements Ability {
    /** What the keys turn into while they're being somebody: each performs the same one of that power's five. */
    private static final Map<AbilitySlot, AbilityAction> ECHOES = Map.of(
            AbilitySlot.PRIMARY, MimicryService.echo(1, AbilitySlot.PRIMARY, 1),
            AbilitySlot.SECONDARY, MimicryService.echo(2, AbilitySlot.SECONDARY, 2),
            AbilitySlot.TERTIARY, MimicryService.echo(3, AbilitySlot.TERTIARY, 3),
            AbilitySlot.QUATERNARY, MimicryService.echo(4, AbilitySlot.QUATERNARY, 4),
            AbilitySlot.QUINARY, MimicryService.echo(5, AbilitySlot.QUINARY, 5));
    public static Map<AbilitySlot, AbilityAction> echoes() { return ECHOES; }
    @Override public AbilityDefinition definition() { return new AbilityDefinition(0, 0, 5, AbilityActivationType.INSTANT); }
    @Override public Map<AbilitySlot, AbilityAction> actions() { return MimicMoves.actions(); }
    @Override public boolean canUse(AbilityUseContext c) { return false; }
    @Override public AbilityActivationResult activate(AbilityUseContext c) { return AbilityActivationResult.REJECTED; }
    @Override public void onAwaken(AbilityUseContext c) { com.jayptucker.heroesevolved.intro.PowerIntroService.acquired(c.player(), c.abilityId()); }
    @Override public void onRevoked(AbilityUseContext c) { MimicEvents.stopAll(c.player()); MimicryService.forget(c.player()); }
    @Override public void onOverexerted(AbilityUseContext c) { MimicryService.overload(c.player()); }
}
