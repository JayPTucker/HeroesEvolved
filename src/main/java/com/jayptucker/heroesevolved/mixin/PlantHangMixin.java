package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.ClientPlants;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Whoever an Overgrowth's snare has caught hangs upside down from it ({@link ClientPlants#hang}). */
@Mixin(LivingEntityRenderer.class)
public abstract class PlantHangMixin {
    @Inject(method = "setupRotations(Lnet/minecraft/world/entity/LivingEntity;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V", at = @At("TAIL"))
    private void heroesEvolved$hang(LivingEntity body, PoseStack pose, float bob, float yBodyRot, float partial, float scale, CallbackInfo ci) {
        ClientPlants.hang(body, pose, partial, scale);
    }
}
