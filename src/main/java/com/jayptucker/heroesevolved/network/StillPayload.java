package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * One still ({@code cryo/Stills}), for everyone near it. {@code held} is the entity in it, or -1 for a blow or a block of speed;
 * {@code at} the middle of its underside; {@code way} the way it will go; {@code pace} how fast. {@code left} is the ticks until it
 * melts: 0 it has melted, below 0 it broke. {@code owner} is the entity id of whoever caught it.
 */
public record StillPayload(int id, int owner, int kind, int held, Vec3 at, Vec3 way, float pace, float width, float height, int left) implements CustomPacketPayload {
    public static final Type<StillPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "still"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StillPayload> STREAM_CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeVarInt(p.id); b.writeVarInt(p.owner); b.writeByte(p.kind); b.writeInt(p.held); b.writeVec3(p.at); b.writeVec3(p.way);
                b.writeFloat(p.pace); b.writeFloat(p.width); b.writeFloat(p.height); b.writeShort(p.left);
            },
            b -> new StillPayload(b.readVarInt(), b.readVarInt(), b.readByte(), b.readInt(), b.readVec3(), b.readVec3(), b.readFloat(), b.readFloat(), b.readFloat(), b.readShort()));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(StillPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.ClientStills.receive(payload));
    }
}
