package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.FilmClock;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.multiplayer.ClientLevel;
import net.neoforged.neoforge.network.handlers.ClientPayloadHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The same as {@link FilmClockMixin} for the packet a NeoForge server really sends: its own, in place of vanilla's, to every
 * client that knows it. With only vanilla's watched, no correction was ever heard of and every film still leapt.
 */
@Mixin(value = ClientPayloadHandler.class, remap = false)
public abstract class FilmClockPayloadMixin {
    @WrapOperation(method = "handle(Lnet/neoforged/neoforge/network/payload/ClientboundCustomSetTimePayload;Lnet/neoforged/neoforge/network/handling/IPayloadContext;)V",
            require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;setGameTime(J)V"))
    private static void heroes$set(ClientLevel level, long time, Operation<Void> original) {
        FilmClock.set(level, level.getGameTime(), time);
        original.call(level, time);
    }
}
