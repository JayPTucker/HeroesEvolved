package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.Optional;

/**
 * What Volume Two asks of this player next, in a few words for the tracker ("" for nothing), and where in the new world
 * that is, if it has a place ({@link Beat}; drawn by {@code client/reborn/RebornClient}).
 */
public record RebornLeadPayload(String line, Optional<BlockPos> to, int chapter) implements CustomPacketPayload {
    public static final RebornLeadPayload NOTHING = new RebornLeadPayload("", Optional.empty(), 1);
    public static final Type<RebornLeadPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "reborn_lead"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RebornLeadPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(128), RebornLeadPayload::line, ByteBufCodecs.optional(BlockPos.STREAM_CODEC), RebornLeadPayload::to,
            ByteBufCodecs.VAR_INT, RebornLeadPayload::chapter, RebornLeadPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(RebornLeadPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.reborn.RebornClient.heard(payload));
    }
}
