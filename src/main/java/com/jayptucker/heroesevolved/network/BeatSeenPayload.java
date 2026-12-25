package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.vibe.Beats;
import com.jayptucker.heroesevolved.vibe.Doors;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Sent just ahead of a blow by a client that can see a beat's ring: the tick it was showing when the key went down, so the
 * server judges what the player saw and not when it heard of it. {@code wide}: they asked for a wider moment to strike.
 * {@code op} {@link #STRIDE}: no blow, but a jump that caught the ring round their own running feet.
 */
public record BeatSeenPayload(int op, double shown, boolean wide) implements CustomPacketPayload {
    public static final int BLOW = 0, STRIDE = 1, STUMBLE = 2, REACH = 3;
    public static final Type<BeatSeenPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "beat_seen"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BeatSeenPayload> STREAM_CODEC = StreamCodec.of(
            (b, p) -> { b.writeByte(p.op); b.writeDouble(p.shown); b.writeBoolean(p.wide); },
            b -> new BeatSeenPayload(b.readByte(), b.readDouble(), b.readBoolean()));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(BeatSeenPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer p) || !Double.isFinite(payload.shown)) return;
            switch (payload.op) {
                case BLOW -> Beats.saw(p, payload.shown, payload.wide);
                case STRIDE -> Doors.stride(p, true);
                case STUMBLE -> Doors.stride(p, false);
                case REACH -> Doors.reachThrough(p);
                default -> { }
            }
        });
    }
}
