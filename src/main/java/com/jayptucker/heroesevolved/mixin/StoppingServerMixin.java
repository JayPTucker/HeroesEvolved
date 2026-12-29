package com.jayptucker.heroesevolved.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.Util;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerChunkCache;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.BooleanSupplier;

/**
 * A server that stops while land is still being made could stop for ever, at "Saving worlds". Vanilla empties its queue of chunks to put away
 * in one go there, and a chunk that still waits for its neighbour goes to the back of the same queue, while the neighbour waits for this
 * very thread to do its last step. So it gets a moment at a time: what is ready is put away, the neighbour's step is done, and round again.
 */
@Mixin(MinecraftServer.class)
public abstract class StoppingServerMixin {
    @WrapOperation(method = "stopServer", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerChunkCache;tick(Ljava/util/function/BooleanSupplier;Z)V"))
    private void heroesEvolved$aMomentAtATime(ServerChunkCache chunks, BooleanSupplier time, boolean tickChunks, Operation<Void> tick) {
        long until = Util.getMillis() + 20;
        tick.call(chunks, (BooleanSupplier) () -> time.getAsBoolean() && Util.getMillis() < until, tickChunks);
    }
}
