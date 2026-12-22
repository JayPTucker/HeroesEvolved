package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.newworld.LandfallClient;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * {@link LandBelowMixin} for shader packs: a pack hides whatever is farther off than the view distance Iris tells it
 * ({@code far}), so the land under someone falling into the new world was lost in its haze until they were close. While
 * you fall that distance reaches the land's far edge, as our own fog does ({@link LandfallClient#fog}). Applied only when
 * Iris is installed ({@link HeroesMixinPlugin}); an Iris that works it out some other way keeps its own ({@code require = 0}).
 */
@Mixin(targets = "net.irisshaders.iris.uniforms.CameraUniforms", remap = false)
public abstract class LandBelowIrisMixin {
    @ModifyReturnValue(method = "getRenderDistanceInBlocks", at = @At("RETURN"), require = 0)
    private static int heroesEvolved$landBelow(int round) { return LandfallClient.falling() ? Math.round(LandfallClient.seen(round)) : round; }
}
