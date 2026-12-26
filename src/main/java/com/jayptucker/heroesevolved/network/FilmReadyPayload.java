package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * A client told to stand by for a chapter's title has loaded the world round it (client/effects/ChapterFilm): once
 * everyone's has, its clock starts (cutscene/ChapterTitles). It says nothing else and changes nothing by itself; the server
 * starts without it after a while.
 */
public record FilmReadyPayload() implements CustomPacketPayload {
    public static final FilmReadyPayload INSTANCE = new FilmReadyPayload();
    public static final Type<FilmReadyPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "film_ready"));
    public static final StreamCodec<ByteBuf, FilmReadyPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(FilmReadyPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer p)) return;
            com.jayptucker.heroesevolved.cutscene.ChapterTitles.ready(p);
            com.jayptucker.heroesevolved.reborn.Mending.ready(p);
        });
    }
}
