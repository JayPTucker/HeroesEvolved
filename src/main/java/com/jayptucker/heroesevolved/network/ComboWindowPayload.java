package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * A first press opened a combo window ({@code starter} pressed on {@code target}; {@code combo} is the one this player
 * would make with them; {@code ticks} left to answer), or closed it ({@code ticks} 0; {@code played} if the second press
 * came). Sent to the starter and to every partner who could answer.
 */
public record ComboWindowPayload(int starter, int target, String combo, int ticks, boolean played) implements CustomPacketPayload {
    public static final Type<ComboWindowPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "combo_window"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ComboWindowPayload> STREAM_CODEC = StreamCodec.of(
            (b, p) -> { b.writeVarInt(p.starter); b.writeVarInt(p.target); b.writeUtf(p.combo, 64); b.writeVarInt(p.ticks); b.writeBoolean(p.played); },
            b -> new ComboWindowPayload(b.readVarInt(), b.readVarInt(), b.readUtf(64), b.readVarInt(), b.readBoolean()));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(ComboWindowPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientCombo.window(payload));
    }
}
