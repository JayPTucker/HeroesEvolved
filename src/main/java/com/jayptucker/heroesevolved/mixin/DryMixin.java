package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.speed.SpeedHidden;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Between the Drops: rain doesn't get them wet ({@link SpeedHidden#dry}). */
@Mixin(Entity.class)
public abstract class DryMixin {
    @ModifyReturnValue(method = "isInRain", at = @At("RETURN"))
    private boolean heroes$betweenTheDrops(boolean wet) { return wet && !SpeedHidden.dry((Entity) (Object) this); }
}
