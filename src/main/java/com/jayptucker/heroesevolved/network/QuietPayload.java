package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

/**
 * What one player is told about the quiet ({@code dampener/NecklaceField}): whether their own powers are dampened right
 * now by anything (the top-left keys grey out), and which bodies in their world wear the Haitian's necklace (drawn on
 * the chest by {@code client/NecklaceLayer}). Sent only when either changes.
 */
public record QuietPayload(boolean quiet, List<Integer> wearers) implements CustomPacketPayload {
    public static final Type<QuietPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "quiet"));
    public static final StreamCodec<RegistryFriendlyByteBuf, QuietPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, QuietPayload::quiet,
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(16)), QuietPayload::wearers,
            QuietPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(QuietPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.ClientQuiet.receive(payload));
    }
}
