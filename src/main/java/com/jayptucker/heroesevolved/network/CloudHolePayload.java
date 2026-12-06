package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * A hole torn in the clouds ({@code sky/CloudHoles}): a capsule from {@code a} to {@code b} whose radius opens from
 * {@code r0} to {@code r1} over {@code grow} ticks and closes again by {@code life}. Each client cuts only the part that
 * crosses its own clouds (vanilla's layer or Create: Sky's volume), so the server never needs to know where they are.
 * {@code style} is a {@link Style} ordinal.
 */
public record CloudHolePayload(int style, Vec3 a, Vec3 b, float r0, float r1, int grow, int life) implements CustomPacketPayload {
    /** CLEAR opens a hole; RING also heaps the cloud it pushed aside into a ring round it (Create: Sky only); WIPE closes every hole. */
    public enum Style { CLEAR, RING, WIPE }

    public static final Type<CloudHolePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "cloud_hole"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CloudHolePayload> STREAM_CODEC = StreamCodec.of((buf, p) -> {
        buf.writeByte(p.style);
        buf.writeDouble(p.a.x); buf.writeDouble(p.a.y); buf.writeDouble(p.a.z);
        buf.writeDouble(p.b.x); buf.writeDouble(p.b.y); buf.writeDouble(p.b.z);
        buf.writeFloat(p.r0);
        buf.writeFloat(p.r1);
        buf.writeVarInt(p.grow);
        buf.writeVarInt(p.life);
    }, buf -> new CloudHolePayload(buf.readByte(), new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()),
            new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()), buf.readFloat(), buf.readFloat(),
            buf.readVarInt(), buf.readVarInt()));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(CloudHolePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.sky.ClientCloudHoles.receive(payload));
    }
}
