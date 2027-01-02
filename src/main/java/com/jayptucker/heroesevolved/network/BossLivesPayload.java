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

/** A player's lives in the End's fight (Trello #257, {@code combat/BossLives}): how many they have lost, or -1 when they aren't in it, for the heads under the ability tiles. */
public record BossLivesPayload(int lost) implements CustomPacketPayload {
    public static final Type<BossLivesPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "boss_lives"));

    public static final StreamCodec<RegistryFriendlyByteBuf, BossLivesPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, BossLivesPayload::lost,
            BossLivesPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(BossLivesPayload payload, IPayloadContext context) {
        com.jayptucker.heroesevolved.client.ClientBossLives.set(payload.lost());
    }

    public static void send(ServerPlayer player, int lost) {
        PacketDistributor.sendToPlayer(player, new BossLivesPayload(lost));
    }
}
