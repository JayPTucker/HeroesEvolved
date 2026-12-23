package com.jayptucker.heroesevolved.town;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.Optional;

/** Where the first town is ({@link TownAhead}), or nothing in a world without one; and whether this player has been there. */
public record TownAheadPayload(Optional<Place> town, boolean arrived) implements CustomPacketPayload {
    /** Its bell, the lamp on the lab's dome, the middle of the boards round the map table there, and whether what is under them is still hidden. */
    public record Place(BlockPos bell, BlockPos lamp, BlockPos boards, boolean hidden) {
        static final StreamCodec<RegistryFriendlyByteBuf, Place> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Place::bell,
                BlockPos.STREAM_CODEC, Place::lamp, BlockPos.STREAM_CODEC, Place::boards, ByteBufCodecs.BOOL, Place::hidden, Place::new);
    }
    public static final TownAheadPayload NOWHERE = new TownAheadPayload(Optional.empty(), false);
    public static final Type<TownAheadPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "town_ahead"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TownAheadPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(Place.CODEC), TownAheadPayload::town, ByteBufCodecs.BOOL, TownAheadPayload::arrived, TownAheadPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(TownAheadPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.town.FirstTownClient.heard(payload));
    }
}
