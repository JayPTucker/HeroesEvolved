package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.vibe.Passage;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * A client has carried its own player through the mouth it knows as {@code view}, and says where that put them, how fast they
 * go and which way they look ({@code Passage}). {@code op} {@link #READY}: it has been shown a mouth and will do so;
 * {@link #BACK}: they stepped back out of the doorway the way they came.
 */
public record BreachWalkPayload(int op, int view, Vec3 at, Vec3 velocity, float yaw, float pitch) implements CustomPacketPayload {
    public static final int READY = 0, THROUGH = 1, BACK = 2;
    public static final BreachWalkPayload IS_READY = new BreachWalkPayload(READY, 0, Vec3.ZERO, Vec3.ZERO, 0, 0);
    public static final Type<BreachWalkPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "breach_walk"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BreachWalkPayload> STREAM_CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeByte(p.op);
                if (p.op == READY) return;
                b.writeVarInt(p.view); b.writeVec3(p.at); b.writeVec3(p.velocity); b.writeFloat(p.yaw); b.writeFloat(p.pitch);
            },
            b -> {
                int op = b.readByte();
                return op == READY ? IS_READY : new BreachWalkPayload(op, b.readVarInt(), b.readVec3(), b.readVec3(), b.readFloat(), b.readFloat());
            });

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(BreachWalkPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer p)) return;
            if (payload.op == READY) Passage.ready(p);
            else Passage.walked(p, payload.view, payload.op == BACK, payload.at, payload.velocity, payload.yaw, payload.pitch);
        });
    }
}
