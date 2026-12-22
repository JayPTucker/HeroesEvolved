package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * The sun struck, as seen adrift in space, starts on this client (flare/SolarFlare, endgame/hole/DriftGeometry): {@code into} ticks of it have
 * already played (0 at its start; more for someone who logged in while it played).
 */
public record EruptionPayload(int into) implements CustomPacketPayload {
    /** In place of {@code into}: the film ends now (the console stopped showing it). */
    public static final int STOP = -1;
    public static final Type<EruptionPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "eruption"));
    public static final StreamCodec<RegistryFriendlyByteBuf, EruptionPayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, EruptionPayload::into, EruptionPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(EruptionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (payload.into == STOP) com.jayptucker.heroesevolved.client.hole.DriftFilm.stop();
            else com.jayptucker.heroesevolved.client.hole.DriftFilm.start(payload.into);
        });
    }
}
