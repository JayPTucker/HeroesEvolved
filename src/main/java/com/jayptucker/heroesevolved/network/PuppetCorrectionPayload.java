package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * The server's word on a body under Puppet, to the client that sees it move:
 * <ul>
 *   <li>{@link #IMPULSE}: to the puppeteer, something pushed the body (a blow's knockback, a blast): add {@code v}.</li>
 *   <li>{@link #SNAP}: to the puppeteer, the body is really at {@code (x, y, z)} moving at {@code v} (a step it refused,
 *   an enderman's blink); {@code snap} is the correction's number, which later steps carry.</li>
 *   <li>{@link #POSE}: to a possessed player, where their own body is now and which way it faces, every tick, so their
 *   view glides with it instead of jumping.</li>
 * </ul>
 */
public record PuppetCorrectionPayload(int kind, int snap, double x, double y, double z, float vx, float vy, float vz, float yaw, float pitch)
        implements CustomPacketPayload {
    public static final int IMPULSE = 0, SNAP = 1, POSE = 2;
    public static final Type<PuppetCorrectionPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "puppet_correction"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PuppetCorrectionPayload> STREAM_CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeByte(p.kind); b.writeVarInt(p.snap); b.writeDouble(p.x); b.writeDouble(p.y); b.writeDouble(p.z);
                b.writeFloat(p.vx); b.writeFloat(p.vy); b.writeFloat(p.vz); b.writeFloat(p.yaw); b.writeFloat(p.pitch);
            },
            b -> new PuppetCorrectionPayload(b.readByte(), b.readVarInt(), b.readDouble(), b.readDouble(), b.readDouble(),
                    b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat()));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(PuppetCorrectionPayload p, IPayloadContext c) {
        c.enqueueWork(() -> com.jayptucker.heroesevolved.client.PuppetClient.correct(p));
    }
}
