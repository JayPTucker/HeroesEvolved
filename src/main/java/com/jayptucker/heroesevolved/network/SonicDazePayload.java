package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * A sonic hit has rung a body's ears ({@code sonic/SonicDaze}): its daze is now {@code level} (0 to 1), raised by
 * {@code kick} this hit (0 clears it). Sent to the body, if a player, and to everyone tracking it; each client drains it
 * by the same rule from the moment it arrives ({@code client/SonicDazeClient}).
 */
public record SonicDazePayload(int entity, float level, float kick) implements CustomPacketPayload {
    public static final Type<SonicDazePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "sonic_daze"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SonicDazePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SonicDazePayload::entity, ByteBufCodecs.FLOAT, SonicDazePayload::level,
            ByteBufCodecs.FLOAT, SonicDazePayload::kick, SonicDazePayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(SonicDazePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.SonicDazeClient.receive(payload.entity, payload.level, payload.kick));
    }
}
