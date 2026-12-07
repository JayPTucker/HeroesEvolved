package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * A gifted mob as the client draws it ({@code gifted/GiftedMob}): which power's colour, its rarity, its state flags
 * ({@code GiftedMob.EVIL}, {@code CASTING}, {@code UNBOUND}, {@code SPENT}, {@code BOSS}, {@code STAGGERED},
 * {@code DAMPENED}, {@code WARDED}, {@code BREAKING}; -1 means it is no longer gifted), the pose of the move it is
 * winding up, that windup's length, how far the move bursts out of it ({@code GiftGeometry.around}: the cast ring is
 * drawn that wide; 0 for a move that doesn't), what is left of its ward (0 to 100) and its fight's phase (1 to 3).
 * Sent to everyone tracking the mob, on change and when they start tracking it.
 */
public record GiftedMobPayload(int entity, int power, int rarity, int flags, int pose, int windup, float area, int ward, int phase)
        implements CustomPacketPayload {
    public static final Type<GiftedMobPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "gifted_mob"));
    public static final StreamCodec<ByteBuf, GiftedMobPayload> STREAM_CODEC = StreamCodec.of((buf, p) -> {
        net.minecraft.network.VarInt.write(buf, p.entity);
        buf.writeByte(p.power);
        buf.writeByte(p.rarity);
        buf.writeShort(p.flags);
        buf.writeByte(p.pose);
        buf.writeShort(p.windup);
        buf.writeFloat(p.area);
        buf.writeByte(p.ward);
        buf.writeByte(p.phase);
    }, buf -> new GiftedMobPayload(net.minecraft.network.VarInt.read(buf), buf.readByte(), buf.readByte(), buf.readShort(), buf.readByte(),
            buf.readShort(), buf.readFloat(), buf.readByte(), buf.readByte()));

    /** The client forgets this mob's gift. */
    public static GiftedMobPayload gone(int entity) { return new GiftedMobPayload(entity, 0, 0, -1, 0, 0, 0, 0, 0); }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(GiftedMobPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.ClientGifted.accept(payload));
    }
}
