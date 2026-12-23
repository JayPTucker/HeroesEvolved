package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Who this player could fire True Blue with ({@code combo/TrueBlue}), sent when it changes: {@code partner} (an entity id,
 * or -1 for nobody) is {@link #NEAR}, or this player's own hand is out to them ({@link #MINE}), or theirs is out to this
 * player ({@link #THEIRS}), for {@code ticks} more.
 */
public record HandsPayload(int partner, int kind, int ticks) implements CustomPacketPayload {
    public static final int NEAR = 0, MINE = 1, THEIRS = 2;
    public static final HandsPayload NONE = new HandsPayload(-1, NEAR, 0);
    public static final Type<HandsPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "hands"));
    public static final StreamCodec<RegistryFriendlyByteBuf, HandsPayload> STREAM_CODEC = StreamCodec.of(
            (b, p) -> { b.writeVarInt(p.partner + 1); b.writeVarInt(p.kind); b.writeVarInt(Math.max(0, p.ticks)); },
            b -> new HandsPayload(b.readVarInt() - 1, b.readVarInt(), b.readVarInt()));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(HandsPayload payload, IPayloadContext context) { context.enqueueWork(() -> ClientTrueBlue.hands(payload)); }
}
