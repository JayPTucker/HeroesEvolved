package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.vibe.BreachSnapshot;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.Nullable;

/**
 * What a viewer sees through one breach mouth: where the mouth stands here ({@code center}, turned to {@code yaw},
 * {@code normal} the way through it), where its other mouth stands ({@code farCenter}, {@code farYaw}, {@code farNormal})
 * and the terrain round that far mouth. {@code route} says what a shot crossing this mouth does: nothing (a glimpse or
 * a scene's window), leave the far mouth in this world, or leave for another world. Clients use it to move their own
 * copy of a shot through at once, as the server does. {@code doorway}: it is one side of a real door instead
 * ({@code vibe/Doorway}), square, seen and walked through only along {@code normal}, and nothing shot goes through it. A
 * payload with no snapshot ends the view (the breach shut).
 */
public record BreachViewPayload(int id, Vec3 center, float yaw, Vec3 normal, Vec3 farCenter, float farYaw, Vec3 farNormal,
                                int ticks, int route, float wide, boolean doorway, @Nullable BreachSnapshot snapshot) implements CustomPacketPayload {
    public static final int ROUTE_NONE = 0, ROUTE_SAME_WORLD = 1, ROUTE_OTHER_WORLD = 2;
    /** A window or door of the usual size. */
    public BreachViewPayload(int id, Vec3 center, float yaw, Vec3 normal, Vec3 farCenter, float farYaw, Vec3 farNormal, int ticks, int route,
                             @Nullable BreachSnapshot snapshot) {
        this(id, center, yaw, normal, farCenter, farYaw, farNormal, ticks, route, 1, false, snapshot);
    }

    /** Half as wide and half as tall as it opens ({@code wide}: how many times as wide as a plain one, {@code VibeGeometry.WIDE}). */
    public double width() { return doorway ? com.jayptucker.heroesevolved.vibe.Doorway.WIDTH : com.jayptucker.heroesevolved.vibe.VibeGeometry.PORTAL_WIDTH * wide; }
    public double height() { return doorway ? com.jayptucker.heroesevolved.vibe.Doorway.HEIGHT : com.jayptucker.heroesevolved.vibe.VibeGeometry.PORTAL_HEIGHT * (wide > 1 ? com.jayptucker.heroesevolved.vibe.VibeGeometry.WIDE_TALL : 1); }

    public static final Type<BreachViewPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "breach_view"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BreachViewPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeVarInt(payload.id);
                buf.writeBoolean(payload.snapshot != null);
                if (payload.snapshot == null) return;
                buf.writeVec3(payload.center);
                buf.writeFloat(payload.yaw);
                buf.writeVec3(payload.normal);
                buf.writeVec3(payload.farCenter);
                buf.writeFloat(payload.farYaw);
                buf.writeVec3(payload.farNormal);
                buf.writeVarInt(payload.ticks);
                buf.writeByte(payload.route);
                buf.writeFloat(payload.wide);
                buf.writeBoolean(payload.doorway);
                payload.snapshot.write(buf);
            },
            buf -> {
                int id = buf.readVarInt();
                if (!buf.readBoolean()) return ended(id);
                return new BreachViewPayload(id, buf.readVec3(), buf.readFloat(), buf.readVec3(), buf.readVec3(), buf.readFloat(),
                        buf.readVec3(), buf.readVarInt(), buf.readByte(), buf.readFloat(), buf.readBoolean(), BreachSnapshot.read(buf));
            });

    public static BreachViewPayload ended(int id) { return new BreachViewPayload(id, Vec3.ZERO, 0, Vec3.ZERO, Vec3.ZERO, 0, Vec3.ZERO, 0, ROUTE_NONE, null); }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(BreachViewPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.effects.BreachViewClient.accept(payload));
    }
}
