package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * The new world's flare countdown for someone who knows of it (flare/FlareWatch): real milliseconds left and in all, and
 * whether they have only now found out, and whether the clock is standing still. {@link #NONE} for anyone who doesn't know.
 */
public record FlareWatchPayload(long remaining, long length, boolean fresh, boolean still) implements CustomPacketPayload {
    public static final FlareWatchPayload NONE = new FlareWatchPayload(0, 0, false, false);
    public static final Type<FlareWatchPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "flare_watch"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FlareWatchPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, FlareWatchPayload::remaining, ByteBufCodecs.VAR_LONG, FlareWatchPayload::length,
            ByteBufCodecs.BOOL, FlareWatchPayload::fresh, ByteBufCodecs.BOOL, FlareWatchPayload::still, FlareWatchPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(FlareWatchPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.FlareWatchClient.set(payload.remaining, payload.length, payload.fresh, payload.still));
    }
}
