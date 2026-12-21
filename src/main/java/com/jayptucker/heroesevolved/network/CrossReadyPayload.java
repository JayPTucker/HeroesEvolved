package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * A client held by the black hole has played its films to the end (or skipped the eruption's): its player may cross now
 * (endgame/hole/BlackHole). The server crosses them anyway a while after, should this never come.
 */
public record CrossReadyPayload() implements CustomPacketPayload {
    public static final CrossReadyPayload INSTANCE = new CrossReadyPayload();
    public static final Type<CrossReadyPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "cross_ready"));
    public static final StreamCodec<ByteBuf, CrossReadyPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(CrossReadyPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer p) com.jayptucker.heroesevolved.endgame.hole.BlackHole.ready(p);
        });
    }
}
