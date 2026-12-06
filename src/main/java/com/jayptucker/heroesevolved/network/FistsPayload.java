package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * A player's fists are up for {@code ticks}: whatever their hands hold that isn't a weapon is not drawn (see
 * {@code combat/Fists}). Sent to the player and everyone tracking them.
 */
public record FistsPayload(int entityId, int ticks) implements CustomPacketPayload {
    public static final Type<FistsPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "fists"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FistsPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, FistsPayload::entityId,
            ByteBufCodecs.VAR_INT, FistsPayload::ticks,
            FistsPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(FistsPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientFists.raise(payload.entityId(), payload.ticks()));
    }
}
