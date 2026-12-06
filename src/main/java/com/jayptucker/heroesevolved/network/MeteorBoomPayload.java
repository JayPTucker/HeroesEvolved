package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * A meteor's boom ({@code meteor/Meteors.boom}): where it went off, whether it was a great one, what it was
 * ({@code MeteorGeometry.Boom}: a landing, a burst in the sky, a piece breaking off) and how much of the rock was left to
 * make it ({@code MeteorGeometry.left}). Sent at once to everyone who will hear it; each client works out from its own
 * distance when the ground jolts and when the sound arrives ({@code client/MeteorBooms}).
 */
public record MeteorBoomPayload(Vec3 at, boolean great, int boom, float left) implements CustomPacketPayload {
    public static final Type<MeteorBoomPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "meteor_boom"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MeteorBoomPayload> STREAM_CODEC = StreamCodec.of((buf, p) -> {
        buf.writeDouble(p.at.x); buf.writeDouble(p.at.y); buf.writeDouble(p.at.z);
        buf.writeBoolean(p.great);
        buf.writeByte(p.boom);
        buf.writeFloat(p.left);
    }, buf -> new MeteorBoomPayload(new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()), buf.readBoolean(),
            buf.readByte(), buf.readFloat()));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(MeteorBoomPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.MeteorBooms.accept(payload));
    }
}
