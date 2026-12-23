package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.town.Downstairs;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * A pick that strikes a block is answered with what is really there: for the rooms under the first town's lab, with the
 * earth their game was told of ({@link Downstairs}), as the whole chunk was ({@link VeiledChunkMixin}).
 */
@Mixin(ServerCommonPacketListenerImpl.class)
public abstract class VeiledUpdateMixin {
    @ModifyVariable(method = "send(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketSendListener;)V", at = @At("HEAD"), argsOnly = true)
    private Packet<?> heroesevolved$veiled(Packet<?> packet) {
        if (!(packet instanceof ClientboundBlockUpdatePacket update) || !((Object) this instanceof ServerGamePacketListenerImpl game)) return packet;
        BlockState told = Downstairs.sent(game.player.level(), update.getPos(), update.getBlockState());
        return told == update.getBlockState() ? packet : new ClientboundBlockUpdatePacket(update.getPos(), told);
    }
}
