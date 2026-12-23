package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * A client has seen (or skipped) the part of the plunge it was showing (client/hole/PlungeFilm): falling through space, or
 * the Dragon speaking. Once everyone has, the next begins (endportal/Plunge). It says nothing else and changes nothing by
 * itself; the server goes on without it after a while.
 */
public record PlungeSeenPayload() implements CustomPacketPayload {
    public static final PlungeSeenPayload INSTANCE = new PlungeSeenPayload();
    public static final Type<PlungeSeenPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "plunge_seen"));
    public static final StreamCodec<ByteBuf, PlungeSeenPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(PlungeSeenPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer p) com.jayptucker.heroesevolved.endportal.Plunge.seen(p);
        });
    }
}
