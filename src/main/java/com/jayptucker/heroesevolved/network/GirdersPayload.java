package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.town.PictureHouse;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

/**
 * One of the first town's films begins on this screen: "NO!", the run out of town after it, or the beam at Guynorman's table
 * ({@code reborn/Girders}, {@code Leaving}, {@code TrackerScene}; drawn by {@code client/reborn/GirdersFilm}, {@code LeavingFilm}
 * and {@code BeamFilm}); or one of the chapter's others.
 *
 * @param film   which of them ({@link #GIRDERS}, {@link #LEAVING}, {@link #BEAM}, {@link #GLASS}, {@link #HALL}, {@link #DOOR}, {@link #FELT}, {@link #REUNION}, {@link #SUPPER}, {@link #STEEL}), or {@link #NONE}: whatever plays stops
 * @param start  the level's tick it begins on
 * @param origin the picture house's first block (the lab's, for the beam; the ship's, for the glass; Noonday's, for its two; this player's own feet, for the one that is felt), and {@code turn} how it is turned ({@code town/PictureHouse.Spot})
 * @param lily   her entity (Guynorman's, for the beam; Claire's, for the reunion), and {@code peter} his (-1: not there)
 * @param people the players in it: for "NO!" the faces the lens goes along, the runner last; for the run, everyone by their place in it; for the beam, Aurora's hand and Sunborn's first; for the iron door, who runs, who holds the blast back (-1: nobody) and who lends the sun, then the rest
 * @param light  the runner's own light falls behind
 * @param watch  this player watches it; otherwise only what falls is drawn, in their own eyes
 * @param way    for the run: the last lamp, the bend past it and the barn's door
 */
public record GirdersPayload(int film, long start, BlockPos origin, int turn, int lily, int peter, List<Integer> people, boolean light, boolean watch,
                             List<BlockPos> way) implements CustomPacketPayload {
    public static final int NONE = 0, GIRDERS = 1, LEAVING = 2, BEAM = 3, GLASS = 4, HALL = 5, DOOR = 6, FELT = 7, REUNION = 8, SUPPER = 9, STEEL = 10;
    /** The most people one of them can have in it: more than a packet holds drops the player from a server. */
    public static final int MOST = 64;
    public GirdersPayload { if (people.size() > MOST) people = List.copyOf(people.subList(0, MOST)); }
    public static final GirdersPayload STOP = new GirdersPayload(NONE, 0, BlockPos.ZERO, 0, -1, -1, List.of(), false, false, List.of());

    public static GirdersPayload girders(long start, PictureHouse.Spot spot, int lily, List<Integer> faces, boolean light) {
        return new GirdersPayload(GIRDERS, start, spot.origin(), spot.turn().ordinal(), lily, -1, List.copyOf(faces), light, true, List.of());
    }
    public static GirdersPayload leaving(long start, PictureHouse.Spot spot, int lily, int peter, List<Integer> people, List<BlockPos> way) {
        return new GirdersPayload(LEAVING, start, spot.origin(), spot.turn().ordinal(), lily, peter, List.copyOf(people), false, true, List.copyOf(way));
    }
    public static GirdersPayload beam(long start, PictureHouse.Spot lab, int guynorman, int peter, List<Integer> people) {
        return new GirdersPayload(BEAM, start, lab.origin(), lab.turn().ordinal(), guynorman, peter, List.copyOf(people), false, true, List.of());
    }
    /** Lily taken out of the glass: {@code people} are the Navigator and then the players, {@code tall} whoever lifts her out. */
    public static GirdersPayload glass(long start, BlockPos corner, int lily, int tall, List<Integer> people) {
        return new GirdersPayload(GLASS, start, corner, 0, lily, tall, List.copyOf(people), false, true, List.of());
    }
    /** What is in Noonday's locked hall. */
    public static GirdersPayload hall(long start, com.jayptucker.heroesevolved.outpost.OutpostStructure.Site site, int lily, List<Integer> people) {
        return new GirdersPayload(HALL, start, site.origin(), site.turn().ordinal(), lily, -1, List.copyOf(people), false, true, List.of());
    }
    /** The iron door at the top of its tower: {@code people} the runner, whoever holds the blast back and whoever lends the sun (-1: nobody), then the rest. */
    public static GirdersPayload door(long start, com.jayptucker.heroesevolved.outpost.OutpostStructure.Site site, int lily, List<Integer> people, boolean light) {
        return new GirdersPayload(DOOR, start, site.origin(), site.turn().ordinal(), lily, -1, List.copyOf(people), light, true, List.of());
    }
    /** The First feels one of them wake ({@code nights/Felt}): seen from over {@code under}, where whoever is sent it stands. */
    public static GirdersPayload felt(long start, BlockPos under) {
        return new GirdersPayload(FELT, start, under, 0, -1, -1, List.of(), false, true, List.of());
    }
    /** Claire comes in at Peter's door ({@code reborn/Reunion}): {@code people} whoever carries the scarf, then the rest. */
    public static GirdersPayload reunion(long start, PictureHouse.Spot shop, int claire, int peter, List<Integer> people) {
        return new GirdersPayload(REUNION, start, shop.origin(), shop.turn().ordinal(), claire, peter, List.copyOf(people), false, true, List.of());
    }
    /** How supper at Guynorman's ends ({@code reborn/Supper}): {@code lab} his, {@code people} whoever told him, then the rest. */
    public static GirdersPayload supper(long start, PictureHouse.Spot lab, int guynorman, int claire, List<Integer> people) {
        return new GirdersPayload(SUPPER, start, lab.origin(), lab.turn().ordinal(), guynorman, claire, List.copyOf(people), false, true, List.of());
    }
    /** Guynorman takes the steel out ({@code reborn/Splinter}): {@code lab} his, {@code people} whoever it is in, then the rest. */
    public static GirdersPayload steel(long start, PictureHouse.Spot lab, int guynorman, int lily, List<Integer> people) {
        return new GirdersPayload(STEEL, start, lab.origin(), lab.turn().ordinal(), lily, guynorman, List.copyOf(people), false, true, List.of());
    }
    /** The same for somebody who is only in the street. */
    public GirdersPayload passing() { return new GirdersPayload(film, start, origin, turn, lily, peter, people, light, false, way); }

    public PictureHouse.Spot spot() { return new PictureHouse.Spot(origin, Rotation.values()[turn & 3]); }

    public static final Type<GirdersPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "girders"));
    private static final StreamCodec<ByteBuf, List<Integer>> IDS = ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(MOST));
    private static final StreamCodec<ByteBuf, List<BlockPos>> PLACES = BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(8));
    public static final StreamCodec<ByteBuf, GirdersPayload> STREAM_CODEC = StreamCodec.of((buf, p) -> {
        buf.writeByte(p.film);
        if (p.film == NONE) return;
        buf.writeLong(p.start);
        BlockPos.STREAM_CODEC.encode(buf, p.origin);
        buf.writeByte(p.turn);
        ByteBufCodecs.VAR_INT.encode(buf, p.lily + 1);
        ByteBufCodecs.VAR_INT.encode(buf, p.peter + 1);
        IDS.encode(buf, p.people);
        buf.writeBoolean(p.light);
        buf.writeBoolean(p.watch);
        PLACES.encode(buf, p.way);
    }, buf -> {
        int film = buf.readByte();
        return film == NONE ? STOP : new GirdersPayload(film, buf.readLong(), BlockPos.STREAM_CODEC.decode(buf), buf.readByte(), ByteBufCodecs.VAR_INT.decode(buf) - 1,
                ByteBufCodecs.VAR_INT.decode(buf) - 1, IDS.decode(buf), buf.readBoolean(), buf.readBoolean(), PLACES.decode(buf));
    });

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(GirdersPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.reborn.GirdersFilm.told(payload));
    }
}
