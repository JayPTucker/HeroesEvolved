package com.jayptucker.heroesevolved.ability.types;

import com.jayptucker.heroesevolved.ability.*;
import com.jayptucker.heroesevolved.ability.service.PowerFeedback;
import com.jayptucker.heroesevolved.absorption.AbsorptionService;
import com.jayptucker.heroesevolved.mimicry.MimicSkills;
import com.jayptucker.heroesevolved.mimicry.MimicryService;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

import java.util.Map;

/**
 * Power Absorption (December 2026), Arthur Petrelli's gift. Key 1 is Absorb: held on someone with a power, it draws
 * that power out of them over three seconds; tapped with nobody in reach, it senses every power nearby; with Shift, it
 * lets the held power go back. Keys 2 to 5 are Taken I to IV: the held power's first four moves, at the absorber's own
 * level, opening as that power's own do. See {@link AbsorptionService}.
 */
public final class AbsorptionAbility implements Ability {
    private static final ResourceLocation LET_GO = ResourceLocation.fromNamespaceAndPath(
            com.jayptucker.heroesevolved.HeroesEvolved.MOD_ID, "power_absorption_let_go");

    private static final AbilityAction ABSORB = new AbilityAction() {
        private final AbilityActionDefinition definition =
                new AbilityActionDefinition(AbsorptionService.ABSORB, "action.heroesevolved.power_absorption_absorb", 1, 10, 40);
        @Override public AbilityActionDefinition definition() { return definition; }

        @Override public boolean canUse(AbilityUseContext c) {
            if (AbsorptionService.drawing(c.player())) return false;
            LivingEntity target = AbsorptionService.target(c.player());
            Component no = target == null ? null : AbsorptionService.refusal(c.player(), target);
            if (no != null) PowerFeedback.explain(c.player(), no);
            return no == null;
        }

        @Override public AbilityActivationResult activate(AbilityUseContext c) {
            LivingEntity target = AbsorptionService.target(c.player());
            if (target != null) return AbsorptionService.begin(c.player(), target) ? AbilityActivationResult.SUCCESS : AbilityActivationResult.REJECTED;
            return MimicSkills.sense(c.player()) ? AbilityActivationResult.SUCCESS : AbilityActivationResult.REJECTED;
        }

        /** Shift and the key: the held power goes back where it came from. Free, as ending a held thing always is. */
        @Override public boolean deactivate(AbilityUseContext c) {
            return c.modifierHeld() && AbsorptionService.letGo(c.player(), "let_go");
        }

        /** Letting the key go before the draw is done lets the thread slip. */
        @Override public void release(AbilityUseContext c) { AbsorptionService.release(c.player()); }

        @Override public ResourceLocation cooldownId(AbilityUseContext c) { return c.modifierHeld() ? LET_GO : definition.id(); }
    };

    private static AbilityAction taken(int index, AbilitySlot copied) {
        return MimicryService.echo("power_absorption_taken_" + index, copied, 1, (c, power, lock) -> power == null
                ? Component.translatable("absorption.heroesevolved.empty")
                : lock > 0 ? Component.translatable("absorption.heroesevolved.locked", MimicryService.name(power), lock)
                : Component.translatable("absorption.heroesevolved.no_move", MimicryService.name(power)));
    }

    private static final Map<AbilitySlot, AbilityAction> ACTIONS = Map.of(
            AbilitySlot.PRIMARY, ABSORB,
            AbilitySlot.SECONDARY, taken(1, AbilitySlot.PRIMARY),
            AbilitySlot.TERTIARY, taken(2, AbilitySlot.SECONDARY),
            AbilitySlot.QUATERNARY, taken(3, AbilitySlot.TERTIARY),
            AbilitySlot.QUINARY, taken(4, AbilitySlot.QUATERNARY));

    @Override public AbilityDefinition definition() { return new AbilityDefinition(0, 0, 5, AbilityActivationType.INSTANT); }
    @Override public Map<AbilitySlot, AbilityAction> actions() { return ACTIONS; }
    @Override public boolean canUse(AbilityUseContext c) { return false; }
    @Override public AbilityActivationResult activate(AbilityUseContext c) { return AbilityActivationResult.REJECTED; }
    @Override public void onAwaken(AbilityUseContext c) { com.jayptucker.heroesevolved.intro.PowerIntroService.acquired(c.player(), c.abilityId()); }
    @Override public void onRevoked(AbilityUseContext c) {
        AbsorptionService.revoked(c.player());
        MimicryService.forget(c.player());
    }
}
