package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.newworld.LoadingFall;
import com.jayptucker.heroesevolved.client.newworld.VolumeTitle;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The game builds only the land in view, so whoever falls into the new world looking up at the sky ({@link LoadingFall})
 * would roll over onto land coming in by patches, or never have it at all. While they look up it is picked as if they
 * looked down. And while the volume's title looks down at the ground on its way to the first town, what lies ahead is picked too ({@link
 * VolumeTitle#ahead}), or the town came together house by house as the lens rose to it. Only here, where the land is picked: what else is in view is still asked of the real one. Sodium replaces
 * the method called, not the call, so it is given the same.
 */
@Mixin(LevelRenderer.class)
public abstract class LandBehindMixin {
    @WrapOperation(method = "renderLevel", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/LevelRenderer;setupRender(Lnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/culling/Frustum;ZZ)V"))
    private void heroesEvolved$landBehind(LevelRenderer self, Camera camera, Frustum seen, boolean captured, boolean spectator, Operation<Void> original) {
        original.call(self, camera, VolumeTitle.ahead(camera, LoadingFall.down(camera, seen)), captured, spectator);
    }
}
