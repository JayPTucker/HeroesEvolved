package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.aged.AgeLayer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** What a mob wears over its own skin (a stray's rags, a drowned's, a sheep's wool, a villager's work clothes) grows old with it. */
@Mixin(RenderLayer.class)
public abstract class AgedClothesMixin {
    @Inject(method = "renderColoredCutoutModel", at = @At("TAIL"))
    private static void heroesevolved$aged(EntityModel<?> model, ResourceLocation texture, PoseStack pose, MultiBufferSource buffers, int light, LivingEntity entity, int color, CallbackInfo callback) {
        AgeLayer.clothes(entity, model, texture, pose, buffers, light);
    }
}
