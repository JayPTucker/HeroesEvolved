package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.BreachWalkClient;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The eye of someone who has just come through a breach, while it catches up with where their body had to be put. */
@Mixin(Camera.class)
public abstract class BreachCameraMixin {
    @Shadow protected abstract void setPosition(Vec3 pos);
    @Shadow protected abstract void setRotation(float yRot, float xRot);
    @Shadow private Vec3 position;
    @Shadow private float yRot;
    @Shadow private float xRot;

    @Inject(method = "setup", at = @At("TAIL"))
    private void heroesevolved$comeThroughTheDoor(BlockGetter level, Entity entity, boolean detached, boolean thirdPersonReverse,
                                                  float partialTick, CallbackInfo ci) {
        if (TempestCamera.shot(partialTick) != null) return;
        BreachWalkClient.Shot shot = BreachWalkClient.shot(position, yRot, xRot, detached, partialTick);
        if (shot == null) return;
        setPosition(shot.at());
        setRotation(shot.yaw(), shot.pitch());
    }
}
