package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.compat.ragdoll.RagdollLink;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.RelativeMovement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Set;

/**
 * A player the server puts somewhere (a scene, a command, a wall that won't have them) hasn't crashed into anything. Ragdoll
 * Reactions reads a step of a few blocks in one tick as a blow, and threw them off the spot the scene had put them on.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class PutSomewhereMixin {
    @Shadow public ServerPlayer player;

    @Inject(method = "teleport(DDDFFLjava/util/Set;)V", at = @At("HEAD"))
    private void heroesevolved$noCrash(double x, double y, double z, float yaw, float pitch, Set<RelativeMovement> relative, CallbackInfo ci) {
        if (player.distanceToSqr(x, y, z) > 1) RagdollLink.ownMove(player, RagdollLink.PUT);
    }
}
