package com.jayptucker.heroesevolved.signal;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

/**
 * What there is in the Signalman's hall besides him and his blows ({@link SignalFight} says so whenever it changes): everybody's own steps, what they have
 * already done to him and he hasn't felt yet, the brass caps on the rail, and, at the end, who is over whose shoulder.
 */
public record HungPayload(List<Steps> steps, List<Hit> hits, List<Cap> caps, List<Carried> carried) implements CustomPacketPayload {
    /** One blow of yours, stopped at {@code at} on its {@code way} to him; the more it will take, the bigger. */
    public record Hit(Vec3 at, Vec3 way, float size) {}
    /** One cap, and the tick somebody came near it, or -1. */
    public record Cap(Vec3 at, long lit) {}
    /** Number {@code who} of the seven is over the shoulder of {@code by}, by entity id; or, with {@code by} -1, on their own feet in the hall. */
    public record Carried(int by, int who) {}

    public static final HungPayload NOTHING = new HungPayload(List.of(), List.of(), List.of(), List.of());
    public static final Type<HungPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "hung"));
    public static final StreamCodec<FriendlyByteBuf, HungPayload> STREAM_CODEC = StreamCodec.of((buf, p) -> {
        buf.writeCollection(p.steps, (b, s) -> s.write(b));
        buf.writeCollection(p.hits, (b, h) -> { b.writeVec3(h.at); b.writeVec3(h.way); b.writeFloat(h.size); });
        buf.writeCollection(p.caps, (b, c) -> { b.writeVec3(c.at); b.writeVarLong(c.lit + 1); });
        buf.writeCollection(p.carried, (b, c) -> { b.writeVarInt(c.by + 1); b.writeVarInt(c.who); });
    }, buf -> new HungPayload(buf.readList(Steps::read), buf.readList(b -> new Hit(b.readVec3(), b.readVec3(), b.readFloat())),
            buf.readList(b -> new Cap(b.readVec3(), b.readVarLong() - 1)), buf.readList(b -> new Carried(b.readVarInt() - 1, b.readVarInt()))));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    // ---------------------------------------------------------------- the client's own
    private static HungPayload now = NOTHING;
    public static HungPayload now() { return now; }
    public static void show(HungPayload next) { now = next; }
    public static void handle(HungPayload payload, IPayloadContext context) { context.enqueueWork(() -> now = payload); }
}
