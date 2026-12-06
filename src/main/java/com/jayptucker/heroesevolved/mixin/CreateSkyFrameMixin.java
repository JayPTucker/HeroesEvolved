package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.compat.createsky.CreateSkyHoles;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Create: Sky working out where its clouds are this frame: the camera, the camera moved against its wind (where the
 * clouds are sampled), and the cloud base and thickness, for the holes cut into them ({@code
 * compat/createsky/CreateSkyHoles.frame}). Its frame class is not public, so it is named by string. Applied only when
 * Create: Sky is installed ({@code HeroesMixinPlugin}).
 */
@Mixin(targets = "com.createsky.client.SkyFrame", remap = false)
public abstract class CreateSkyFrameMixin {
    @Shadow double camX;
    @Shadow double camY;
    @Shadow double camZ;
    @Shadow double camCloudX;
    @Shadow double camCloudZ;
    @Shadow float cloudBase;
    @Shadow float shapeHeight;

    @Inject(method = "compute", at = @At("TAIL"), require = 0)
    private void heroes$frame(CallbackInfo ci) {
        CreateSkyHoles.frame(camX, camY, camZ, camCloudX, camCloudZ, cloudBase, shapeHeight);
    }
}
