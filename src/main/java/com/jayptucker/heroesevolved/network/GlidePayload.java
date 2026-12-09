package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * One tick of a glide ({@code combat/PowerCombos.glide}): the point on the path the player's own body should reach this
 * tick. The client sets its velocity to the gap from where it really is, so a tick that got no packet (the client's
 * ticks are not in step with the server's) is made up on the next one instead of being lost for good. Sending the step
 * as a velocity lost two to four blocks over a long climb, and a Super's kick landed beside the meteor it was for.
 */
public record GlidePayload(Vec3 to) implements CustomPacketPayload {
    public static final Type<GlidePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "glide"));
    /** The most a body is moved in one tick, catching up included: well inside the server's "moved too quickly" check. */
    public static final double MOST = 6;

    public static final StreamCodec<RegistryFriendlyByteBuf, GlidePayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeDouble(payload.to.x);
                buf.writeDouble(payload.to.y);
                buf.writeDouble(payload.to.z);
            }, buf -> new GlidePayload(new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble())));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    /** The velocity that takes a body at {@code from} to {@code to} this tick, no more than {@link #MOST}. */
    public static Vec3 step(Vec3 from, Vec3 to) {
        Vec3 gap = to.subtract(from);
        double length = gap.length();
        return length > MOST ? gap.scale(MOST / length) : gap;
    }

    public static void handle(GlidePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> context.player().setDeltaMovement(step(context.player().position(), payload.to)));
    }
}
