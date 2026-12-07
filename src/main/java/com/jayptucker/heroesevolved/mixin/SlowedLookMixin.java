package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.time.PlayerTimeSlow;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A player caught in slowed time turns their head at the field's pace, as they walk and swing: the mouse's turn is cut
 * by {@link PlayerTimeSlow#lookScale}. Free players, holders, guests and speedsters at speed are unchanged (scale 1).
 */
@Mixin(MouseHandler.class)
public abstract class SlowedLookMixin {
    @WrapOperation(method = "turnPlayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
    private void heroes$slowLook(LocalPlayer player, double yaw, double pitch, Operation<Void> original) {
        double scale = PlayerTimeSlow.lookScale(player);
        original.call(player, yaw * scale, pitch * scale);
    }
}
