package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.compat.simpleclouds.SimpleCloudsHoles;
import dev.nonamecrackers2.simpleclouds.client.mesh.generator.CloudMeshGenerator;
import dev.nonamecrackers2.simpleclouds.client.shader.compute.ComputeShader;
import net.minecraft.client.renderer.culling.Frustum;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Each time Simple Clouds starts rebuilding its cloud mesh, the nearest holes go into its shader, placed against the
 * wind's scroll it is about to use ({@code compat/simpleclouds/SimpleCloudsHoles.upload}). Applied only when Simple
 * Clouds is installed ({@code HeroesMixinPlugin}).
 */
@Mixin(value = CloudMeshGenerator.class, remap = false)
public abstract class SimpleCloudsMeshMixin {
    @Shadow protected ComputeShader shader;
    @Shadow protected float scrollX;
    @Shadow protected float scrollZ;

    @Inject(method = "prepareMeshGen", at = @At("HEAD"), require = 0)
    private void heroes$holes(double originX, double originY, double originZ, float meshGenOffsetX, float meshGenOffsetZ,
                              Frustum frustum, int genInterval, float partialTick, CallbackInfoReturnable<Integer> cir) {
        if (shader != null && shader.isValid()) SimpleCloudsHoles.upload(shader.getId(), scrollX, scrollZ);
    }
}
