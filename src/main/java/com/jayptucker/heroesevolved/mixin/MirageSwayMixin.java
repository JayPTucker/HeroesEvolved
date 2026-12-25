package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.effects.setpiece.MirageArt;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Whoever a Mirage has fooled loses their footing with their whole body ({@link MirageArt#sways}). */
@Mixin(LivingEntityRenderer.class)
public abstract class MirageSwayMixin {
    @Inject(method = "setupRotations(Lnet/minecraft/world/entity/LivingEntity;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V", at = @At("TAIL"))
    private void heroesEvolved$sway(LivingEntity body, PoseStack pose, float bob, float yBodyRot, float partial, float scale, CallbackInfo ci) {
        MirageArt.sways(body, pose, partial);
    }
}
