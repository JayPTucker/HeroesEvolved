package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.BodyVisuals;
import com.jayptucker.heroesevolved.client.LaidFlatClient;
import com.jayptucker.heroesevolved.client.newworld.VolumeTitle;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Someone lying flat measures a fifth of a block every way, and the game draws a thing only within 64 times its size
 * (13 blocks at a render distance of 8) and while that box is in view: the player in the crater was gone from the volume's
 * title, seen from over the trees (December 22, 2026). A body we laid flat is drawn as far as one on its feet, and while
 * any of it is in view. So is one Regeneration has down: a friend has to be able to find them.
 */
@Mixin(EntityRenderDispatcher.class)
abstract class LaidFlatBoundsMixin {
    @Inject(method = "shouldRender", at = @At("RETURN"), cancellable = true)
    private void heroesevolved$includeAllOfABodyLaidFlat(Entity entity, Frustum frustum,
            double cameraX, double cameraY, double cameraZ, CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValue() || !(entity instanceof Player player) || !player.hasPose(Pose.SLEEPING)
                || !LaidFlatClient.flat(player) && !VolumeTitle.sprawled(player) && !BodyVisuals.downed(player)) return;
        double far = 64 * 1.8 * Entity.getViewScale();
        if (entity.distanceToSqr(cameraX, cameraY, cameraZ) < far * far && frustum.isVisible(entity.getBoundingBox().inflate(1.9, .5, 1.9))) result.setReturnValue(true);
    }
}
