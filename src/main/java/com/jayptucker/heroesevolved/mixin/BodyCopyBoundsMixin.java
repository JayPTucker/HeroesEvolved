package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.effects.setpiece.BodyCopies;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A set piece's copies of a body (client/effects/setpiece/BodyCopies: a foe carried nine blocks up by Earthfall, a
 * speedster's selves stepping out of doors round a foe) are drawn from that body's own render call, which the game skips
 * when the body's own box is out of view: the copies in view went with it. While a body has copies, it counts as seen
 * when any of them is.
 */
@Mixin(EntityRenderDispatcher.class)
abstract class BodyCopyBoundsMixin {
    @Inject(method = "shouldRender", at = @At("RETURN"), cancellable = true)
    private void heroesevolved$includeBodyCopies(Entity entity, Frustum frustum,
            double cameraX, double cameraY, double cameraZ, CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValue() || !(entity instanceof LivingEntity living) || !entity.shouldRender(cameraX, cameraY, cameraZ)) return;
        AABB copies = BodyCopies.bounds(living);
        if (copies != null && frustum.isVisible(copies)) result.setReturnValue(true);
    }
}
