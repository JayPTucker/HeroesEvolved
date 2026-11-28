package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.LeaningModel;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A cape hangs from the model's root, not its body: moves it with a bent torso. */
@Mixin(CapeLayer.class)
public abstract class CapeLayerMixin {
    @Inject(
            method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;FFFFFF)V",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V", shift = At.Shift.AFTER)
    )
    private void heroesevolved$followTorso(
            PoseStack stack, MultiBufferSource buffers, int light, AbstractClientPlayer player,
            float swing, float amount, float partial, float age, float yaw, float pitch, CallbackInfo callback
    ) {
        if (((RenderLayer<?, ?>) (Object) this).getParentModel() instanceof LeaningModel model && model.heroes$lean() != null)
            model.heroes$lean().apply(stack);
    }
}
