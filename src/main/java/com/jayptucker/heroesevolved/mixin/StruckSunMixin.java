package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.render.EclipseSkyRenderer;
import com.jayptucker.heroesevolved.render.StruckSun;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.vertex.MeshData;
import net.minecraft.client.renderer.LevelRenderer;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

/**
 * One sun. Where the flaring sun is drawn ({@link StruckSun}), vanilla's is not: behind it, the square steps of vanilla's own
 * glow showed as a grid across the new one's rays, and its corner stood in the hole blown out of ours. Nor is it while the moon is
 * going over it ({@link EclipseSkyRenderer}), which draws it with the bite out of it. The draw is the
 * first one after the sun's texture is asked for, and a mod that rewrites the sky only loses this, never the game
 * ({@code require = 0}).
 */
@Mixin(LevelRenderer.class)
public abstract class StruckSunMixin {
    @WrapWithCondition(method = "renderSky",
            slice = @Slice(from = @At(value = "FIELD", opcode = Opcodes.GETSTATIC,
                    target = "Lnet/minecraft/client/renderer/LevelRenderer;SUN_LOCATION:Lnet/minecraft/resources/ResourceLocation;")),
            at = @At(value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/vertex/BufferUploader;drawWithShader(Lcom/mojang/blaze3d/vertex/MeshData;)V",
                    ordinal = 0),
            require = 0)
    private boolean heroesEvolved$oneSun(MeshData mesh) {
        if (!StruckSun.standsAlone() && !EclipseSkyRenderer.drawsSun()) return true;
        mesh.close();
        return false;
    }
}
