package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.ComboClient;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The colours of {@code ForcedGlowMixin}'s outlines, whatever team the entity is on. The outline shader reads its
 * colour from {@code getTeamColor}; on the client only (a client mixin), and only for an entity this player sees lit.
 */
@Mixin(Entity.class)
public abstract class GlowColourMixin {
    @Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
    private void heroesevolved$glowColour(CallbackInfoReturnable<Integer> cir) {
        Entity self = (Entity) (Object) this;
        if (com.jayptucker.heroesevolved.client.ClientGodMode.enabled(self.getUUID())) cir.setReturnValue(0xFFD700);
        else if (self.level().isClientSide && ComboClient.outlined(self)) cir.setReturnValue(ComboClient.GLOW);
        // An overcharged telepath hears every mind near (Power Amplification): outlined in red.
        else if (self.level().isClientSide && com.jayptucker.heroesevolved.client.ClientAmp.sees(self)) cir.setReturnValue(com.jayptucker.heroesevolved.client.ClientAmp.OUTLINE);
        // Doppler (Redshift): teal while it comes, red while it goes.
        else if (self.level().isClientSide && com.jayptucker.heroesevolved.client.ClientDoppler.sees(self)) cir.setReturnValue(com.jayptucker.heroesevolved.client.ClientDoppler.colour(self));
        // Geiger (Induced Radioactivity): sick green, whoever has a dose.
        else if (self.level().isClientSide && com.jayptucker.heroesevolved.client.ClientGeiger.sees(self)) cir.setReturnValue(com.jayptucker.heroesevolved.client.ClientGeiger.COLOUR);
    }
}
