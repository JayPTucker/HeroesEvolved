package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Who wears the mayor's sash (Trello #273): sent when a player comes in sight of a mayor and when one is chosen or
 * stands down, so the client can draw the sash ({@code client/MayorSashLayer}). The server marks a mayor with an entity
 * tag, which the client never sees.
 */
public record MayorPayload(int entity, boolean mayor) implements CustomPacketPayload {
    public static final Type<MayorPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "mayor"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MayorPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MayorPayload::entity,
            ByteBufCodecs.BOOL, MayorPayload::mayor,
            MayorPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(MayorPayload payload, IPayloadContext context) {
        com.jayptucker.heroesevolved.client.ClientMayors.set(payload.entity(), payload.mayor());
    }

    /** Everyone who can see {@code body} learns whether it wears the sash. */
    public static void show(Entity body, boolean mayor) {
        PacketDistributor.sendToPlayersTrackingEntity(body, new MayorPayload(body.getId(), mayor));
    }

    /** {@code player} learns whether {@code body} wears the sash. */
    public static void show(ServerPlayer player, Entity body, boolean mayor) {
        PacketDistributor.sendToPlayer(player, new MayorPayload(body.getId(), mayor));
    }
}
