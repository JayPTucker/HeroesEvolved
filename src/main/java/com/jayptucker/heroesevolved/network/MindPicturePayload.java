package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Something done to this player's own mind. {@code kind} 0: they've lost their place, and for {@code ticks} their crosshair and their
 * hotbar aren't there. Otherwise it's a thought, large, in front of them: what they do about it is up to them.
 */
public record MindPicturePayload(int kind, int about, int ticks) implements CustomPacketPayload {
    public static final Type<MindPicturePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "mind_picture"));
    public static final StreamCodec<ByteBuf, MindPicturePayload> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, MindPicturePayload::kind,
            ByteBufCodecs.VAR_INT, MindPicturePayload::about, ByteBufCodecs.VAR_INT, MindPicturePayload::ticks, MindPicturePayload::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void send(ServerPlayer p, int kind, int about, int ticks) {
        if (p.connection == null) return;
        try { PacketDistributor.sendToPlayer(p, new MindPicturePayload(kind, about, ticks)); } catch (RuntimeException ignored) {}
    }
    public static void handle(MindPicturePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.ClientMinds.pictured(payload));
    }
}
