package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * A combo you are in began ({@code ticks} long, on {@code target}, with {@code partner}), or ended ({@code ticks} 0):
 * the client holds you in place and frames the three of you with the combo camera. Sent to each of the two players.
 */
public record ComboRunPayload(int target, int partner, int ticks, String combo) implements CustomPacketPayload {
    public static final Type<ComboRunPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "combo_run"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ComboRunPayload> STREAM_CODEC = StreamCodec.of(
            (b, p) -> { b.writeVarInt(p.target); b.writeVarInt(p.partner); b.writeVarInt(p.ticks); b.writeUtf(p.combo, 64); },
            b -> new ComboRunPayload(b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readUtf(64)));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(ComboRunPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientCombo.run(payload));
    }
}
