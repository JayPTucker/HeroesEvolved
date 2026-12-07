package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Player {@code entity}'s body is held flat on the server, or no longer ({@code motion/LaidFlat}). */
public record LaidFlatPayload(int entity, boolean flat) implements CustomPacketPayload {
    public static final Type<LaidFlatPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "laid_flat"));
    public static final StreamCodec<RegistryFriendlyByteBuf, LaidFlatPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, LaidFlatPayload::entity, ByteBufCodecs.BOOL, LaidFlatPayload::flat, LaidFlatPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(LaidFlatPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.LaidFlatClient.set(payload.entity, payload.flat));
    }
}
