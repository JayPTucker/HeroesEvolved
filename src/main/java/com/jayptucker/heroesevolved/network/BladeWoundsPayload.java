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
 * Player {@code who} has the burst blade's pieces in them since game time {@code from}, or (-1) no longer
 * (endgame/BladeWounds; drawn by client/hole/WoundLayer). To everyone, whatever world they are in: it outlives the End.
 */
public record BladeWoundsPayload(UUID who, long from) implements CustomPacketPayload {
    public static final Type<BladeWoundsPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "blade_wounds"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BladeWoundsPayload> STREAM_CODEC =
            StreamCodec.composite(UUIDUtil.STREAM_CODEC, BladeWoundsPayload::who, ByteBufCodecs.VAR_LONG, BladeWoundsPayload::from, BladeWoundsPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(BladeWoundsPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.hole.LastCutClient.wounds(payload.who, payload.from));
    }
}
