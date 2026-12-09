package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** To a downed player ({@code capture/Downed}): ticks before they bleed out, or 0 when they are up again. */
public record DownedPayload(int left) implements CustomPacketPayload {
    public static final Type<DownedPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "downed"));
    public static final StreamCodec<ByteBuf, DownedPayload> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(DownedPayload::new, DownedPayload::left);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(DownedPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.capture.Downed.CLIENT_LEFT[0] = payload.left);
    }
}
