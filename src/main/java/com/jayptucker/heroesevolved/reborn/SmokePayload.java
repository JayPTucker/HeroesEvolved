package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** The smoke over where the light came down ({@link Smoke}): whether there is any, how thick it stands (1, thinner as it burns out), and where. */
public record SmokePayload(float thick, BlockPos crater, float yaw) implements CustomPacketPayload {
    public static final SmokePayload NONE = new SmokePayload(0, BlockPos.ZERO, 0);
    public static final Type<SmokePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "reborn_smoke"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SmokePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, SmokePayload::thick, BlockPos.STREAM_CODEC, SmokePayload::crater, ByteBufCodecs.FLOAT, SmokePayload::yaw, SmokePayload::new);

    public CrashGeometry.Place place() { return new CrashGeometry.Place(crater, yaw); }
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(SmokePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.reborn.CrashClient.heard(payload));
    }
}
