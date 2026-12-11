package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.gui.HudRoom;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * FTB Ultimine's info panel (the block count and the shape, shown while its key is held) sits in the top-left corner
 * by default ({@code overlay_pos: "top_left"}, inset 2), over our ability keys, and it draws after every HUD layer, so
 * it covered them. Its one move to the panel's corner ({@code renderGameOverlay}'s only {@code translate}) now goes
 * below our keys and rings when it would start inside them ({@code gui/HudRoom.belowKeys}); a corner set elsewhere is
 * left alone. Applied only when FTB Ultimine is installed ({@code HeroesMixinPlugin}), and {@code require = 0}, so a
 * version that draws differently just keeps its own spot.
 */
@Mixin(targets = "dev.ftb.mods.ftbultimine.client.FTBUltimineClient", remap = false)
public abstract class UltimineHudMixin {
    @WrapOperation(method = "renderGameOverlay",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V"),
            require = 0)
    private void heroes$clearKeys(PoseStack pose, float x, float y, float z, Operation<Void> original) {
        float moved = y;
        try {
            moved = (float) HudRoom.belowKeys(x, y);
        } catch (RuntimeException broken) {
            // Never let our layout stop their HUD.
        }
        original.call(pose, x, moved, z);
    }
}
