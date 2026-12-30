package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** A runner's hairpin: their own game turns them round to {@code yaw} over a few ticks, and sends them off that way. */
public record SpeedTurnPayload(float yaw, int ticks, float x, float z) implements CustomPacketPayload {
    public static final Type<SpeedTurnPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "speed_turn"));
    public static final StreamCodec<ByteBuf, SpeedTurnPayload> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.FLOAT, SpeedTurnPayload::yaw, ByteBufCodecs.VAR_INT, SpeedTurnPayload::ticks,
            ByteBufCodecs.FLOAT, SpeedTurnPayload::x, ByteBufCodecs.FLOAT, SpeedTurnPayload::z, SpeedTurnPayload::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public static void send(ServerPlayer p, float yaw, int ticks, Vec3 off) {
        if (p.connection == null) return;
        try { PacketDistributor.sendToPlayer(p, new SpeedTurnPayload(yaw, ticks, (float) off.x, (float) off.z)); } catch (RuntimeException ignored) {}
    }
    public static void handle(SpeedTurnPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.ClientWakes.turn(payload));
    }
}
