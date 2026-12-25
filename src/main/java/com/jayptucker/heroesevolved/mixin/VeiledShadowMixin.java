package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.effects.TimeVeilClient;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelReader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A caster moving faster than time leaves no shadow where they really are; only their stand-in is seen. Nor does a
 * body a set piece has hidden (client/effects/setpiece/BodyCopies): a speedster gone into a breach, a flier drawn on
 * their dive. Nor does a Redshift past red. A Duplicator who is
 * waking up is drawn in two places, and neither is where they stand.
 */
@Mixin(EntityRenderDispatcher.class)
public abstract class VeiledShadowMixin {
    @Inject(method = "renderShadow", at = @At("HEAD"), cancellable = true)
    private static void heroesevolved$noShadow(PoseStack pose, MultiBufferSource buffers, Entity entity, float weight, float partialTick,
                                              LevelReader level, float size, CallbackInfo ci) {
        if (TimeVeilClient.hidden(entity) || com.jayptucker.heroesevolved.client.effects.setpiece.BodyCopies.hidden(entity)
                || com.jayptucker.heroesevolved.client.RedshiftLayer.unseen(entity)
                || com.jayptucker.heroesevolved.client.effects.setpiece.ShadeBody.throwsItsOwn(entity)
                || com.jayptucker.heroesevolved.client.DuplicationPoses.apart(entity)) ci.cancel();
    }
}
