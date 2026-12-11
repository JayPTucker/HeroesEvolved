package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Adds a little velocity to the receiving player's own, on their client: a force that holds for a while (a current, a
 * wind, a tide) and that they can walk against, jump in and fly through. A velocity packet ({@code hurtMarked}) is for
 * one blow: it replaces what the player was doing, so sent every tick it cancels their steps and their jumps. Sent a
 * tick at a time by whatever is pushing; on the ground a steady push of {@code v} a tick drifts a standing player about
 * {@code 2.2 v} a tick, and in the air (where nothing slows them) about {@code 11 v}.
 */
public record ImpulsePayload(float x, float y, float z) implements CustomPacketPayload {
    public static final Type<ImpulsePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "impulse"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ImpulsePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, ImpulsePayload::x, ByteBufCodecs.FLOAT, ImpulsePayload::y, ByteBufCodecs.FLOAT, ImpulsePayload::z, ImpulsePayload::new);
    /** The most one push may add, whatever was sent: this is a nudge, never a launch. */
    public static final double MOST = .6;

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void push(ServerPlayer player, Vec3 velocity) {
        if (velocity.lengthSqr() < 1e-8) return;
        PacketDistributor.sendToPlayer(player, new ImpulsePayload((float) velocity.x, (float) velocity.y, (float) velocity.z));
    }

    public static void handle(ImpulsePayload payload, IPayloadContext context) {
        var player = context.player();
        Vec3 push = new Vec3(payload.x(), payload.y(), payload.z());
        if (!Double.isFinite(push.lengthSqr()) || player.isSpectator() || player.isPassenger()) return;
        if (push.lengthSqr() > MOST * MOST) push = push.normalize().scale(MOST);
        player.setDeltaMovement(player.getDeltaMovement().add(push));
    }
}
