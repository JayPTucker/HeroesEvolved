package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** How worn out a player is ({@code reborn/Worn}): {@code stage} 0 well, 1 the first day of it, 2 the second. */
public record WornOutPayload(int entity, int stage) implements CustomPacketPayload {
    public static final Type<WornOutPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "worn_out"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WornOutPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, WornOutPayload::entity, ByteBufCodecs.VAR_INT, WornOutPayload::stage, WornOutPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(WornOutPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.WornOutClient.set(payload.entity(), payload.stage()));
    }
}
