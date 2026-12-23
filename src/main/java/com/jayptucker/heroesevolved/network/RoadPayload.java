package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.redshift.Road;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/**
 * A Redshift's road ({@code redshift/Road}) for everyone who can see it: the steps laid since it was last told ({@code
 * whole}: all of them), where its images stand, and what it is doing. {@link #LIVE} it is being run or hangs where it was;
 * {@link #OPEN} it was left open for friends, for {@code ticks}; {@link #LIGHT} its light sets off after {@code delay} at
 * {@code speed} blocks a tick, {@code kind} an {@code Arrival.Kind} and {@code ticks} the entity it goes for or meets; {@link #GONE}.
 */
public record RoadPayload(int runner, int road, int state, boolean whole, float tail, List<Road.Point> points, List<Late> images,
                          int delay, float speed, int kind, int ticks) implements CustomPacketPayload {
    /** LEFT: it stands where it was laid, and its end stays there whatever becomes of its runner. */
    public static final int LIVE = 0, OPEN = 1, LIGHT = 2, GONE = 3, LEFT = 4;
    /** An image: how far along, how hard it runs, and whether it burns. */
    public record Late(float s, float force, boolean burning) {
        public static Late of(Road.Image i) { return new Late((float) i.s, i.force, i.burning()); }
    }

    public static final Type<RoadPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "road"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RoadPayload> STREAM_CODEC = StreamCodec.of((b, p) -> {
        b.writeVarInt(p.runner); b.writeVarInt(p.road); b.writeByte(p.state | (p.whole ? 8 : 0));
        if (p.state == GONE) return;
        b.writeFloat(p.tail);
        b.writeVarInt(p.points.size());
        Vec3 o = p.points.isEmpty() ? Vec3.ZERO : p.points.getFirst().at();
        if (!p.points.isEmpty()) b.writeVec3(o);
        for (Road.Point q : p.points) {
            b.writeFloat((float) (q.at().x - o.x)); b.writeFloat((float) (q.at().y - o.y)); b.writeFloat((float) (q.at().z - o.z));
            b.writeFloat(q.yaw()); b.writeFloat(q.phase()); b.writeByte(Math.round(q.pace() * 100) | (q.gap() ? 128 : 0)); b.writeFloat((float) q.s());
        }
        b.writeVarInt(p.images.size());
        for (Late i : p.images) { b.writeFloat(i.s); b.writeByte(Math.round(Math.clamp(i.force, 0, Road.LADEN) * 100) | (i.burning ? 128 : 0)); }
        b.writeVarInt(p.delay); b.writeFloat(p.speed); b.writeVarInt(p.kind); b.writeVarInt(p.ticks);
    }, b -> {
        int runner = b.readVarInt(), road = b.readVarInt(), head = b.readByte(), state = head & 7;
        boolean whole = (head & 8) != 0;
        if (state == GONE) return new RoadPayload(runner, road, GONE, true, 0, List.of(), List.of(), 0, 0, 0, 0);
        float tail = b.readFloat();
        int n = Math.min(b.readVarInt(), 4096);
        Vec3 o = n == 0 ? Vec3.ZERO : b.readVec3();
        List<Road.Point> points = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            Vec3 at = o.add(b.readFloat(), b.readFloat(), b.readFloat());
            float yaw = b.readFloat(), phase = b.readFloat();
            int pace = b.readByte() & 255;
            points.add(new Road.Point(at, yaw, phase, (pace & 127) / 100F, b.readFloat(), (pace & 128) != 0));
        }
        int m = Math.min(b.readVarInt(), 256);
        List<Late> images = new ArrayList<>(m);
        for (int i = 0; i < m; i++) { float s = b.readFloat(); int f = b.readByte() & 255; images.add(new Late(s, (f & 127) / 100F, (f & 128) != 0)); }
        return new RoadPayload(runner, road, state, whole, tail, points, images, b.readVarInt(), b.readFloat(), b.readVarInt(), b.readVarInt());
    });

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(RoadPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jayptucker.heroesevolved.client.ClientRoads.accept(payload));
    }
}
