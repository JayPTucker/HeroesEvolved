package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * What a player's client needs for the move they can make with somebody else ({@code combo/TrueBlue}): whether their power has one at all
 * ({@code able}), whether they have it switched on, and the wait left with its full length (ticks). Sent at login and whenever it changes
 * (checked every half second).
 */
public record ComboStatePayload(boolean able, boolean enabled, int cooldown, int cooldownTotal) implements CustomPacketPayload {
    public static final Type<ComboStatePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "combo_state"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ComboStatePayload> STREAM_CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeBoolean(p.able);
                b.writeBoolean(p.enabled);
                b.writeVarInt(p.cooldown);
                b.writeVarInt(p.cooldownTotal);
            },
            b -> new ComboStatePayload(b.readBoolean(), b.readBoolean(), b.readVarInt(), b.readVarInt()));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(ComboStatePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientCombo.set(payload));
    }
}
