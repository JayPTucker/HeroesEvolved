package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.ClientFields;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The server has put this player somewhere: on whichever side of a force field that is, there they are ({@link ClientFields#placed}). */
@Mixin(ClientPacketListener.class)
public abstract class ForceFieldPlacedMixin {
    @Inject(method = "handleMovePlayer", at = @At("TAIL"))
    private void heroesevolved$placed(ClientboundPlayerPositionPacket packet, CallbackInfo ci) { ClientFields.placed(); }
}
