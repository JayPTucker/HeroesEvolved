package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.aged.AshBodies;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A body Entropy turned to ash leaves a heap of ash, not vanilla's white puff in the middle of it. */
@Mixin(LivingEntity.class)
public abstract class AshPoofMixin {
    @Inject(method = "makePoofParticles", at = @At("HEAD"), cancellable = true)
    private void heroesevolved$onlyAsh(CallbackInfo callback) { if (AshBodies.standsFor((LivingEntity) (Object) this)) callback.cancel(); }
}
