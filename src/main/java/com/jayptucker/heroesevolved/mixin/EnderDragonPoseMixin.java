package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.endgame.DragonPose;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The Living Seal's neck and its wingbeat's clock. The neck: arched high for a roar or a breath, drawn low for a bite (endgame/DragonPose). Vanilla only
 * reads this offset to draw the neck, and the pose is only ever set on the client.
 */
@Mixin(EnderDragon.class)
public abstract class EnderDragonPoseMixin {
    @Inject(method = "getHeadPartYOffset", at = @At("RETURN"), cancellable = true)
    private void heroes$neck(int part, double[] spine, double[] parts, CallbackInfoReturnable<Float> ci) {
        EnderDragon dragon = (EnderDragon) (Object) this;
        if (!dragon.level().isClientSide || part >= 6) return;
        DragonPose pose = DragonPose.of(dragon, 0);
        if (pose != null) ci.setReturnValue(ci.getReturnValue() + pose.neck);
    }

    /** The wingbeat's clock, which moves its whole body, all but stops while its wings are held or it stands (DragonPose.calm). */
    @Inject(method = "aiStep", at = @At("TAIL"))
    private void heroes$calm(CallbackInfo ci) {
        EnderDragon dragon = (EnderDragon) (Object) this;
        DragonPose pose = DragonPose.of(dragon, 0);
        if (pose != null) dragon.flapTime = Mth.lerp(pose.calm * (1 - DragonPose.CALM_CLOCK), dragon.flapTime, dragon.oFlapTime);
    }

    /** No sound of wings from wings that don't beat. */
    @Inject(method = "isFlapping", at = @At("HEAD"), cancellable = true)
    private void heroes$quiet(CallbackInfoReturnable<Boolean> ci) {
        DragonPose pose = DragonPose.of((EnderDragon) (Object) this, 0);
        if (pose != null && pose.calm > .5F) ci.setReturnValue(false);
    }
}
