package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.SteelHeartsHud;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The bearer of Hiro's blade has two hearts fewer, and the game's bar shows them all the same: laid out as if they were
 * there, with the sword's steel in the last two ({@link SteelHeartsHud}). {@code require = 0}: where another mod has
 * changed the bar, it only shows eight.
 */
@Mixin(Gui.class)
public abstract class SteelHeartsMixin {
    @ModifyExpressionValue(method = "renderHealthLevel", require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getAttributeValue(Lnet/minecraft/core/Holder;)D"))
    private double heroes$withTheLostHearts(double max, @Local Player player) { return SteelHeartsHud.whole(player, max); }

    /** The container is drawn first of each heart's layers; the two last are never full, so nothing goes over the steel. */
    @WrapOperation(method = "renderHearts", require = 0, at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/client/gui/Gui;renderHeart(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/gui/Gui$HeartType;IIZZZ)V"))
    private void heroes$steel(Gui gui, GuiGraphics g, Gui.HeartType type, int x, int y, boolean hardcore, boolean blinking, boolean half, Operation<Void> original,
            @Local(argsOnly = true) Player player, @Local(ordinal = 7) int hearts, @Local(ordinal = 10) int index) {
        original.call(gui, g, type, x, y, hardcore, blinking, half);
        SteelHeartsHud.draw(g, player, index, hearts, x, y, false);
    }
}
