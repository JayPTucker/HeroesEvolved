package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.reborn.NightGeometry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;
import java.util.Optional;

/**
 * One of the two films of the night Guynorman comes to town begins on this screen ({@code reborn/NightCall}; drawn by
 * {@code client/reborn/NightFilm}), or whichever of them plays stops.
 *
 * @param film   {@link #IN}, {@link #SIX}, or {@link #NONE}
 * @param start  the level's tick it begins on
 * @param stage  where it happens; nothing for {@link #NONE}
 * @param peter  his entity, and {@code claire} hers (-1: not there)
 * @param people the players in it: for the second, whoever rang the bell first
 * @param gone   whoever isn't there at the end of the second, or -1
 */
public record NightPayload(int film, long start, Optional<NightGeometry.Stage> stage, int peter, int claire, List<Integer> people, int gone) implements CustomPacketPayload {
    public static final int NONE = 0, IN = 1, SIX = 2;
    public static final NightPayload STOP = new NightPayload(NONE, 0, Optional.empty(), -1, -1, List.of(), -1);
    public NightPayload { if (people.size() > GirdersPayload.MOST) people = List.copyOf(people.subList(0, GirdersPayload.MOST)); }

    public static final Type<NightPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "night_call"));
    private static final StreamCodec<io.netty.buffer.ByteBuf, List<Integer>> IDS = ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(GirdersPayload.MOST));
    public static final StreamCodec<RegistryFriendlyByteBuf, NightPayload> STREAM_CODEC = StreamCodec.of((buf, p) -> {
        buf.writeByte(p.film);
        if (p.film == NONE) return;
        buf.writeLong(p.start);
        NightGeometry.Stage.STREAM_CODEC.encode(buf, p.stage.orElseThrow());
        ByteBufCodecs.VAR_INT.encode(buf, p.peter + 1);
        ByteBufCodecs.VAR_INT.encode(buf, p.claire + 1);
        IDS.encode(buf, p.people);
        ByteBufCodecs.VAR_INT.encode(buf, p.gone + 1);
    }, buf -> {
        int film = buf.readByte();
        return film == NONE ? STOP : new NightPayload(film, buf.readLong(), Optional.of(NightGeometry.Stage.STREAM_CODEC.decode(buf)), ByteBufCodecs.VAR_INT.decode(buf) - 1,
                ByteBufCodecs.VAR_INT.decode(buf) - 1, IDS.decode(buf), ByteBufCodecs.VAR_INT.decode(buf) - 1);
    });

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(NightPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.reborn.NightFilm.told(payload));
    }
}
