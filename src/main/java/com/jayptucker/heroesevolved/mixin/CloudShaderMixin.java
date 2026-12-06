package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.sky.VanillaCloudHoles;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * While vanilla's clouds are drawn with holes nearby, both cloud render types (the depth pass and the colour pass) get
 * our clouds shader, which cuts the holes ({@code client/sky/VanillaCloudHoles}). Anywhere else, vanilla's own.
 */
@Mixin(GameRenderer.class)
public abstract class CloudShaderMixin {
    @Inject(method = "getRendertypeCloudsShader", at = @At("RETURN"), cancellable = true)
    private static void heroes$holes(CallbackInfoReturnable<ShaderInstance> cir) {
        ShaderInstance holes = VanillaCloudHoles.swap();
        if (holes != null) cir.setReturnValue(holes);
    }
}
