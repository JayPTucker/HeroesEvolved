package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.network.ClientFists;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A stowed item doesn't lift its arm into vanilla's holding pose while the fists are up: the hand hangs empty. */
@Mixin(PlayerRenderer.class)
public abstract class FistsArmPoseMixin {
    @ModifyReturnValue(method = "getArmPose", at = @At("RETURN"))
    private static HumanoidModel.ArmPose heroesevolved$bare(HumanoidModel.ArmPose pose, AbstractClientPlayer player, InteractionHand hand) {
        return pose == HumanoidModel.ArmPose.ITEM && ClientFists.hides(player, player.getItemInHand(hand)) ? HumanoidModel.ArmPose.EMPTY : pose;
    }
}
