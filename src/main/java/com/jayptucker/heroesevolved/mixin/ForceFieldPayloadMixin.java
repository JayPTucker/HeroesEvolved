package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.forcefield.Act;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.network.protocol.common.ServerCommonPacketListener;
import net.neoforged.neoforge.network.handling.ServerPayloadContext;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.function.Supplier;

/** The same for the packets of every mod, ours too: a spell's key, a gun's trigger, a power ({@link Act}). */
@Mixin(value = ServerPayloadContext.class, remap = false)
public abstract class ForceFieldPayloadMixin {
    @Shadow @Final private ServerCommonPacketListener listener;

    @ModifyVariable(method = "enqueueWork(Ljava/lang/Runnable;)Ljava/util/concurrent/CompletableFuture;", at = @At("HEAD"), argsOnly = true)
    private Runnable heroesevolved$theirTurn(Runnable work) {
        return listener instanceof ServerGamePacketListenerImpl theirs ? () -> { Act.uses(theirs.player, work); Act.by(theirs.player, work); } : work;
    }
    @ModifyVariable(method = "enqueueWork(Ljava/util/function/Supplier;)Ljava/util/concurrent/CompletableFuture;", at = @At("HEAD"), argsOnly = true)
    private Supplier<?> heroesevolved$theirTurn(Supplier<?> work) {
        if (!(listener instanceof ServerGamePacketListenerImpl theirs)) return work;
        return () -> {
            Object[] made = {null};
            Act.uses(theirs.player, work);
            Act.by(theirs.player, () -> made[0] = work.get());
            return made[0];
        };
    }
}
