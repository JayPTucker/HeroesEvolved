package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.LeaningModel;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ElytraLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Elytra wings set their own pose at the model's root: moves them with a bent torso. */
@Mixin(ElytraLayer.class)
public abstract class ElytraLayerMixin {
    @Inject(
            method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V", shift = At.Shift.AFTER)
    )
    private void heroesevolved$followTorso(
            PoseStack stack, MultiBufferSource buffers, int light, LivingEntity body,
            float swing, float amount, float partial, float age, float yaw, float pitch, CallbackInfo callback
    ) {
        if (((RenderLayer<?, ?>) (Object) this).getParentModel() instanceof LeaningModel model && model.heroes$lean() != null)
            model.heroes$lean().apply(stack);
    }
}
