package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.ClientAged;
import com.jayptucker.heroesevolved.client.aged.AgeLayer;
import com.jayptucker.heroesevolved.client.aged.SearedArmor;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.armortrim.ArmorTrim;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Armour an Entropy's edge has been over is drawn old, and a piece that has fallen off isn't drawn, though a player still wears
 * it; and what the fire at the end burns through is drawn as it left it ({@link SearedArmor}).
 */
@Mixin(HumanoidArmorLayer.class)
public abstract class AgedArmorMixin {
    @Shadow @Final private TextureAtlas armorTrimAtlas;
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

    @Inject(method = "renderModel(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/model/Model;ILnet/minecraft/resources/ResourceLocation;)V", at = @At("HEAD"), cancellable = true)
    private void heroesevolved$seared(PoseStack pose, MultiBufferSource buffers, int light, Model model, int tint, ResourceLocation texture, CallbackInfo callback) {
        if (SearedArmor.draw(heroesevolved$aged, model, texture, tint, pose, buffers, light)) callback.cancel();
    }
    @Inject(method = "renderTrim(Lnet/minecraft/core/Holder;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/item/armortrim/ArmorTrim;Lnet/minecraft/client/model/Model;Z)V", at = @At("HEAD"), cancellable = true)
    private void heroesevolved$searedTrim(Holder<ArmorMaterial> material, PoseStack pose, MultiBufferSource buffers, int light, ArmorTrim trim, Model model, boolean inner, CallbackInfo callback) {
        if (SearedArmor.on(heroesevolved$aged) && SearedArmor.trim(heroesevolved$aged, model, armorTrimAtlas.getSprite(inner ? trim.innerTexture(material) : trim.outerTexture(material)), pose, buffers, light)) callback.cancel();
    }

    @Inject(method = "renderModel(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/model/Model;ILnet/minecraft/resources/ResourceLocation;)V", at = @At("TAIL"))
    private void heroesevolved$rust(PoseStack pose, MultiBufferSource buffers, int light, Model model, int tint, ResourceLocation texture, CallbackInfo callback) {
        if (heroesevolved$aged != null) AgeLayer.armour(heroesevolved$aged, heroesevolved$slot, heroesevolved$aged.getItemBySlot(heroesevolved$slot), model, texture, tint, pose, buffers, light);
    }
}
