package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * A new-world power's resource on its wielder, for themselves and everyone watching ({@code newpower/Reserve}):
 * {@code amount} and {@code capacity} in tenths, {@code glow} (the Overcharge gauge) in fiftieths, the surge's
 * {@code mode}, how far the body has {@code growth grown}, how much is {@code away} from the body, and the power's own
 * {@code flags}. A capacity of 0 means they no longer have it.
 */
public record ReserveStatePayload(int entity, String power, int amount, int capacity, int glow, int mode, int growth, int away, int flags)
        implements CustomPacketPayload {
    public static final Type<ReserveStatePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "reserve_state"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ReserveStatePayload> STREAM_CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeVarInt(p.entity); b.writeUtf(p.power, 32); b.writeVarInt(p.amount); b.writeVarInt(p.capacity); b.writeByte(p.glow);
                b.writeByte(p.mode); b.writeByte(p.growth); b.writeVarInt(p.away); b.writeVarInt(p.flags);
            },
            b -> new ReserveStatePayload(b.readVarInt(), b.readUtf(32), b.readVarInt(), b.readVarInt(), b.readByte(), b.readByte(), b.readByte(),
                    b.readVarInt(), b.readVarInt()));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(ReserveStatePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.ClientReserves.update(payload));
    }
}
