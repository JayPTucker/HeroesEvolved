package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.network.ClientFists;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * In third person, a fighter's fists are bare while they are up: a block or a photo is not drawn in a punching hand. And
 * the blade of Sylar's last cut is drawn running him through, not lying across the fist (client/hole/LastCutClient). And
 * Hiro's sword is drawn by client/SwordBackLayer while it is swung, drawn or put away. And a Worldwalker's hand is its
 * shards' while it cuts (client/ShardBlade), and what holds up a relic holds nothing else (client/RelicLayer).
 */
@Mixin(ItemInHandLayer.class)
public abstract class FistsHandItemMixin {
    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
    private void heroesevolved$stowed(LivingEntity entity, ItemStack stack, ItemDisplayContext context, HumanoidArm arm,
                                      PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo callback) {
        if (ClientFists.hides(entity, stack) || com.jayptucker.heroesevolved.client.hole.LastCutClient.hides(entity, stack)
                || com.jayptucker.heroesevolved.client.KatanaClient.takes(entity, stack, arm)
                || com.jayptucker.heroesevolved.client.RelicLayer.takes(entity)
                || com.jayptucker.heroesevolved.client.ShardBlade.takes(entity, stack, arm)) callback.cancel();
    }
}
