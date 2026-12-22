package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.sword.Katana;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** The sender drew, sheathed or swung Hiro's sword just now (an {@link ArmPose}'s number), for everyone watching them to see. */
public record SwordMovePayload(int pose) implements CustomPacketPayload {
    public static final Type<SwordMovePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "sword_move"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SwordMovePayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, SwordMovePayload::pose, SwordMovePayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(SwordMovePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            ArmPose[] poses = ArmPose.values();
            if (context.player() instanceof ServerPlayer player && payload.pose() >= 0 && payload.pose() < poses.length)
                Katana.show(player, poses[payload.pose()]);
        });
    }
}
