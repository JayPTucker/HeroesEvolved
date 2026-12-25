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
 * Where a Mirage has walked on nothing ({@code mirage/AirWalk}), told to their friends, who can walk there too for a few
 * seconds: a cell and its height each, and how many ticks it has left. With nobody's id it tells a Mirage that their own
 * way has given out.
 */
public record FootingPayload(int walker, List<Vec3> steps, List<Integer> left) implements CustomPacketPayload {
    public static final Type<FootingPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "footing"));
    private static final int MOST = 200;
    public static final StreamCodec<RegistryFriendlyByteBuf, FootingPayload> STREAM_CODEC = StreamCodec.of((b, p) -> {
        b.writeVarInt(p.walker + 1);
        int n = Math.min(MOST, p.steps.size()), from = p.steps.size() - n;
        b.writeVarInt(n);
        for (int i = from; i < p.steps.size(); i++) { Vec3 at = p.steps.get(i); b.writeVarInt((int) at.x); b.writeVarInt((int) at.z); b.writeDouble(at.y); b.writeVarInt(Math.max(0, p.left.get(i))); }
    }, b -> {
        int walker = b.readVarInt() - 1, n = Math.min(MOST, b.readVarInt());
        List<Vec3> steps = new ArrayList<>(n);
        List<Integer> left = new ArrayList<>(n);
        for (int i = 0; i < n; i++) { int x = b.readVarInt(), z = b.readVarInt(); steps.add(new Vec3(x, b.readDouble(), z)); left.add(b.readVarInt()); }
        return new FootingPayload(walker, steps, left);
    });

    public static FootingPayload stop() { return new FootingPayload(-1, List.of(), List.of()); }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(FootingPayload payload, IPayloadContext context) { context.enqueueWork(() -> com.jayptucker.heroesevolved.client.ClientAirWalk.told(payload)); }
}
