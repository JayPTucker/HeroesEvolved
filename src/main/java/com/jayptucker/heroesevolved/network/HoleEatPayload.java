package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * The black hole is eating the End (endgame/hole/HoleEater; 2.0 part one): its heart, the game time it began eating, and
 * its schedule (endgame/hole/HoleGeometry#schedule), so this client flies each block in as the server takes it. A
 * {@code start} of -1 stops the drawing (the hole was closed).
 */
public record HoleEatPayload(Vec3 core, long start, float[] schedule) implements CustomPacketPayload {
    public static final Type<HoleEatPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "hole_eat"));
    public static final StreamCodec<RegistryFriendlyByteBuf, HoleEatPayload> STREAM_CODEC = StreamCodec.of((buf, p) -> {
        buf.writeDouble(p.core.x); buf.writeDouble(p.core.y); buf.writeDouble(p.core.z);
        buf.writeVarLong(p.start + 1);
        buf.writeVarInt(p.schedule.length);
        for (float f : p.schedule) buf.writeFloat(f);
    }, buf -> {
        Vec3 core = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
        long start = buf.readVarLong() - 1;
        int n = buf.readVarInt();
        if (n < 0 || n > 4096) throw new IllegalArgumentException("A black hole schedule of " + n + " steps");
        float[] schedule = new float[n];
        for (int i = 0; i < n; i++) schedule[i] = buf.readFloat();
        return new HoleEatPayload(core, start, schedule);
    });

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(HoleEatPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.hole.HoleEatClient.eat(payload.core, payload.start, payload.schedule));
    }
}
