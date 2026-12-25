package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.compat.camera.CameraLink;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Camera Mod remembers whether its viewfinder is up and only asks again while the HUD is drawn, which our films hide: it held
 * its own zoom over theirs to the end. Wherever it reads what it remembers it is told the truth ({@link CameraLink#raised}).
 * Applied only with Camera Mod installed ({@link HeroesMixinPlugin}); {@code require = 0}, so a changed version is left as it is.
 */
@Pseudo
@Mixin(targets = "de.maxhenkel.camera.ClientEvents", remap = false)
public abstract class CameraViewfinderMixin {
    @ModifyExpressionValue(method = {"renderOverlay", "renderHand", "onGuiOpen", "onMouseEvent", "onFOVModifierEvent"},
            at = @At(value = "FIELD", target = "Lde/maxhenkel/camera/ClientEvents;inCameraMode:Z", opcode = Opcodes.GETFIELD), require = 0)
    private boolean heroesevolved$lowered(boolean said) { return CameraLink.raised(said); }
}
