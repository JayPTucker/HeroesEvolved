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
 * Cuts of Hiro's sword hanging in the air ({@code time/HangingCuts}), for everyone who can see them: each is sent once, point by
 * point, as it is left there, and by its number when it lands or goes. The client draws the very points the server asks.
 */
public record HangingCutsPayload(int owner, int what, List<Line> lines) implements CustomPacketPayload {
    public static final int HANG = 0, LAND = 1, GONE = 2;
    private static final int MOST = 64;

    public record Line(int id, int kind, List<Vec3> inner, List<Vec3> tip) {}

    public static final Type<HangingCutsPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "hanging_cuts"));
    public static final StreamCodec<RegistryFriendlyByteBuf, HangingCutsPayload> STREAM_CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeVarInt(p.owner); b.writeByte(p.what); b.writeByte(p.lines.size());
                for (Line line : p.lines) {
                    b.writeVarInt(line.id); b.writeByte(line.kind);
                    int n = Math.min(MOST, Math.min(line.inner.size(), line.tip.size()));
                    b.writeByte(n);
                    if (n == 0) continue;
                    // The first point in full, the rest from it: a cut is a few blocks long wherever in the world it is.
                    Vec3 from = line.tip.getFirst();
                    b.writeVec3(from);
                    for (int i = 0; i < n; i++) { near(b, line.inner.get(i).subtract(from)); near(b, line.tip.get(i).subtract(from)); }
                }
            },
            b -> {
                int owner = b.readVarInt(), what = b.readByte(), count = b.readUnsignedByte();
                List<Line> lines = new ArrayList<>(count);
                for (int k = 0; k < count; k++) {
                    int id = b.readVarInt(), kind = b.readByte(), n = b.readUnsignedByte();
                    List<Vec3> inner = new ArrayList<>(n), tip = new ArrayList<>(n);
                    if (n > 0) {
                        Vec3 from = b.readVec3();
                        for (int i = 0; i < n; i++) { inner.add(near(b).add(from)); tip.add(near(b).add(from)); }
                    }
                    lines.add(new Line(id, kind, inner, tip));
                }
                return new HangingCutsPayload(owner, what, lines);
            });

    private static void near(RegistryFriendlyByteBuf b, Vec3 v) { b.writeFloat((float) v.x); b.writeFloat((float) v.y); b.writeFloat((float) v.z); }
    private static Vec3 near(RegistryFriendlyByteBuf b) { return new Vec3(b.readFloat(), b.readFloat(), b.readFloat()); }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(HangingCutsPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.ClientCuts.receive(payload));
    }
}
