package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.client.newworld.VolumeTitle;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Vanilla centres the grid of sections it draws on the player, not the camera. While one of our own shots holds the view
 * ({@link TempestCamera#placed()}), it is centred on the camera instead, or a shot far from where the player stands is
 * drawn over nothing: the Last Day's film looks at Ted two hundred blocks from the hall, and his street drew 0 sections
 * though every block of it was on the client. Only the grid's centre changes; the blocks it draws are whatever the client
 * holds ({@code story/prologue/FilmChunks} sends them). The volume's title has it further on, toward the town it is
 * going to ({@link VolumeTitle#drawn}, and {@link LandBelowMixin} for how far out from there is drawn).
 * <p>
 * Left out when Sodium or Embeddium is installed ({@link HeroesMixinPlugin}): they overwrite {@code setupRender} with a
 * section graph that already searches outward from the camera, and Mixin refuses to inject into an overwritten method,
 * so this stopped the game at launch in any pack with Sodium (December 2026).
 */
@Mixin(LevelRenderer.class)
public abstract class CameraSectionsMixin {
    @ModifyExpressionValue(method = "setupRender", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;getX()D"))
    private double heroesEvolved$sectionsX(double own, @Local(argsOnly = true) Camera camera) {
        return TempestCamera.placed() ? VolumeTitle.drawn(camera.getPosition()).x : own;
    }

    @ModifyExpressionValue(method = "setupRender", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;getY()D"))
    private double heroesEvolved$sectionsY(double own, @Local(argsOnly = true) Camera camera) {
        return TempestCamera.placed() ? VolumeTitle.drawn(camera.getPosition()).y : own;
    }

    @ModifyExpressionValue(method = "setupRender", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;getZ()D"))
    private double heroesEvolved$sectionsZ(double own, @Local(argsOnly = true) Camera camera) {
        return TempestCamera.placed() ? VolumeTitle.drawn(camera.getPosition()).z : own;
    }
}
