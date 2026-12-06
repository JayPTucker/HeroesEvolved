package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.PuppetClient;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A body held with Puppet is walked on its controller's client ({@link PuppetClient}), the way vanilla walks a ridden
 * horse there: it counts as controlled here, so its physics run on this client and the server's position updates stop
 * pulling it back. Client only; the held body is always a client entity, so the server's entities never match.
 */
@Mixin(Entity.class)
public abstract class PuppetDriveMixin {
    @ModifyReturnValue(method = "isControlledByLocalInstance", at = @At("RETURN"))
    private boolean heroes$puppetWalkedHere(boolean controlled) {
        return controlled || PuppetClient.drives((Entity) (Object) this);
    }
}
