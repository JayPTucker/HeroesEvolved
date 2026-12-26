package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.outpost.OutpostStructure.Site;
import com.jayptucker.heroesevolved.reborn.LastNightGeometry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

/**
 * One half of the last film of Chapter Two begins on this screen ({@code reborn/Mending}, drawn by {@code client/reborn/MendFilm}), or whatever plays of it stops.
 *
 * @param half   {@link #BARN} or {@link #SHOP}, or {@link #NONE}
 * @param start  the level's tick it begins on
 * @param barn   where the barn is, and {@code shop} the shop: the first half ends with the lens in the second, in the dark, for that to be there when it begins
 * @param people the players in it: whoever sits in Aurora's place, whoever sits in Sunborn's, and the rest, by their seats (-1 for the first two if nobody does)
 */
public record MendPayload(int half, long start, Place barn, Place shop, List<Integer> people) implements CustomPacketPayload {
    public static final int NONE = 0, BARN = 1, SHOP = 2;

    /** Where a drawing's first block is, and how it is turned. */
    public record Place(BlockPos origin, int turn) {
        static final StreamCodec<RegistryFriendlyByteBuf, Place> STREAM_CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Place::origin, ByteBufCodecs.VAR_INT, Place::turn, Place::new);
        public Site site() { return LastNightGeometry.site(origin, turn); }
        public static Place of(Site site) { return new Place(site.origin(), site.turn().ordinal()); }
    }
    private static final Place NOWHERE = new Place(BlockPos.ZERO, 0);
    public static final MendPayload STOP = new MendPayload(NONE, 0, NOWHERE, NOWHERE, List.of());
    public MendPayload { if (people.size() > GirdersPayload.MOST) people = List.copyOf(people.subList(0, GirdersPayload.MOST)); }

    public static final Type<MendPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "mend_film"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MendPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MendPayload::half, ByteBufCodecs.VAR_LONG, MendPayload::start, Place.STREAM_CODEC, MendPayload::barn, Place.STREAM_CODEC, MendPayload::shop,
            ByteBufCodecs.INT.apply(ByteBufCodecs.list(GirdersPayload.MOST)), MendPayload::people, MendPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(MendPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.reborn.MendFilm.told(payload));
    }
}
