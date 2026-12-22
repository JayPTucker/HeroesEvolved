package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.aged.AgedItems;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** What a hand an Entropy has touched holds: drawn old, in every hand and in first person, and not at all once it has given way ({@link AgedItems}). */
@Mixin(ItemInHandRenderer.class)
public abstract class AgedItemMixin {
    @Inject(method = "renderItem", at = @At("HEAD"), cancellable = true)
    private void heroesevolved$snapped(LivingEntity entity, ItemStack stack, ItemDisplayContext context, boolean left, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo callback) {
        if (AgedItems.gone(entity)) callback.cancel();
    }

    @ModifyVariable(method = "renderItem", at = @At("HEAD"), argsOnly = true)
    private MultiBufferSource heroesevolved$browned(MultiBufferSource buffers, LivingEntity entity, ItemStack stack) { return AgedItems.tinted(entity, stack, buffers); }

    @Inject(method = "renderItem", at = @At("TAIL"))
    private void heroesevolved$aged(LivingEntity entity, ItemStack stack, ItemDisplayContext context, boolean left, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo callback) {
        AgedItems.draw(entity, stack, context, left, pose, buffers, light);
    }
}
