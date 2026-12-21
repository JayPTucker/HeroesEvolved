package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * The solar flare as one client needs it (flare/SolarFlare): how far it has come and how long it takes, in ticks of the
 * world's day (a length of 0: no flare), this player's heat gauge, whether the sun flares now (its start), and how far
 * the land has gone (flare/FlareGeometry.swelter: the client draws open water boiling from it).
 */
public record FlarePayload(long elapsed, long length, float heat, boolean flash, float swelter) implements CustomPacketPayload {
    public static final Type<FlarePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "flare"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FlarePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, FlarePayload::elapsed, ByteBufCodecs.VAR_LONG, FlarePayload::length,
            ByteBufCodecs.FLOAT, FlarePayload::heat, ByteBufCodecs.BOOL, FlarePayload::flash, ByteBufCodecs.FLOAT, FlarePayload::swelter,
            FlarePayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(FlarePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.FlareClient.set(payload.elapsed, payload.length, payload.heat, payload.flash, payload.swelter));
    }
}
