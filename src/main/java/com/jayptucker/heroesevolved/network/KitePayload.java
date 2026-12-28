package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.outpost.OutpostStructure;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

/**
 * One of the two films at the third mast begins on this screen, or whichever of them plays stops ({@code reborn/ThirdMast}, drawn by
 * {@code client/reborn/KiteFilm}).
 *
 * @param film   {@link #COMES}, {@link #GOES}, or {@link #NONE}
 * @param start  the level's tick it begins on
 * @param origin where the station's drawing starts, and {@code turn} how it is turned
 * @param goes   where the light comes down in the end: the big mirror at Noonday
 * @param people the players in it
 */
public record KitePayload(int film, long start, BlockPos origin, int turn, BlockPos goes, List<Integer> people) implements CustomPacketPayload {
    public static final int NONE = 0, COMES = 1, GOES = 2;
    public static final KitePayload STOP = new KitePayload(NONE, 0, BlockPos.ZERO, 0, BlockPos.ZERO, List.of());
    public KitePayload { if (people.size() > GirdersPayload.MOST) people = List.copyOf(people.subList(0, GirdersPayload.MOST)); }

    public static final Type<KitePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "kite_film"));
    private static final StreamCodec<io.netty.buffer.ByteBuf, List<Integer>> IDS = ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(GirdersPayload.MOST));
    public static final StreamCodec<RegistryFriendlyByteBuf, KitePayload> STREAM_CODEC = StreamCodec.of((buf, p) -> {
        buf.writeByte(p.film);
        if (p.film == NONE) return;
        buf.writeLong(p.start);
        buf.writeBlockPos(p.origin);
        buf.writeByte(p.turn);
        buf.writeBlockPos(p.goes);
        IDS.encode(buf, p.people);
    }, buf -> {
        int film = buf.readByte();
        return film == NONE ? STOP : new KitePayload(film, buf.readLong(), buf.readBlockPos(), buf.readByte(), buf.readBlockPos(), IDS.decode(buf));
    });

    /** The station it is at. */
    public OutpostStructure.Site site() { return new OutpostStructure.Site(origin, Rotation.values()[Math.clamp(turn, 0, 3)]); }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(KitePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.reborn.KiteFilm.told(payload));
    }
}
