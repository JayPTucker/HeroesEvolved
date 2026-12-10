package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.journal.Objectives;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** The Journal's Objectives buttons: claim a reward ({@code claim}), or follow an objective on screen ({@code AUTO}, {@code HIDDEN} or an id). */
public record ObjectiveActionPayload(String id, boolean claim) implements CustomPacketPayload {
    public static final Type<ObjectiveActionPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "objective_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ObjectiveActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(64), ObjectiveActionPayload::id,
            ByteBufCodecs.BOOL, ObjectiveActionPayload::claim,
            ObjectiveActionPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(ObjectiveActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            if (payload.claim()) Objectives.claim(player, payload.id());
            else Objectives.track(player, payload.id());
        });
    }

    public static void send(String id, boolean claim) { PacketDistributor.sendToServer(new ObjectiveActionPayload(id, claim)); }
}
