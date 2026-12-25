package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.data.EclipseTimeline;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Synchronizes one sky's Eclipse timeline and calendar from the server to each client. The client
 * animates the moon from its own synced game clock, so this is only sent on phase changes.
 */
public record EclipseStatePayload(
        com.jayptucker.heroesevolved.data.EclipseSky sky,
        long startGameTime,
        int approachTicks,
        int totalityTicks,
        int departureTicks,
        boolean ring,
        int intervalDays,
        long anchorDay
) implements CustomPacketPayload {
    public static final Type<EclipseStatePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(
                    HeroesEvolved.MOD_ID,
                    "eclipse_state"
            ));

    public static final StreamCodec<RegistryFriendlyByteBuf, EclipseStatePayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeEnum(p.sky);
                buf.writeVarLong(p.startGameTime);
                buf.writeVarInt(p.approachTicks);
                buf.writeVarInt(p.totalityTicks);
                buf.writeVarInt(p.departureTicks);
                buf.writeBoolean(p.ring);
                buf.writeVarInt(p.intervalDays);
                buf.writeVarLong(p.anchorDay);
            },
            buf -> new EclipseStatePayload(buf.readEnum(com.jayptucker.heroesevolved.data.EclipseSky.class), buf.readVarLong(),
                    buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean(), buf.readVarInt(), buf.readVarLong()));

    public static EclipseStatePayload of(com.jayptucker.heroesevolved.data.EclipseSky sky, EclipseTimeline timeline, int intervalDays, long anchorDay) {
        return new EclipseStatePayload(
                sky,
                timeline.startGameTime(),
                timeline.approachTicks(),
                timeline.totalityTicks(),
                timeline.departureTicks(),
                timeline.ring(),
                intervalDays,
                anchorDay
        );
    }

    public EclipseTimeline timeline() {
        return new EclipseTimeline(startGameTime, approachTicks, totalityTicks, departureTicks, ring);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(
            EclipseStatePayload payload,
            IPayloadContext context
    ) {
        context.enqueueWork(() -> ClientEclipseState.set(payload.sky(), payload.timeline(), payload.intervalDays(), payload.anchorDay()));
    }
}
