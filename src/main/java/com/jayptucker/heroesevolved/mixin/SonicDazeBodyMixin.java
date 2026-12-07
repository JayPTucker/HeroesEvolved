package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.SonicDazeClient;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A body a sonic's cry has hit jolts, and a dazed one reels ({@link SonicDazeClient#reel}). Added after the renderer's
 * own rotations, inside its own push and pop, so it moves only that body however other mods cancel or draw it.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class SonicDazeBodyMixin {
    @Inject(method = "setupRotations(Lnet/minecraft/world/entity/LivingEntity;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V", at = @At("TAIL"))
    private void heroesEvolved$reel(LivingEntity body, PoseStack pose, float bob, float yBodyRot, float partial, float scale, CallbackInfo ci) {
        SonicDazeClient.reel(body, pose, partial);
    }
}
