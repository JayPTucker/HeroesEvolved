package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

/**
 * A player's Journal Objectives ({@code journal/Objectives}, Trello #295): one state per objective in
 * {@code Objectives.ALL}'s order (0 open, 1 done with its reward waiting, 2 claimed), what the tracker follows, and what
 * was just done for the toast ("" none, an id, or {@code *N} for several at once).
 */
public record ObjectivesPayload(List<Integer> states, String tracked, String toast) implements CustomPacketPayload {
    public static final Type<ObjectivesPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "objectives"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ObjectivesPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(256)), ObjectivesPayload::states,
            ByteBufCodecs.stringUtf8(64), ObjectivesPayload::tracked,
            ByteBufCodecs.stringUtf8(64), ObjectivesPayload::toast,
            ObjectivesPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(ObjectivesPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.ClientObjectives.set(payload));
    }

    public static void send(ServerPlayer player, List<Integer> states, String tracked, String toast) {
        PacketDistributor.sendToPlayer(player, new ObjectivesPayload(List.copyOf(states), tracked, toast));
    }
}
