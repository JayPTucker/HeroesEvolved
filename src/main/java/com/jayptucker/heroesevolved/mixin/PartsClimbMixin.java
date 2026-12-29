package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.shapeshift.SeenParts;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A spider's legs go up any wall (shapeshift/SeenParts). */
@Mixin(LivingEntity.class)
public abstract class PartsClimbMixin {
    @ModifyReturnValue(method = "onClimbable", at = @At("RETURN"))
    private boolean heroesevolved$climbers(boolean climbs) { return climbs || SeenParts.climbs((LivingEntity) (Object) this); }
}
