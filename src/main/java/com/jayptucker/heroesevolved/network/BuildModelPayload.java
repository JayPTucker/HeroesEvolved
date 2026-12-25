package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * A slice of a build from the old world as this client will see it (builds/BuildLook, packed), number {@code slice} of
 * {@code of}: {@code place} 0 and up is its place among those adrift in space ({@link BuildSkyPayload}); below 0 it is the
 * one about to come down whose fall ({@link BuildFallPayload}) has the id {@code -place}.
 */
public record BuildModelPayload(int place, int slice, int of, byte[] bytes) implements CustomPacketPayload {
    /** The most bytes in a slice, and slices in a build. */
    public static final int SLICE = 32 * 1024, MOST = 2048;
    public static final Type<BuildModelPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "build_model"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BuildModelPayload> STREAM_CODEC = StreamCodec.of(
            (b, p) -> { b.writeInt(p.place); b.writeVarInt(p.slice); b.writeVarInt(p.of); b.writeByteArray(p.bytes); },
            b -> new BuildModelPayload(b.readInt(), b.readVarInt(), b.readVarInt(), b.readByteArray(SLICE)));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(BuildModelPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.effects.setpiece.BuildArt.accept(payload));
    }
}
