package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.BodyMotion;
import com.jayptucker.heroesevolved.client.LeaningModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lets powers pose the body after vanilla has finished, and first puts back what vanilla never resets. */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin implements LeaningModel {
    @Shadow @Final private boolean slim;
    @Unique private Lean heroesevolved$lean;
    @Unique private boolean heroesevolved$bent;

    @Override public Lean heroes$lean() { return heroesevolved$lean; }

    @Override public void heroes$lean(Lean lean) {
        heroesevolved$lean = lean;
        if (lean != null) heroesevolved$bent = true;
    }

    @Override public boolean heroes$slim() { return slim; }

    @Override public boolean heroes$bent() { return heroesevolved$bent; }

    @Inject(
            method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",
            at = @At("HEAD")
    )
    private void heroesevolved$beforePose(
            LivingEntity entity,
            float limbSwing,
            float limbSwingAmount,
            float ageInTicks,
            float netHeadYaw,
            float headPitch,
            CallbackInfo callback
    ) {
        BodyMotion.before((PlayerModel<?>) (Object) this);
    }

    @Inject(
            method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",
            at = @At("TAIL")
    )
    private void heroesevolved$applyPowerArmPose(
            LivingEntity entity,
            float limbSwing,
            float limbSwingAmount,
            float ageInTicks,
            float netHeadYaw,
            float headPitch,
            CallbackInfo callback
    ) {
        BodyMotion.after((PlayerModel<?>) (Object) this, entity, limbSwingAmount, ageInTicks);
        com.jayptucker.heroesevolved.client.WornOutClient.shakes((PlayerModel<?>) (Object) this, entity, ageInTicks);
    }
}
