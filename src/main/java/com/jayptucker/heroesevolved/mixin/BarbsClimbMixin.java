package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.regeneration.SeenGrowths;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Arms that have grown barbs climb any wall like a ladder (regeneration/SeenGrowths). */
@Mixin(LivingEntity.class)
public abstract class BarbsClimbMixin {
    @ModifyReturnValue(method = "onClimbable", at = @At("RETURN"))
    private boolean heroesevolved$barbs(boolean climbs) {
        return climbs || SeenGrowths.climbs((LivingEntity) (Object) this);
    }
}
