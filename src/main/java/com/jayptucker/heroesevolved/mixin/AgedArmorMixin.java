package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.ClientAged;
import com.jayptucker.heroesevolved.client.aged.AgeLayer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Armour an Entropy's edge has been over is drawn old, and a piece that has fallen off isn't drawn, though a player still wears it. */
@Mixin(HumanoidArmorLayer.class)
public abstract class AgedArmorMixin {
    @Unique private static LivingEntity heroesevolved$aged;
    @Unique private static EquipmentSlot heroesevolved$slot;

    @Inject(method = "renderArmorPiece(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;ILnet/minecraft/client/model/HumanoidModel;FFFFFF)V",
            at = @At("HEAD"), cancellable = true)
    private void heroesevolved$fallenOff(PoseStack pose, MultiBufferSource buffers, LivingEntity entity, EquipmentSlot slot, int light,
                                         HumanoidModel<?> model, float a, float b, float c, float d, float e, float f, CallbackInfo callback) {
        heroesevolved$aged = entity;
        heroesevolved$slot = slot;
        if (ClientAged.gone(entity, ClientAged.place(slot))) callback.cancel();
    }

    @Inject(method = "renderModel(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/model/Model;ILnet/minecraft/resources/ResourceLocation;)V", at = @At("TAIL"))
    private void heroesevolved$rust(PoseStack pose, MultiBufferSource buffers, int light, Model model, int tint, ResourceLocation texture, CallbackInfo callback) {
        if (heroesevolved$aged != null) AgeLayer.armour(heroesevolved$aged, heroesevolved$slot, heroesevolved$aged.getItemBySlot(heroesevolved$slot), model, texture, pose, buffers, light);
    }
}
