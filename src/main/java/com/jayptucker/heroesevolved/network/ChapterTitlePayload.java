package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * One of the first volume's chapter titles plays on this screen (cutscene/ChapterTitles; client/effects/ChapterFilm):
 * {@code chapter} is its place in {@code ChapterTitles.Chapter} (-1: none, whatever plays stops), {@code began} the level's
 * tick it began on ({@link #STAND_BY}: not yet, it waits for every one of them to have loaded), and {@code count} how many stand
 * in it, which is what its move is laid past.
 */
public record ChapterTitlePayload(int chapter, long began, int count) implements CustomPacketPayload {
    public static final long STAND_BY = -1;
    public static final ChapterTitlePayload STOP = new ChapterTitlePayload(-1, 0, 0);
    public static final Type<ChapterTitlePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "chapter_title"));
    public static final StreamCodec<ByteBuf, ChapterTitlePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ChapterTitlePayload::chapter, ByteBufCodecs.VAR_LONG, ChapterTitlePayload::began,
            ByteBufCodecs.VAR_INT, ChapterTitlePayload::count, ChapterTitlePayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(ChapterTitlePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.effects.ChapterFilm.told(payload));
    }
}
