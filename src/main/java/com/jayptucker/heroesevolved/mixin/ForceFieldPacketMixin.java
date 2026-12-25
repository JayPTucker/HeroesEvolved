package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.forcefield.Act;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.network.PacketListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketUtils;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.thread.BlockableEventLoop;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Whatever a player's game asks for, a blow, an item used, a button, is their turn while the server does it ({@link Act}). */
@Mixin(PacketUtils.class)
public abstract class ForceFieldPacketMixin {
    @WrapOperation(method = "ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/util/thread/BlockableEventLoop;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/thread/BlockableEventLoop;executeIfPossible(Ljava/lang/Runnable;)V"))
    private static void heroesevolved$theirTurn(BlockableEventLoop<?> loop, Runnable handle, Operation<Void> original, Packet<?> packet, PacketListener listener) {
        original.call(loop, listener instanceof ServerGamePacketListenerImpl theirs ? (Runnable) () -> Act.by(theirs.player, handle) : handle);
    }
}
