package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * An electrokinetic's stored Charge ({@code electro/ElectroService}), for themselves (the HUD's meter) and everyone
 * watching (the field their body wears, {@code client/ElectroChargeField}). Sent on the server tick after it changes and
 * when someone starts watching; {@code charge} -1 means the body no longer holds any (the power or the player is gone).
 */
public record ChargeStatePayload(int entity, int charge, int flags) implements CustomPacketPayload {
    /** A move was just refused for lack of Charge: the meter shakes. */
    public static final int REFUSED = 1;

    public static final Type<ChargeStatePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "charge_state"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ChargeStatePayload> STREAM_CODEC = StreamCodec.of(
            (b, p) -> { b.writeVarInt(p.entity); b.writeVarInt(p.charge + 1); b.writeByte(p.flags); },
            b -> new ChargeStatePayload(b.readVarInt(), b.readVarInt() - 1, b.readByte()));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(ChargeStatePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.ClientCharge.receive(payload));
    }
}
