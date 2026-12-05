package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.network.ClientEclipseState;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.vertex.MeshData;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

/**
 * One moon. While an Eclipse is under way the moon is in front of the sun ({@code EclipseSkyRenderer}), so vanilla's
 * moon, opposite the sun, is not drawn: an Eclipse an admin starts in the evening otherwise showed the eclipse moon
 * setting with the sun while a full moon rose in the east. On every other day vanilla draws the moon in the phase
 * {@code EclipseCalendar.moonPhase} gives it. The draw is the first one after {@code getMoonPhase}, and a mod that
 * rewrites the sky only loses this, never the game ({@code require = 0}).
 */
@Mixin(LevelRenderer.class)
public abstract class EclipseOneMoonMixin {
    @WrapWithCondition(method = "renderSky",
            slice = @Slice(from = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/multiplayer/ClientLevel;getMoonPhase()I")),
            at = @At(value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/vertex/BufferUploader;drawWithShader(Lcom/mojang/blaze3d/vertex/MeshData;)V",
                    ordinal = 0),
            require = 0)
    private boolean heroesEvolved$oneMoon(MeshData mesh) {
        if (!ClientEclipseState.hidesVanillaMoon()) return true;
        mesh.close();
        return false;
    }
}
