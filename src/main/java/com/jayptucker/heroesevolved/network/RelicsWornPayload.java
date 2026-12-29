package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Which relics a player has on their body ({@code item/RelicsWorn}'s bits), and how much daylight shows in the Lighthouse Lens (0 to 3; and {@code LAMP_UP}, the Red Signal Lamp burning all the way up). Drawn by {@code client/RelicLayer}. */
public record RelicsWornPayload(int entity, int what, int light) implements CustomPacketPayload {
    public static final Type<RelicsWornPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "relics_worn"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RelicsWornPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, RelicsWornPayload::entity, ByteBufCodecs.VAR_INT, RelicsWornPayload::what, ByteBufCodecs.VAR_INT, RelicsWornPayload::light, RelicsWornPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(RelicsWornPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientRelicsWorn.set(payload));
    }
}
