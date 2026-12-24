package com.jayptucker.heroesevolved.town;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;
import java.util.Optional;

/**
 * Where the first town is ({@link TownAhead}), or nothing in a world without one; whether this player has been there; and its
 * buildings, for the volume's title to show it from farther off than the game draws ({@code client/effects/setpiece/TownArt}).
 */
public record TownAheadPayload(Optional<Place> town, boolean arrived, List<House> houses) implements CustomPacketPayload {
    /**
     * Its bell, the lamp on the lab's dome, the middle of the boards round the map table there, whether what is under them is
     * still hidden, whether the lamp is out, and its street lamps ({@link #MOST_LIGHTS} at most), which are seen from farther off than it is.
     */
    public record Place(BlockPos bell, BlockPos lamp, BlockPos boards, boolean hidden, boolean dark, List<BlockPos> lights) {
        public static final int MOST_LIGHTS = 64;
        static final StreamCodec<RegistryFriendlyByteBuf, Place> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Place::bell,
                BlockPos.STREAM_CODEC, Place::lamp, BlockPos.STREAM_CODEC, Place::boards, ByteBufCodecs.BOOL, Place::hidden, ByteBufCodecs.BOOL, Place::dark,
                BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(MOST_LIGHTS)), Place::lights, Place::new);
    }
    /** One building: its drawing (a blueprint's name), where that one's first block stands, and how it is turned. */
    public record House(String drawing, BlockPos at, Rotation turn) {
        static final StreamCodec<RegistryFriendlyByteBuf, House> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, House::drawing,
                BlockPos.STREAM_CODEC, House::at, ByteBufCodecs.idMapper(i -> Rotation.values()[i & 3], Rotation::ordinal), House::turn, House::new);
    }
    private static final int MOST_HOUSES = 256;
    public static final TownAheadPayload NOWHERE = new TownAheadPayload(Optional.empty(), false, List.of());
    public static final Type<TownAheadPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "town_ahead"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TownAheadPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(Place.CODEC), TownAheadPayload::town, ByteBufCodecs.BOOL, TownAheadPayload::arrived,
            House.CODEC.apply(ByteBufCodecs.list(MOST_HOUSES)), TownAheadPayload::houses, TownAheadPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(TownAheadPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.town.FirstTownClient.heard(payload));
    }
}
