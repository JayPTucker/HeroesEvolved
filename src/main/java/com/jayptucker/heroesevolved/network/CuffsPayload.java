package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * A player's Dampener Cuffs ({@code capture/Cuffs}): whether they wear them, whether they are struggling (everyone near
 * sees the body thrash), how far out they are, and, for the wearer alone, which arrow key comes next ({@code want}, -1
 * for watchers) and how long a hit has stopped them ({@code paused} ticks).
 */
public record CuffsPayload(int entity, boolean cuffed, boolean struggling, float progress, int want, int paused) implements CustomPacketPayload {
    public static final Type<CuffsPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "cuffs"));
    public static final StreamCodec<ByteBuf, CuffsPayload> STREAM_CODEC = StreamCodec.of((buf, p) -> {
        buf.writeInt(p.entity);
        buf.writeBoolean(p.cuffed);
        buf.writeBoolean(p.struggling);
        buf.writeFloat(p.progress);
        buf.writeByte(p.want);
        buf.writeShort(Math.min(p.paused, Short.MAX_VALUE));
    }, buf -> new CuffsPayload(buf.readInt(), buf.readBoolean(), buf.readBoolean(), buf.readFloat(), buf.readByte(), buf.readShort()));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(CuffsPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.CuffsClient.accept(payload));
    }
}
