package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.speed.SpeedMovement;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A sprinting blow ends the sprint; on the water that would drop the runner in mid-fight, so there it is kept. */
@Mixin(Player.class)
abstract class SpeedWaterAttackMixin {
    @WrapWithCondition(method = "attack",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;setSprinting(Z)V"))
    private boolean heroesevolved$keepWaterRun(Player player, boolean sprinting) {
        return sprinting || !SpeedMovement.keepsWaterRun(player, true);
    }
}
