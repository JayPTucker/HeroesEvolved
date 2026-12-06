package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.compat.simpleclouds.SimpleCloudsHoles;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.preprocessor.GlslPreprocessor;
import dev.nonamecrackers2.simpleclouds.client.shader.compute.ComputeShader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/**
 * Simple Clouds compiling a compute shader: its cube mesh shader gets our holes added to its cloud density
 * ({@code compat/simpleclouds/SimpleCloudsHoles.patch}). Applied only when Simple Clouds is installed
 * ({@code HeroesMixinPlugin}); a WrapOperation, so another mod wrapping the same call still runs.
 */
@Mixin(value = ComputeShader.class, remap = false)
public abstract class SimpleCloudsShaderMixin {
    @WrapOperation(method = "compileShader", require = 0, at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/preprocessor/GlslPreprocessor;process(Ljava/lang/String;)Ljava/util/List;"))
    private static List<String> heroes$holes(GlslPreprocessor preprocessor, String file, Operation<List<String>> original,
                                             @Local(argsOnly = true, ordinal = 0) String loc) {
        return original.call(preprocessor, SimpleCloudsHoles.patch(loc, file));
    }
}
