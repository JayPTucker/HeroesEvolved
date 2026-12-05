package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.time.TimeVeil;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Every sound the server plays near players, and every block's break (its sound and dust), goes out through
 * {@code PlayerList.broadcast}, named after the player who made it when one did. While time is slowed or stopped, those
 * caught in it are skipped for what someone moving in time does ({@link TimeVeil#unheard}); everyone else still gets it.
 * <p>
 * Priority 1100: Sable overwrites {@code broadcast} (to measure distance to its moving ships) at the default 1000, and
 * Mixin refuses to inject into a method another mixin has overwritten unless the injector's priority is higher, so at
 * 1000 this stopped the game from loading in any pack with Sable (All the Mods 10 + Aeronautics, December 2026).
 * Sable's body still sends each packet through {@code connection.send}, so the wrap finds the same call in either.
 */
@Mixin(value = PlayerList.class, priority = 1100)
public abstract class TemporalSoundMixin {
    @WrapWithCondition(method = "broadcast(Lnet/minecraft/world/entity/player/Player;DDDDLnet/minecraft/resources/ResourceKey;Lnet/minecraft/network/protocol/Packet;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;send(Lnet/minecraft/network/protocol/Packet;)V"))
    private boolean heroesevolved$unheard(ServerGamePacketListenerImpl listener, Packet<?> packet,
                                          @Local(argsOnly = true) Player source,
                                          @Local(argsOnly = true, ordinal = 0) double x,
                                          @Local(argsOnly = true, ordinal = 1) double y,
                                          @Local(argsOnly = true, ordinal = 2) double z) {
        if (!(packet instanceof ClientboundSoundPacket || packet instanceof ClientboundSoundEntityPacket
                || packet instanceof ClientboundLevelEventPacket)) return true;
        return !TimeVeil.unheard(listener.player, source, new Vec3(x, y, z));
    }
}
