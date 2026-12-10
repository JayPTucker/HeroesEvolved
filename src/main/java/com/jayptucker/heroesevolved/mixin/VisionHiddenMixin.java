package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.vibe.VibeVisions;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A viber walking in a vision is sent to nobody else (Trello #278), as a spectator was: the people there must not see
 * them (the hologram, from Power Level 12, is how they are shown). Their own client still has them.
 */
@Mixin(ServerPlayer.class)
public abstract class VisionHiddenMixin {
    @ModifyReturnValue(method = "broadcastToPlayer", at = @At("RETURN"))
    private boolean heroes$hiddenInVision(boolean shown, ServerPlayer viewer) {
        return shown && ((Object) this == viewer || !VibeVisions.ghost((ServerPlayer) (Object) this));
    }
}
