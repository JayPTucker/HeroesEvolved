package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.heavyweight.Handholds;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A Heavyweight climbs any wall, and anyone climbs the holds one left in it ({@link Handholds}). */
@Mixin(LivingEntity.class)
public abstract class HandholdsMixin {
    @ModifyReturnValue(method = "onClimbable", at = @At("RETURN"))
    private boolean heroes$handholds(boolean climbing) { return climbing || Handholds.climbs((LivingEntity) (Object) this); }
}
