package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * What an absorber holds now (December 2026): the stolen power's path and whom it came from, both empty when nothing
 * is held. The client's rings ask it ({@link ClientPowerState#holds}), as they ask an empath's memory.
 */
public record AbsorptionPayload(String power, String from) implements CustomPacketPayload {
    public static final Type<AbsorptionPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "absorption"));
    public static final StreamCodec<RegistryFriendlyByteBuf, AbsorptionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, AbsorptionPayload::power,
            ByteBufCodecs.STRING_UTF8, AbsorptionPayload::from,
            AbsorptionPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(AbsorptionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientAbsorption.receive(payload));
    }
}
