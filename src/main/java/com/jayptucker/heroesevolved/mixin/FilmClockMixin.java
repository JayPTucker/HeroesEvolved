package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.FilmClock;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** How far the server's word on the time moves this client's clock, for the films' ({@link FilmClock}), which must not leap with it. */
@Mixin(ClientPacketListener.class)
public abstract class FilmClockMixin {
    // Without it films only leap as they always did, so another mod's hand in here must not stop the game.
    @WrapOperation(method = "handleSetTime", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;setGameTime(J)V"))
    private void heroes$set(ClientLevel level, long time, Operation<Void> original) {
        FilmClock.set(level, level.getGameTime(), time);
        original.call(level, time);
    }
}
