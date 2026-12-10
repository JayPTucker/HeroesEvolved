package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * A body folded through space appears where it lands at once (Trade Places, Trello #271). Vanilla's teleport packet
 * slides a mob there over three ticks, which across 30 blocks reads as it skating through the air. Send it after the
 * teleport packet, which it follows on the same connection.
 */
public record SnapBodyPayload(int entity, double x, double y, double z) implements CustomPacketPayload {
    public static final Type<SnapBodyPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "snap_body"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SnapBodyPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SnapBodyPayload::entity,
            ByteBufCodecs.DOUBLE, SnapBodyPayload::x,
            ByteBufCodecs.DOUBLE, SnapBodyPayload::y,
            ByteBufCodecs.DOUBLE, SnapBodyPayload::z,
            SnapBodyPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(SnapBodyPayload payload, IPayloadContext context) {
        com.jayptucker.heroesevolved.client.ClientSnap.snap(payload);
    }

    /** Everyone who sees {@code body} draws it where it now stands, without a slide. */
    public static void send(Entity body) {
        PacketDistributor.sendToPlayersTrackingEntity(body, new SnapBodyPayload(body.getId(), body.getX(), body.getY(), body.getZ()));
    }
}
