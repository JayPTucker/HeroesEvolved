package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.Fits;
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
 * that is, if it has a place ({@link Beat}); and the whole of it, for when the panel is opened out ({@code story/StoryLead};
 * drawn by {@code client/reborn/RebornClient}).
 */
public record RebornLeadPayload(String line, Optional<BlockPos> to, int chapter, String full) implements CustomPacketPayload {
    /** The most of {@link #full} that fits: more than a packet holds drops the player from a server. */
    public static final int FULL = 512;
    public static final RebornLeadPayload NOTHING = new RebornLeadPayload("", Optional.empty(), 1);
    public static final Type<RebornLeadPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "reborn_lead"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RebornLeadPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(128), RebornLeadPayload::line, ByteBufCodecs.optional(BlockPos.STREAM_CODEC), RebornLeadPayload::to,
            ByteBufCodecs.VAR_INT, RebornLeadPayload::chapter, ByteBufCodecs.stringUtf8(FULL), RebornLeadPayload::full, RebornLeadPayload::new);

    public RebornLeadPayload { full = Fits.text(full, FULL); }
    public RebornLeadPayload(String line, Optional<BlockPos> to, int chapter) { this(line, to, chapter, ""); }
    RebornLeadPayload with(String full) { return new RebornLeadPayload(line, to, chapter, full); }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(RebornLeadPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.reborn.RebornClient.heard(payload));
    }
}
