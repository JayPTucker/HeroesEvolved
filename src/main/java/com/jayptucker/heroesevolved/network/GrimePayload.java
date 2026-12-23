package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

/**
 * Player {@code who} has the fall's dirt and blood on them since game time {@code from} ({@code on}), or is clean again
 * (newworld/Grime; drawn by render/LastDayGrimeLayer). To everyone, whatever world they are in. {@code from} can be before
 * the world began: a night slept through moves it back.
 */
public record GrimePayload(UUID who, boolean on, long from) implements CustomPacketPayload {
    public static final Type<GrimePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "grime"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GrimePayload> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, GrimePayload::who, ByteBufCodecs.BOOL, GrimePayload::on, ByteBufCodecs.VAR_LONG, GrimePayload::from, GrimePayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(GrimePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.newworld.GrimeClient.set(payload.who, payload.on, payload.from));
    }
}
