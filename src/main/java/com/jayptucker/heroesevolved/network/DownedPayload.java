package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * A downed player ({@code capture/Downed}), to them and to everyone who sees them: ticks before they bleed out, or 0 when
 * they are up again. Every client needs it to draw them crawling: a forced pose set on the server never reaches a client.
 */
public record DownedPayload(int entity, int left) implements CustomPacketPayload {
    public static final Type<DownedPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "downed"));
    public static final StreamCodec<ByteBuf, DownedPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DownedPayload::entity,
            ByteBufCodecs.VAR_INT, DownedPayload::left,
            DownedPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(DownedPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.CuffsClient.downed(payload));
    }
}
