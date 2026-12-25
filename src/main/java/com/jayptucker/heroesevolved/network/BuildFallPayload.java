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
 * {@code start} and {@code ticks} long, along the way every meteor takes; its blast reaches {@code blast} blocks. One buries
 * itself to its middle and is gone; a great one ({@code great}) stands on its feet, its middle {@code lift} over the ground,
 * until its wreck is there in its place ({@link #down}).
 */
public record BuildFallPayload(int id, Vec3 from, Vec3 land, long start, int ticks, float blast, float lift, boolean great) implements CustomPacketPayload {
    private static final int GONE = 0, DOWN = -1;
    public static final Type<BuildFallPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "build_fall"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BuildFallPayload> STREAM_CODEC = StreamCodec.of(
            (b, p) -> { b.writeVarInt(p.id); b.writeVec3(p.from); b.writeVec3(p.land); b.writeVarLong(p.start); b.writeInt(p.ticks); b.writeFloat(p.blast); b.writeFloat(p.lift); b.writeBoolean(p.great); },
            b -> new BuildFallPayload(b.readVarInt(), b.readVec3(), b.readVec3(), b.readVarLong(), b.readInt(), b.readFloat(), b.readFloat(), b.readBoolean()));

    /** It was called off. */
    public static BuildFallPayload gone(int id) { return new BuildFallPayload(id, Vec3.ZERO, Vec3.ZERO, 0, GONE, 0, 0, false); }
    /** Its wreck stands where it struck. */
    public static BuildFallPayload down(int id) { return new BuildFallPayload(id, Vec3.ZERO, Vec3.ZERO, 0, DOWN, 0, 0, true); }
    public boolean isGone() { return ticks == GONE; }
    public boolean isDown() { return ticks == DOWN; }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(BuildFallPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.effects.setpiece.BuildArt.accept(payload));
    }
}
