package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * The Super meter for the HUD's eclipse gauge ({@code combat/SuperMeter}), sent only when what it shows changes.
 *
 * @param charge  0 to 100
 * @param role    the chosen class's role ("offense", "defense", "support"), or "" with no class
 * @param action  the chosen class node's id (its icon and name), or ""
 * @param rank    the Super Level, 1 to 5 ({@code SuperMeter.TOP}), or 0 before it opens
 * @param casts   casts of the chosen Ultimate so far (its next Super Level needs some)
 * @param running whether the Super is playing now
 */
public record SuperMeterPayload(float charge, String role, String action, int rank, int casts, boolean running) implements CustomPacketPayload {
    public static final Type<SuperMeterPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "super_meter"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SuperMeterPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, SuperMeterPayload::charge,
            ByteBufCodecs.stringUtf8(16), SuperMeterPayload::role,
            ByteBufCodecs.stringUtf8(96), SuperMeterPayload::action,
            ByteBufCodecs.VAR_INT, SuperMeterPayload::rank,
            ByteBufCodecs.VAR_INT, SuperMeterPayload::casts,
            ByteBufCodecs.BOOL, SuperMeterPayload::running,
            SuperMeterPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(SuperMeterPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientSuper.receive(payload));
    }
}
