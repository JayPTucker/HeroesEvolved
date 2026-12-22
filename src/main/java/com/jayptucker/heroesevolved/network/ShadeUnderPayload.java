package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * {@code body} is under the ground of its own shadow ({@code shade/Under}): how ({@code mode}, 0 for up again), whose shadow
 * it rides in ({@code ride}, -1 for nobody's), the face of the block it lies on, at what Level it can crawl, and, when it is
 * on its way somewhere, where and in how many ticks.
 */
public record ShadeUnderPayload(int body, int mode, int ride, int face, int power, Vec3 to, int ticks) implements CustomPacketPayload {
    public static final Type<ShadeUnderPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "shade_under"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShadeUnderPayload> STREAM_CODEC = StreamCodec.of((b, p) -> {
        b.writeVarInt(p.body); b.writeByte(p.mode); b.writeVarInt(p.ride + 1); b.writeByte(p.face); b.writeByte(p.power); b.writeVec3(p.to); b.writeVarInt(p.ticks);
    }, b -> new ShadeUnderPayload(b.readVarInt(), b.readByte(), b.readVarInt() - 1, b.readByte(), b.readByte(), b.readVec3(), b.readVarInt()));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(ShadeUnderPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.ClientShade.accept(payload));
    }
}
