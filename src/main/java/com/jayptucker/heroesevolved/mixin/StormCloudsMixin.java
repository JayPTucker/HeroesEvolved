package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.ClientOverloads;
import com.jayptucker.heroesevolved.client.sky.VanillaCloudHoles;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LevelRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Under a supercell's deck of cloud ({@code OverloadArt}) the sky's own clouds are hidden: they are drawn after the set
 * pieces, and the deck writes no depth, so they showed through it as blocks of blue sky. Otherwise the clouds are drawn
 * with any holes torn in them ({@code client/sky/VanillaCloudHoles}), switched on here and off again when they are done.
 */
@Mixin(LevelRenderer.class)
public abstract class StormCloudsMixin {
    @Inject(method = "renderClouds", at = @At("HEAD"), cancellable = true)
    private void heroes$underTheDeck(PoseStack poseStack, Matrix4f frustum, Matrix4f projection, float partialTick,
                                     double camX, double camY, double camZ, CallbackInfo ci) {
        VanillaCloudHoles.end();
        if (ClientOverloads.hidesClouds()) { ci.cancel(); return; }
        VanillaCloudHoles.begin(partialTick, camX, camY, camZ);
    }

    @Inject(method = "renderClouds", at = @At("RETURN"))
    private void heroes$holesDone(PoseStack poseStack, Matrix4f frustum, Matrix4f projection, float partialTick,
                                  double camX, double camY, double camZ, CallbackInfo ci) {
        VanillaCloudHoles.end();
    }
}
