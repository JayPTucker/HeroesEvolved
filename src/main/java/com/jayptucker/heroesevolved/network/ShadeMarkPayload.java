package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Something a Shade has done to a body or to its shadow, for {@code ticks} more ({@code shade/Marks}): held by it, sunk in it,
 * parted from it, hidden by it. {@code value} and {@code at} mean what the mark says. No ticks: over.
 */
public record ShadeMarkPayload(int body, int mark, float value, int ticks, Vec3 at) implements CustomPacketPayload {
    public static final Type<ShadeMarkPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "shade_mark"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShadeMarkPayload> STREAM_CODEC = StreamCodec.of((b, p) -> {
        b.writeVarInt(p.body); b.writeByte(p.mark); b.writeFloat(p.value); b.writeVarInt(p.ticks); b.writeVec3(p.at);
    }, b -> new ShadeMarkPayload(b.readVarInt(), b.readByte(), b.readFloat(), b.readVarInt(), b.readVec3()));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(ShadeMarkPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.ClientShade.accept(payload));
    }
}
