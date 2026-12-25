package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * The beat a body keeps ({@code vibe/Beats}), for whoever may see its ring: the tick a ring lands on and how many to the next,
 * how far it is still being drawn into step, how many blows have counted, how long it is open and known, and how many ticks
 * either side of the landing count for whoever has it. Sent when it changes; the client draws the ring from it every frame.
 * {@code ticks} 0 takes it away.
 */
public record BeatPayload(int entity, double base, float period, float shift, long joined, int count, int need, int open, int ticks,
                          int owner, float window) implements CustomPacketPayload {
    public static final Type<BeatPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "beat"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BeatPayload> STREAM_CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeVarInt(p.entity); b.writeDouble(p.base); b.writeFloat(p.period); b.writeFloat(p.shift); b.writeLong(p.joined);
                b.writeByte(p.count); b.writeByte(p.need); b.writeShort(p.open); b.writeShort(p.ticks); b.writeVarInt(p.owner); b.writeFloat(p.window);
            },
            b -> new BeatPayload(b.readVarInt(), b.readDouble(), b.readFloat(), b.readFloat(), b.readLong(), b.readByte(), b.readByte(),
                    b.readShort(), b.readShort(), b.readVarInt(), b.readFloat()));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(BeatPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.ClientBeats.receive(payload));
    }
}
