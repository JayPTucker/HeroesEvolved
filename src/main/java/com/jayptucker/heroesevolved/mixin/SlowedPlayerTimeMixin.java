package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.time.PlayerTimeSlow;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Slowed time on a player, on both sides ({@link PlayerTimeSlow}): their movement each tick runs in slow motion, and the
 * item they are using (a bow drawn, food eaten, a crossbow charged) counts only the ticks their slowed clock lets through,
 * and their arm swings over n times the ticks (a punch, a power's strike), which everyone watching sees too.
 * A wrap, so another mod wrapping the same call still runs.
 */
@Mixin(LivingEntity.class)
public abstract class SlowedPlayerTimeMixin {
    @WrapOperation(method = "aiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;travel(Lnet/minecraft/world/phys/Vec3;)V"))
    private void heroesevolved$slowTravel(LivingEntity self, Vec3 input, Operation<Void> original) {
        if (self instanceof Player player) PlayerTimeSlow.travel(player, () -> original.call(self, input));
        else original.call(self, input);
    }

    @ModifyReturnValue(method = "getCurrentSwingDuration", at = @At("RETURN"))
    private int heroesevolved$slowSwing(int ticks) {
        return (Object) this instanceof Player player ? PlayerTimeSlow.stretch(player, ticks) : ticks;
    }

    @Inject(method = "updateUsingItem", at = @At("HEAD"), cancellable = true)
    private void heroesevolved$slowItemUse(ItemStack using, CallbackInfo ci) {
        if ((Object) this instanceof Player player && !PlayerTimeSlow.due(player)) ci.cancel();
    }
}
