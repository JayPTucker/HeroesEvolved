package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Sylar has the player by the throat ({@code story/sylar/SylarDrain}), sent to that player alone: who holds them
 * ({@code sylar}, an entity id, for the eyes drawn to his), where their feet were and where he lifts them, and the game
 * times the grip began, the drain began and he lets go (-1 while not yet known; sent again when they are). Their own
 * client moves them along {@code SylarGrip.held} and tightens the view by {@code SylarGrip.choke}
 * ({@code client/SylarGripView}). {@code start} below 0: it's over, let go of everything now.
 */
public record SylarGripPayload(int sylar, Vec3 from, Vec3 hold, long start, long drain, long release) implements CustomPacketPayload {
    public static final Type<SylarGripPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "sylar_grip"));
    public static final SylarGripPayload NONE = new SylarGripPayload(-1, Vec3.ZERO, Vec3.ZERO, -1, -1, -1);

    public static final StreamCodec<RegistryFriendlyByteBuf, SylarGripPayload> STREAM_CODEC = StreamCodec.of(
            (b, v) -> {
                b.writeVarInt(v.sylar);
                b.writeDouble(v.from.x); b.writeDouble(v.from.y); b.writeDouble(v.from.z);
                b.writeDouble(v.hold.x); b.writeDouble(v.hold.y); b.writeDouble(v.hold.z);
                b.writeLong(v.start); b.writeLong(v.drain); b.writeLong(v.release);
            },
            b -> new SylarGripPayload(b.readVarInt(), new Vec3(b.readDouble(), b.readDouble(), b.readDouble()),
                    new Vec3(b.readDouble(), b.readDouble(), b.readDouble()), b.readLong(), b.readLong(), b.readLong()));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(SylarGripPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.SylarGripView.receive(payload));
    }

    public static void send(ServerPlayer player, SylarGripPayload payload) { PacketDistributor.sendToPlayer(player, payload); }
}
