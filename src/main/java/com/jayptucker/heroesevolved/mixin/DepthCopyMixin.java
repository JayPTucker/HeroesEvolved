package com.jayptucker.heroesevolved.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Depth only copies between targets laid out alike. A window onto another place ({@code BreachViewClient}, {@code OldLandView})
 * gives the frame a stencil, and it keeps it; a mod that copies the frame's depth into a target of its own every frame (Weather
 * Glass does four times, whenever it rains) then copied nothing, and the driver wrote each failure in the log: 84,000 lines in one
 * evening. So whatever copies from a target with a stencil is given one first, once. First in line, before other mods' own ways
 * of copying (Veil, Sodium).
 */
@Mixin(value = RenderTarget.class, priority = 500)
abstract class DepthCopyMixin {
    @Inject(method = "copyDepthFrom", at = @At("HEAD"), require = 0)
    private void heroes$alike(RenderTarget from, CallbackInfo info) {
        RenderTarget self = (RenderTarget) (Object) this;
        if (self != from && self.useDepth && from.isStencilEnabled() && !self.isStencilEnabled()) self.enableStencil();
    }
}
