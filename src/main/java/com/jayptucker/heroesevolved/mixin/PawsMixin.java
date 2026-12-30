package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.shapeshift.PartEvents;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Paws (Shapeshifting's Legs, sneaking): pressure plates and tripwires don't feel them, and nor does a sculk sensor. */
@Mixin(Entity.class)
public abstract class PawsMixin {
    @ModifyReturnValue(method = "isIgnoringBlockTriggers", at = @At("RETURN"))
    private boolean heroesevolved$paws(boolean ignores) { return ignores || PartEvents.weightless((Entity) (Object) this); }
}
