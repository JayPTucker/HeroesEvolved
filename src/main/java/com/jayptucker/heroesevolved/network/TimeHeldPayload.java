package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Whether changed time holds this player (TimeHeld: 0 free, 1 slowed, 2 stopped), sent to them when it changes. */
public record TimeHeldPayload(int state) implements CustomPacketPayload {
    public static final Type<TimeHeldPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "time_held"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TimeHeldPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TimeHeldPayload::state, TimeHeldPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(TimeHeldPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.TimeHeldClient.set(payload.state));
    }
}
