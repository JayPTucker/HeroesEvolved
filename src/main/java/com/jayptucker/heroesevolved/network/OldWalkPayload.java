package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** {@code body} walks in the old land of {@code land} for {@code ticks} more ({@code worldwalking/Walk}); 0: they are back. */
public record OldWalkPayload(int body, int land, int ticks) implements CustomPacketPayload {
    public static final Type<OldWalkPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "old_walk"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OldWalkPayload> STREAM_CODEC = StreamCodec.of(
            (b, p) -> { b.writeVarInt(p.body); b.writeVarInt(p.land); b.writeVarInt(p.ticks); }, b -> new OldWalkPayload(b.readVarInt(), b.readVarInt(), b.readVarInt()));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(OldWalkPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.ClientExiles.accept(payload));
    }
}
