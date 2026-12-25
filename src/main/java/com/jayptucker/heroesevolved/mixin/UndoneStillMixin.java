package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.hole.UndoneFilm;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * While the ending that is undone throws this client's player the length of the island and back (client/hole/UndoneFilm), the
 * server isn't told: they have been standing on their mark from first to last, which is where the film leaves them.
 */
@Mixin(LocalPlayer.class)
public abstract class UndoneStillMixin {
    @Inject(method = "sendPosition", at = @At("HEAD"), cancellable = true)
    private void heroesevolved$still(CallbackInfo callback) { if (UndoneFilm.holds()) callback.cancel(); }
}
