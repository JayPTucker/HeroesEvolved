package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.conjure.ImbueCoatRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A coated tool wears its coat wherever it is drawn in a hand: in first person and on every body in third person, which
 * both draw through this one method. The coat is drawn after the tool, in the same pose ({@link ImbueCoatRenderer}).
 */
@Mixin(ItemInHandRenderer.class)
public abstract class ImbueCoatMixin {
    @Inject(method = "renderItem", at = @At("TAIL"))
    private void heroesevolved$coat(LivingEntity entity, ItemStack stack, ItemDisplayContext context, boolean leftHand,
                                    PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo callback) {
        ImbueCoatRenderer.draw(entity, stack, context, leftHand, pose, buffers, light);
    }
}
