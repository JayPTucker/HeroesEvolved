package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.ComboClient;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Outlines this player alone sees: a foe they and a partner could combo, an overcharged telepath's minds, whatever moves
 * near a Redshift (Doppler), whoever has a dose (Geiger), god mode
 * (the colour is {@code GlowColourMixin}'s).
 */
@Mixin(Minecraft.class)
public abstract class ForcedGlowMixin {
    @Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
    private void heroesevolved$glow(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (com.jayptucker.heroesevolved.client.ClientGodMode.enabled(entity.getUUID()) || ComboClient.outlined(entity)
                || com.jayptucker.heroesevolved.client.ClientAmp.sees(entity) || com.jayptucker.heroesevolved.client.ClientDoppler.sees(entity)
                || com.jayptucker.heroesevolved.client.ClientGeiger.sees(entity)) cir.setReturnValue(true);
    }
}
