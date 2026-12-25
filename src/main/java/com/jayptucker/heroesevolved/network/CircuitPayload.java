package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/**
 * Who is on an electrokinetic's line ({@code electro/Circuit}), for everyone who can see them. Sent when it changes; the client
 * draws it every frame from where the bodies are then. A closing is sent as it begins, so the white front runs while the server
 * counts the same two ticks.
 */
public record CircuitPayload(int owner, int phase, boolean loop, List<Post> posts) implements CustomPacketPayload {
    /** The line is laid and waiting; its front is running; it is being kept closed; the current is coming home to its owner. */
    public static final int OPEN = 0, CLOSING = 1, KEPT = 2, DRUNK = 3;

    /** One thing on the line: a body by its id, or a place ({@code entity} -1). */
    public record Post(int entity, Vec3 at, int turns, boolean friend) {}

    public static final Type<CircuitPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "circuit"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CircuitPayload> STREAM_CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeVarInt(p.owner); b.writeByte(p.phase); b.writeBoolean(p.loop); b.writeByte(p.posts.size());
                for (Post post : p.posts) { b.writeInt(post.entity); b.writeVec3(post.at); b.writeByte(post.turns); b.writeBoolean(post.friend); }
            },
            b -> {
                int owner = b.readVarInt(), phase = b.readByte(); boolean loop = b.readBoolean(); int n = b.readUnsignedByte();
                List<Post> posts = new ArrayList<>(Math.min(n, 64));
                for (int i = 0; i < n; i++) posts.add(new Post(b.readInt(), b.readVec3(), b.readByte(), b.readBoolean()));
                return new CircuitPayload(owner, phase, loop, posts);
            });

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(CircuitPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.ClientCircuits.receive(payload));
    }
}
