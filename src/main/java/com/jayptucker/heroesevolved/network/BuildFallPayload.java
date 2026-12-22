package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * A build from the old world comes down (builds/BuildFalls): from {@code from} to {@code land}, starting at the world's tick
 * {@code start} and {@code ticks} long, along the way every meteor takes; its blast reaches {@code blast} blocks. No ticks:
 * it was called off.
 */
public record BuildFallPayload(int id, Vec3 from, Vec3 land, long start, int ticks, float blast) implements CustomPacketPayload {
    public static final Type<BuildFallPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "build_fall"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BuildFallPayload> STREAM_CODEC = StreamCodec.of(
            (b, p) -> { b.writeVarInt(p.id); b.writeVec3(p.from); b.writeVec3(p.land); b.writeVarLong(p.start); b.writeVarInt(p.ticks); b.writeFloat(p.blast); },
            b -> new BuildFallPayload(b.readVarInt(), b.readVec3(), b.readVec3(), b.readVarLong(), b.readVarInt(), b.readFloat()));

    public static BuildFallPayload gone(int id) { return new BuildFallPayload(id, Vec3.ZERO, Vec3.ZERO, 0, 0, 0); }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(BuildFallPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.effects.setpiece.BuildArt.accept(payload));
    }
}
