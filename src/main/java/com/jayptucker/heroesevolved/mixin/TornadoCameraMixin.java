package com.jayptucker.heroesevolved.mixin;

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

/**
 * While you run a Cyclone or Tempest of your own, the view is moved to a spot well back from it. Only the camera
 * moves: your player stays the camera's entity, so it keeps moving, reporting its position, and being drawn.
 */
@Mixin(Camera.class)
public abstract class TornadoCameraMixin {
    @Shadow protected abstract void setPosition(Vec3 pos);
    @Shadow protected abstract void setRotation(float yRot, float xRot);
    @Shadow private boolean detached;

    @Inject(method = "setup", at = @At("TAIL"))
    private void heroesevolved$watchTheTornado(BlockGetter level, Entity entity, boolean detached, boolean thirdPersonReverse,
                                               float partialTick, CallbackInfo ci) {
        TempestCamera.Shot shot = TempestCamera.shot(partialTick);
        TempestCamera.placed(shot != null);
        if (shot == null) {
            // Down on one knee, out of lives (Spent): their own eyes, from there.
            double low = !detached && entity == net.minecraft.client.Minecraft.getInstance().player ? com.jayptucker.heroesevolved.client.SpentClient.low(partialTick) : 0;
            if (low != 0) setPosition(((Camera) (Object) this).getPosition().subtract(0, low, 0));
            return;
        }
        setPosition(shot.at());
        setRotation(shot.yaw(), shot.pitch());
        // Looking out of another body (Puppet, shared sight, another of yourself), your own entranced body is drawn where it stands.
        if (com.jayptucker.heroesevolved.client.effects.PuppetCamera.showsYou()
                || com.jayptucker.heroesevolved.client.ClientShade.showsYou()
                || com.jayptucker.heroesevolved.client.DuplicationClient.eyes() >= 0) detached = true;
    }
}
