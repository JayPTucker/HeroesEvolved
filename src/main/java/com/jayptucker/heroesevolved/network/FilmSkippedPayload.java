package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * A client has skipped the film on its screen: Sylar stepping into the stopped second (client/effects/intro/WakeFilm), or
 * one of the first volume's chapter titles (client/effects/ChapterFilm). Once everyone has, what waits for it goes on
 * (time/wayback/WayBackWake, cutscene/ChapterTitles); or, for a film that is one player's alone, they go on (newworld/Landfall). It says nothing else and changes nothing by itself.
 */
public record FilmSkippedPayload() implements CustomPacketPayload {
    public static final FilmSkippedPayload INSTANCE = new FilmSkippedPayload();
    public static final Type<FilmSkippedPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "film_skipped"));
    public static final StreamCodec<ByteBuf, FilmSkippedPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(FilmSkippedPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer p)) return;
            // (Never both: his film begins long after the title is over.)
            if (com.jayptucker.heroesevolved.newworld.Landfall.watching(p)) com.jayptucker.heroesevolved.newworld.Landfall.skipped(p);
            else if (com.jayptucker.heroesevolved.cutscene.ChapterTitles.watching(p)) com.jayptucker.heroesevolved.cutscene.ChapterTitles.skipped(p);
            else if (com.jayptucker.heroesevolved.reborn.Splinter.watching(p)) com.jayptucker.heroesevolved.reborn.Splinter.skipped(p);
            else if (com.jayptucker.heroesevolved.reborn.Girders.watching(p)) com.jayptucker.heroesevolved.reborn.Girders.skipped(p);
            else if (com.jayptucker.heroesevolved.reborn.Leaving.watching(p)) com.jayptucker.heroesevolved.reborn.Leaving.skipped(p);
            else if (com.jayptucker.heroesevolved.reborn.TrackerScene.watching(p)) com.jayptucker.heroesevolved.reborn.TrackerScene.skipped(p);
            else if (com.jayptucker.heroesevolved.reborn.ColdRoom.watching(p)) com.jayptucker.heroesevolved.reborn.ColdRoom.skipped(p);
            else if (com.jayptucker.heroesevolved.reborn.DeepHall.watching(p)) com.jayptucker.heroesevolved.reborn.DeepHall.skipped(p);
            else if (com.jayptucker.heroesevolved.reborn.IronDoor.watching(p)) com.jayptucker.heroesevolved.reborn.IronDoor.skipped(p);
            else if (com.jayptucker.heroesevolved.reborn.Reunion.watching(p)) com.jayptucker.heroesevolved.reborn.Reunion.skipped(p);
            else if (com.jayptucker.heroesevolved.reborn.Supper.watching(p)) com.jayptucker.heroesevolved.reborn.Supper.skipped(p);
            else if (com.jayptucker.heroesevolved.reborn.NightCall.watching(p)) com.jayptucker.heroesevolved.reborn.NightCall.skipped(p);
            else if (com.jayptucker.heroesevolved.reborn.Morning.watching(p)) com.jayptucker.heroesevolved.reborn.Morning.skipped(p);
            else if (com.jayptucker.heroesevolved.reborn.CountedIn.watching(p)) com.jayptucker.heroesevolved.reborn.CountedIn.skipped(p);
            else if (com.jayptucker.heroesevolved.reborn.NineFifteen.watching(p)) com.jayptucker.heroesevolved.reborn.NineFifteen.skipped(p);
            else if (com.jayptucker.heroesevolved.reborn.ThirdMast.watching(p)) com.jayptucker.heroesevolved.reborn.ThirdMast.skipped(p);
            else if (com.jayptucker.heroesevolved.reborn.LastNight.watching(p)) com.jayptucker.heroesevolved.reborn.LastNight.skipped(p);
            else if (com.jayptucker.heroesevolved.reborn.Mending.watching(p)) com.jayptucker.heroesevolved.reborn.Mending.skipped(p);
            else if (com.jayptucker.heroesevolved.nights.Felt.watching(p)) com.jayptucker.heroesevolved.nights.Felt.skipped(p);
            else com.jayptucker.heroesevolved.time.wayback.WayBackWake.skipped(p);
        });
    }
}
