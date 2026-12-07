package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.network.VersionMismatch;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.Map;
import java.util.Set;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.payload.ModdedNetworkQueryComponent;
import net.neoforged.neoforge.network.payload.ModdedNetworkSetupFailedPayload;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * When a joining client's channels don't match, NeoForge sends it a table of every failed channel. Ours are folded into
 * one plain row naming both builds (VersionMismatch.onServer); other mods' rows pass through. {@code require = 0}: if
 * NeoForge changes this, players see its own table again instead of the game failing to start.
 */
@Mixin(value = NetworkRegistry.class, remap = false)
public abstract class NegotiationFailureMixin {
    @WrapOperation(
        method = "initializeNeoForgeConnection(Lnet/minecraft/network/protocol/configuration/ServerConfigurationPacketListener;Ljava/util/Map;)V",
        at = @At(value = "NEW", target = "(Ljava/util/Map;)Lnet/neoforged/neoforge/network/payload/ModdedNetworkSetupFailedPayload;"),
        require = 0
    )
    private static ModdedNetworkSetupFailedPayload heroes$explainMismatch(
        Map<ResourceLocation, Component> failures,
        Operation<ModdedNetworkSetupFailedPayload> original,
        @Local(argsOnly = true) Map<ConnectionProtocol, Set<ModdedNetworkQueryComponent>> clientChannels
    ) {
        Map<ResourceLocation, Component> explained = failures;
        try {
            explained = VersionMismatch.onServer(failures, VersionMismatch.clientNetwork(clientChannels));
        } catch (RuntimeException e) {
            explained = failures;
        }
        return original.call(explained);
    }
}
