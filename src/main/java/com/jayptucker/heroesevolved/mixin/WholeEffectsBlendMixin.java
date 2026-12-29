package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.effects.EffectShaders;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.VertexBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The other half of {@link WholeEffectsMixin}: the pack's program is on, and has chosen how to blend by itself ({@link EffectShaders#mixes}). */
@Mixin(VertexBuffer.class)
abstract class WholeEffectsBlendMixin {
    @WrapOperation(method = "_drawWithShader", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/VertexBuffer;draw()V"))
    private void heroes$blend(VertexBuffer buffer, Operation<Void> draw) {
        if (!EffectShaders.mixes(() -> draw.call(buffer))) draw.call(buffer);
    }
}
