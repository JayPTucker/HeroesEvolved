package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.OverturnedView;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A body turned over with a hold is drawn as the game draws anything on its head ({@link OverturnedView}). */
@Mixin(LivingEntityRenderer.class)
public abstract class UpsideDownMixin {
    @ModifyReturnValue(method = "isEntityUpsideDown", at = @At("RETURN"))
    private static boolean heroesevolved$overturned(boolean already, LivingEntity entity) {
        return already || OverturnedView.over(entity);
    }
}
