package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.ClientExiles;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** In third person, a Worldwalker walking in the old land is watched from inside it: its hills stop the camera, not this world's. */
@Mixin(Camera.class)
public abstract class OldWalkCameraMixin {
    @ModifyReturnValue(method = "getMaxZoom", at = @At("RETURN"))
    private float heroesevolved$inTheOldLand(float own, float most) { return ClientExiles.zoom((Camera) (Object) this, own, most); }
}
