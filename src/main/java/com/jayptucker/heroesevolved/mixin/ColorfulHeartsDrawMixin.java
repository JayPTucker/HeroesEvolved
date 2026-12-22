package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.SteelHeartsHud;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/**
 * The sword's steel in Colorful Hearts' bar, as each heart is drawn (it says so itself, to its own event, with where). It
 * keeps to ten hearts and lays a second ten over them in another colour, so past ten the steel stands in a living heart.
 * Applied only when it is installed; {@code require = 0} (see {@link ColorfulHeartsMaxMixin}).
 */
@Mixin(targets = "terrails.colorfulhearts.render.HeartRenderer", remap = false)
public abstract class ColorfulHeartsDrawMixin {
    @WrapOperation(method = "renderPlayerHearts", require = 0, at = @At(value = "INVOKE",
            target = "Lterrails/colorfulhearts/PlatformProxy;singleRenderEvent(Lterrails/colorfulhearts/api/heart/drawing/Heart;Lnet/minecraft/client/gui/GuiGraphics;IIIZZZ)V"))
    private void heroes$steel(@Coerce Object proxy, @Coerce Object heart, GuiGraphics g, int index, int x, int y, boolean hardcore, boolean blinking, boolean blinkingHeart,
            Operation<Void> original, @Local(argsOnly = true) Player player, @Local(argsOnly = true, ordinal = 2) int max) {
        SteelHeartsHud.draw(g, player, index, Math.min(10, (max + 1) / 2), x, y, max > 20);
        original.call(proxy, heart, g, index, x, y, hardcore, blinking, blinkingHeart);
    }
}
