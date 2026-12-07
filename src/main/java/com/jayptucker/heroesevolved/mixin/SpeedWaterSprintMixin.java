package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.speed.SpeedMovement;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Vanilla ends a sprint as soon as Forward is let go, and the water holds only a sprinter: a speedster who dodged with
 * A, S or D on the water, or strafed, dropped straight in (Trello #214). While they are still steering or gliding on the
 * water the sprint is kept ({@link SpeedMovement#keepsWaterRun}); the server sees the same sprint, so both agree.
 */
@Mixin(LocalPlayer.class)
abstract class SpeedWaterSprintMixin {
    @WrapWithCondition(method = "aiStep",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;setSprinting(Z)V"))
    private boolean heroesevolved$keepWaterRun(LocalPlayer player, boolean sprinting) {
        if (sprinting) return true;
        boolean steering = player.input.forwardImpulse != 0 || player.input.leftImpulse != 0;
        return !SpeedMovement.keepsWaterRun(player, steering);
    }
}
