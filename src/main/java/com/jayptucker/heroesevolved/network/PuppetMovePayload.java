package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.telepathy.PossessionService;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Where the puppeteer's client walked the body they hold this tick, and which way it faces. The server checks the step
 * (collisions, a speed limit) before taking it; {@code snap} is the last correction the client took, so steps sent
 * before a correction arrived are ignored. Names no body: the server uses the sender's own session.
 */
public record PuppetMovePayload(int snap, double x, double y, double z, float vx, float vy, float vz, float yaw, float pitch)
        implements CustomPacketPayload {
    public static final Type<PuppetMovePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "puppet_move"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PuppetMovePayload> STREAM_CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeVarInt(p.snap); b.writeDouble(p.x); b.writeDouble(p.y); b.writeDouble(p.z);
                b.writeFloat(p.vx); b.writeFloat(p.vy); b.writeFloat(p.vz); b.writeFloat(p.yaw); b.writeFloat(p.pitch);
            },
            b -> new PuppetMovePayload(b.readVarInt(), b.readDouble(), b.readDouble(), b.readDouble(),
                    b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat()));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(PuppetMovePayload p, IPayloadContext c) {
        c.enqueueWork(() -> { if (c.player() instanceof ServerPlayer sp) PossessionService.move(sp, p); });
    }
}
