package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * The new world's sun is struck (flare/SunStrike): {@code bang} is the level's tick everything of it is counted from
 * ({@code flare/StrikeGeometry}), which may still be to come. Not {@code on}: it is called off, and the sky is as the flare says.
 */
public record SunStrikePayload(boolean on, long bang) implements CustomPacketPayload {
    public static final SunStrikePayload OFF = new SunStrikePayload(false, 0);
    public static final Type<SunStrikePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "sun_strike"));
    public static final StreamCodec<ByteBuf, SunStrikePayload> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, SunStrikePayload::on, ByteBufCodecs.VAR_LONG, SunStrikePayload::bang, SunStrikePayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(SunStrikePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.StrikeClient.told(payload));
    }
}
