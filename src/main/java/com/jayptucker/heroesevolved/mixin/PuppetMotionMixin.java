package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.PuppetClient;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The server's motion updates for a body walked here with Puppet would echo the body's own velocity back a few ticks
 * late and drag it; the server sends what actually pushed it instead ({@code PuppetCorrectionPayload.IMPULSE}).
 */
@Mixin(ClientPacketListener.class)
public abstract class PuppetMotionMixin {
    @WrapOperation(method = "handleSetEntityMotion", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;lerpMotion(DDD)V"))
    private void heroes$keepPuppetMotion(Entity entity, double x, double y, double z, Operation<Void> original) {
        if (!PuppetClient.drives(entity)) original.call(entity, x, y, z);
    }
}
