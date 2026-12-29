package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * role: 0 released, 1 entering, 2 controlling, 3 resisting, 4 shared sight, 5 choosing an order. {@code hold} is 1 for somebody whose body
 * is being walked now; {@code way} is which way the telepath's own body goes on running, in degrees and one more (0 when it stands).
 */
public record MindStatePayload(int role, int entity, int ticks, int resistance, int cue, int nonce, int hold, int way) implements CustomPacketPayload {
    public static final Type<MindStatePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "mind_state"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MindStatePayload> STREAM_CODEC = StreamCodec.of(
        (b,p) -> { b.writeVarInt(p.role); b.writeVarInt(p.entity); b.writeVarInt(p.ticks); b.writeVarInt(p.resistance); b.writeVarInt(p.cue); b.writeVarInt(p.nonce); b.writeVarInt(p.hold); b.writeVarInt(p.way); },
        b -> new MindStatePayload(b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt()));
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public static void handle(MindStatePayload p, IPayloadContext c) { c.enqueueWork(() -> com.jayptucker.heroesevolved.client.TelepathyClient.update(p)); }
}
