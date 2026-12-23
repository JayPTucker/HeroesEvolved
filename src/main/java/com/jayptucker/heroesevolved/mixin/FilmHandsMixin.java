package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.reborn.FilmHands;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** In Chapter One's films a player's hands hold what the story puts in them: nobody carries Lily and a sword, and whoever ran is holding her scarf. */
@Mixin(ItemInHandLayer.class)
public abstract class FilmHandsMixin {
    @ModifyExpressionValue(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getMainHandItem()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack heroesevolved$main(ItemStack held, @Local(argsOnly = true) LivingEntity who) { return FilmHands.in(who, held, true); }

    @ModifyExpressionValue(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getOffhandItem()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack heroesevolved$off(ItemStack held, @Local(argsOnly = true) LivingEntity who) { return FilmHands.in(who, held, false); }
}
