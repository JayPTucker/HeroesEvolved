package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.newworld.LandfallClient;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * {@link LandBelowMixin} for Sodium, whose section graph has the same rule: nothing more than a render distance up or down
 * from the camera is drawn, so the land under someone falling into the new world was missing until they were nearly on it.
 * While you fall, how far down it lies doesn't count. Applied only when Sodium is installed ({@link HeroesMixinPlugin});
 * a Sodium that asks some other way just keeps its own limit ({@code require = 0}).
 */
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.occlusion.OcclusionCuller", remap = false)
public abstract class LandBelowSodiumMixin {
    @ModifyExpressionValue(method = "isWithinRenderDistance", at = @At(value = "INVOKE", target = "Ljava/lang/Math;abs(F)F"), require = 0)
    private static float heroesEvolved$landBelow(float down) { return LandfallClient.falling() ? 0 : down; }
}
