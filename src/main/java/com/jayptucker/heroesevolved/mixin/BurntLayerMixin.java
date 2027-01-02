package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.aged.BurntQuads;
import com.jayptucker.heroesevolved.client.effects.Careful;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Armour other mods draw in a layer of their own burns too, in the ending that is undone ({@link BurntQuads}). And each
 * layer of a body that is drawn into buffers of ours (a cutscene's, a copy's, a burning one's) is drawn {@link Careful}ly:
 * one that fails is missing from the picture, and the rest of the body, and the game, go on.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class BurntLayerMixin {
    @WrapOperation(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/layers/RenderLayer;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/Entity;FFFFFF)V"))
    private void heroesevolved$burnt(RenderLayer<?, ?> layer, PoseStack pose, MultiBufferSource buffers, int light, Entity entity, float a, float b, float c, float d, float e, float f, Operation<Void> original) {
        BurntQuads burnt = entity instanceof LivingEntity on ? BurntQuads.of(layer, on, pose, buffers) : null;
        if (burnt == null && !Careful.needed(buffers)) { original.call(layer, pose, buffers, light, entity, a, b, c, d, e, f); return; }
        Careful.draw(layer, pose, burnt == null ? buffers : burnt, to -> original.call(layer, pose, to, light, entity, a, b, c, d, e, f));
        if (burnt != null) burnt.finish();
    }
}
