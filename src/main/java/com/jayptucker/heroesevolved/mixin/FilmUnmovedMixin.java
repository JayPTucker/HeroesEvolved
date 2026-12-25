package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.effects.intro.MomentFilm;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Nobody is shoved off their mark in a film. The others are still on their way to theirs as it begins, through this player as often as
 * not, and the game pushes two bodies apart that are in each other's way: they stood up to half a block off for the rest of it.
 */
@Mixin(LivingEntity.class)
public abstract class FilmUnmovedMixin {
    @ModifyReturnValue(method = "isPushable", at = @At("RETURN"))
    private boolean heroesevolved$stays(boolean pushed) { return pushed && !((Object) this instanceof LocalPlayer && MomentFilm.playing()); }
}
