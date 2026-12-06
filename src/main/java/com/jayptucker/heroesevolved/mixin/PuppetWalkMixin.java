package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.PuppetClient;
import net.minecraft.client.player.RemotePlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Another player's body on this client only follows the server; held with Puppet, it is walked here after its tick. */
@Mixin(RemotePlayer.class)
public abstract class PuppetWalkMixin {
    @Inject(method = "aiStep", at = @At("TAIL"))
    private void heroes$walkHeldPlayer(CallbackInfo ci) {
        PuppetClient.walkPlayer((RemotePlayer) (Object) this);
    }
}
