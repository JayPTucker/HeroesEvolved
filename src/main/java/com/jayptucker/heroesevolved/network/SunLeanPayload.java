package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.helix.EclipseGlasses;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** A player's shader pack leans the sun's path this many degrees, so that is where they see it ({@link EclipseGlasses#leans}); 0 without one. */
public record SunLeanPayload(float degrees) implements CustomPacketPayload {
    public static final Type<SunLeanPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "sun_lean"));
    public static final StreamCodec<ByteBuf, SunLeanPayload> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.FLOAT, SunLeanPayload::degrees, SunLeanPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(SunLeanPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> { if (context.player() instanceof ServerPlayer player) EclipseGlasses.leans(player, payload.degrees()); });
    }
}
