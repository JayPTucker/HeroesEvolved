package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.effects.Careful;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.client.effects.setpiece.MirageBody;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Somebody with Mirage is drawn in level slices that don't quite line up ({@link MirageBody#sliced}): every layer they wear, whatever
 * drew it. And while a cutscene is on, whoever is in it is drawn {@link Careful}ly: from outside, in poses and light of its own, with
 * whatever other mods have hung on them.
 */
@Mixin(LevelRenderer.class)
public abstract class MirageSliceMixin {
    @WrapOperation(method = "renderEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/EntityRenderDispatcher;render(Lnet/minecraft/world/entity/Entity;DDDFFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"))
    private void heroesEvolved$slice(EntityRenderDispatcher drawing, Entity entity, double x, double y, double z, float yaw, float partial, PoseStack pose,
                                     MultiBufferSource buffers, int light, Operation<Void> original) {
        if (TempestCamera.filming()) Careful.draw(entity, pose, buffers, to -> original.call(drawing, entity, x, y, z, yaw, partial, pose, MirageBody.sliced(entity, partial, to), light));
        else original.call(drawing, entity, x, y, z, yaw, partial, pose, MirageBody.sliced(entity, partial, buffers), light);
    }
}
