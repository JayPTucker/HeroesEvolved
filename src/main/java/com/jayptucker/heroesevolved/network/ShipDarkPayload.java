package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * The folded dark across the freighter's bow as it hangs now ({@code reborn/Ship}, drawn by {@code client/effects/setpiece/ShipArt}).
 *
 * @param there  whether there is any
 * @param corner the ship's first block
 * @param parted the level's tick Tomas put his hands up to it; {@link #SHUT} with nobody at it, {@link #OPEN} drawn aside long since
 */
public record ShipDarkPayload(boolean there, BlockPos corner, long parted) implements CustomPacketPayload {
    public static final long SHUT = -1, OPEN = 0;
    public static final ShipDarkPayload NONE = new ShipDarkPayload(false, BlockPos.ZERO, SHUT);

    public static final Type<ShipDarkPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "ship_dark"));
    public static final StreamCodec<ByteBuf, ShipDarkPayload> STREAM_CODEC = StreamCodec.of((buf, p) -> {
        buf.writeBoolean(p.there);
        if (!p.there) return;
        BlockPos.STREAM_CODEC.encode(buf, p.corner);
        buf.writeLong(p.parted);
    }, buf -> buf.readBoolean() ? new ShipDarkPayload(true, BlockPos.STREAM_CODEC.decode(buf), buf.readLong()) : NONE);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(ShipDarkPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.effects.setpiece.ShipArt.told(payload));
    }
}
