package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.SteelHeartsHud;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Colorful Hearts draws the health bar in place of the game's: it too lays the bar out with the hearts the blade took
 * ({@link SteelHeartsMixin}). Applied only when it is installed ({@code HeroesMixinPlugin}); {@code require = 0}, so a
 * version that asks differently only shows eight.
 */
@Mixin(targets = "terrails.colorfulhearts.neoforge.render.RenderEventHandler", remap = false)
public abstract class ColorfulHeartsMaxMixin {
    @ModifyExpressionValue(method = "renderHearts", require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getAttributeValue(Lnet/minecraft/core/Holder;)D"))
    private double heroes$withTheLostHearts(double max, @Local Player player) { return SteelHeartsHud.whole(player, max); }
}
