package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * A client has skipped the film of Sylar stepping into the stopped second (client/effects/intro/WakeFilm): once everyone
 * has, his fight begins (time/wayback/WayBackWake). It says nothing else and changes nothing by itself.
 */
public record FilmSkippedPayload() implements CustomPacketPayload {
    public static final FilmSkippedPayload INSTANCE = new FilmSkippedPayload();
    public static final Type<FilmSkippedPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "film_skipped"));
    public static final StreamCodec<ByteBuf, FilmSkippedPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(FilmSkippedPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer p) com.jayptucker.heroesevolved.time.wayback.WayBackWake.skipped(p);
        });
    }
}
