package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.outpost.OutpostStructure;
import com.jayptucker.heroesevolved.reborn.LastNightGeometry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * One of the last night's three films begins on this screen, or whichever of them plays stops ({@code reborn/LastNight}, drawn by {@code client/reborn/LastNightFilm}).
 *
 * @param film   its number in {@link LastNightGeometry.Film}, or -1
 * @param start  the level's tick it begins on
 * @param origin where Noonday's drawing starts, and {@code turn} how it is turned
 * @param people the players in it
 * @param roles  who of them stands in Aurora's place, in Sunborn's, who takes the shard out, and who catches him: -1 where nobody does
 */
public record LastNightPayload(int film, long start, BlockPos origin, int turn, List<Integer> people, List<Integer> roles) implements CustomPacketPayload {
    public static final int AURORA = 0, SUNBORN = 1, WALKER = 2, RUNNER = 3;
    public static final LastNightPayload STOP = new LastNightPayload(-1, 0, BlockPos.ZERO, 0, List.of(), List.of());
    public LastNightPayload { if (people.size() > GirdersPayload.MOST) people = List.copyOf(people.subList(0, GirdersPayload.MOST)); }

    public static final Type<LastNightPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "last_night_film"));
    private static final StreamCodec<io.netty.buffer.ByteBuf, List<Integer>> IDS = ByteBufCodecs.INT.apply(ByteBufCodecs.list(GirdersPayload.MOST));
    public static final StreamCodec<RegistryFriendlyByteBuf, LastNightPayload> STREAM_CODEC = StreamCodec.of((buf, p) -> {
        buf.writeByte(p.film);
        if (p.film < 0) return;
        buf.writeLong(p.start);
        buf.writeBlockPos(p.origin);
        buf.writeByte(p.turn);
        IDS.encode(buf, p.people);
        IDS.encode(buf, p.roles);
    }, buf -> {
        int film = buf.readByte();
        return film < 0 ? STOP : new LastNightPayload(film, buf.readLong(), buf.readBlockPos(), buf.readByte(), IDS.decode(buf), IDS.decode(buf));
    });

    public LastNightGeometry.@Nullable Film which() { return film < 0 || film >= LastNightGeometry.Film.values().length ? null : LastNightGeometry.Film.values()[film]; }
    public OutpostStructure.Site site() { return LastNightGeometry.site(origin, turn); }
    /** Who does {@code what}, or -1. */
    public int role(int what) { return what < roles.size() ? roles.get(what) : -1; }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(LastNightPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.reborn.LastNightFilm.told(payload));
    }
}
