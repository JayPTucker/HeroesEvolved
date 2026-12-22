package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** The point of a Worldwalker's blade standing in the ground at {@code at} ({@code worldwalking/Waymarks}), {@code fresh} if it was driven in just now; or gone. */
public record WaymarkPayload(int id, BlockPos at, boolean fresh, boolean gone) implements CustomPacketPayload {
    public static final Type<WaymarkPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "waymark"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WaymarkPayload> STREAM_CODEC = StreamCodec.of(
            (b, p) -> { b.writeVarInt(p.id); b.writeBlockPos(p.at); b.writeBoolean(p.fresh); b.writeBoolean(p.gone); },
            b -> new WaymarkPayload(b.readVarInt(), b.readBlockPos(), b.readBoolean(), b.readBoolean()));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(WaymarkPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.ClientWaymarks.accept(payload));
    }
}
