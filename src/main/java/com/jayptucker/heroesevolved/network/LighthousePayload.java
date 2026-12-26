package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.reborn.NightGeometry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;
import java.util.Optional;

/**
 * One of the two films the lighthouse ends in begins on this screen, or whichever of them plays stops: the keeper's last minute in his lamp
 * room ({@code reborn/Morning}, drawn by {@code client/reborn/MorningFilm}), or the nine being counted in
 * ({@code reborn/CountedIn}, {@code client/reborn/CountedFilm}).
 *
 * @param film   {@link #MORNING}, {@link #COUNTED}, or {@link #NONE}
 * @param start  the level's tick it begins on
 * @param at     the middle of his floor, for the first of them
 * @param stage  the street, for the second
 * @param peter  his entity, and {@code claire} hers (-1: not there)
 * @param sun    whoever was the tenth, or -1
 * @param people the players in it
 */
public record LighthousePayload(int film, long start, BlockPos at, Optional<NightGeometry.Stage> stage, int peter, int claire, int sun, List<Integer> people) implements CustomPacketPayload {
    public static final int NONE = 0, MORNING = 1, COUNTED = 2;
    public static final LighthousePayload STOP = new LighthousePayload(NONE, 0, BlockPos.ZERO, Optional.empty(), -1, -1, -1, List.of());
    public LighthousePayload { if (people.size() > GirdersPayload.MOST) people = List.copyOf(people.subList(0, GirdersPayload.MOST)); }

    public static final Type<LighthousePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "lighthouse_film"));
    private static final StreamCodec<io.netty.buffer.ByteBuf, List<Integer>> IDS = ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(GirdersPayload.MOST));
    public static final StreamCodec<RegistryFriendlyByteBuf, LighthousePayload> STREAM_CODEC = StreamCodec.of((buf, p) -> {
        buf.writeByte(p.film);
        if (p.film == NONE) return;
        buf.writeLong(p.start);
        buf.writeBlockPos(p.at);
        ByteBufCodecs.optional(NightGeometry.Stage.STREAM_CODEC).encode(buf, p.stage);
        for (int id : new int[] {p.peter, p.claire, p.sun}) buf.writeVarInt(id + 1);
        IDS.encode(buf, p.people);
    }, buf -> {
        int film = buf.readByte();
        return film == NONE ? STOP : new LighthousePayload(film, buf.readLong(), buf.readBlockPos(), ByteBufCodecs.optional(NightGeometry.Stage.STREAM_CODEC).decode(buf), buf.readVarInt() - 1, buf.readVarInt() - 1, buf.readVarInt() - 1, IDS.decode(buf));
    });

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(LighthousePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (payload.film != COUNTED) com.jayptucker.heroesevolved.client.reborn.MorningFilm.told(payload);
            if (payload.film != MORNING) com.jayptucker.heroesevolved.client.reborn.CountedFilm.told(payload);
        });
    }
}
