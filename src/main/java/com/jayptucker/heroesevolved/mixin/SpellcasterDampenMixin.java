package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import net.minecraft.world.entity.monster.SpellcasterIllager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A gifted evoker or illusioner hit by a Nullifier round (or standing in a dampening field) can't cast its spells either:
 * fangs, vexes, mirror images and blindness all go quiet with its gift (December 2026: "Nullifiers were not working on
 * powered mobs"; a dampened gifted evoker kept summoning). An ungifted evoker is vanilla's.
 */
@Mixin(targets = "net.minecraft.world.entity.monster.SpellcasterIllager$SpellcasterUseSpellGoal")
public abstract class SpellcasterDampenMixin {
    @Shadow @Final SpellcasterIllager this$0;

    @Inject(method = {"canUse", "canContinueToUse"}, at = @At("HEAD"), cancellable = true)
    private void heroesevolved$dampened(CallbackInfoReturnable<Boolean> cir) {
        SpellcasterIllager caster = this$0;
        if (caster != null && !caster.level().isClientSide() && GiftedMobs.of(caster) != null && Dampening.dampened(caster))
            cir.setReturnValue(false);
    }
}
