package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.MismatchScreens;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientConfigurationPacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * NeoForge answers a failed channel negotiation with its channel table (ModMismatchDisconnectedScreen); when Heroes
 * Evolved's channels are in it, the player reads our plain message instead (client.MismatchScreens).
 */
@Mixin(ClientConfigurationPacketListenerImpl.class)
public abstract class MismatchScreenMixin {
    @ModifyReturnValue(method = "createDisconnectScreen", at = @At("RETURN"), require = 0)
    private Screen heroes$explainMismatch(Screen screen) {
        return MismatchScreens.explain(screen);
    }
}
