package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.TitleMenu;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.PanoramaRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The menus outside a world look at places on the title screen's Earth, not at the game's panorama. */
@Mixin(Screen.class)
public abstract class MenuSkyMixin {
    @WrapWithCondition(method = "renderPanorama", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/PanoramaRenderer;render(Lnet/minecraft/client/gui/GuiGraphics;IIFF)V"))
    private boolean heroesEvolved$menuSky(PanoramaRenderer panorama, GuiGraphics graphics, int width, int height, float fade, float partialTick) {
        return !TitleMenu.behind(graphics, (Screen) (Object) this);
    }

    @WrapWithCondition(method = "renderBlurredBackground", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GameRenderer;processBlurEffect(F)V"))
    private boolean heroesEvolved$menuSkyStaysClear(GameRenderer renderer, float partialTick) {
        return !TitleMenu.stayClear((Screen) (Object) this);
    }
}
