package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.effects.EffectShaders;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.MeshData;
import org.spongepowered.asm.mixin.Mixin;

/** In the End, under Complementary, our effects go through another of the pack's programs, which takes more than a place and a colour ({@link EffectShaders#holed}). */
@Mixin(BufferUploader.class)
abstract class WholeEffectsMixin {
    @WrapMethod(method = "drawWithShader")
    private static void heroes$whole(MeshData mesh, Operation<Void> original) {
        if (EffectShaders.asks(mesh)) EffectShaders.whole(mesh, true, all -> original.call(all));
        else original.call(mesh);
    }
}
