package com.jayptucker.heroesevolved.dungeon;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * How the 9:14 hangs in its tunnel now ({@link Tunnel} sends it to whoever is near): which way it is with it, how many blocks further into
 * the hall it has come than where it was stopped, how many ticks that takes to be seen, and who is out of it already, a bit each.
 */
public record TrainPayload(Hang hang, float on, int over, int off) implements CustomPacketPayload {
    /** Stopped in the middle of its crash; or it has arrived, and lies where it was going. */
    public enum Hang { HELD, ARRIVED }
    public static final TrainPayload FIRST = new TrainPayload(Hang.HELD, 0, 0, 0);
    public static final Type<TrainPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "train"));
    public static final StreamCodec<FriendlyByteBuf, TrainPayload> STREAM_CODEC = StreamCodec.of((buf, p) -> { buf.writeEnum(p.hang); buf.writeFloat(p.on); buf.writeVarInt(p.over); buf.writeVarInt(p.off); },
            buf -> new TrainPayload(buf.readEnum(Hang.class), buf.readFloat(), buf.readVarInt(), buf.readVarInt()));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    // ---------------------------------------------------------------- the client's own
    private static TrainPayload now = FIRST;
    private static float from;
    private static long since;
    public static TrainPayload now() { return now; }
    /** How far on it is drawn. A dip goes in a jerk, and settles. */
    public static double on(long time, float partial) {
        if (now.over <= 0) return now.on;
        double k = Mth.clamp((time - since + partial) / now.over, 0, 1);
        return from + (now.on - from) * (1 - Math.pow(1 - k, 3));
    }
    public static void show(TrainPayload next, long time) {
        from = (float) on(time, 0);
        now = next;
        since = time;
    }
    public static void forget() { now = FIRST; from = 0; since = 0; }
    public static void handle(TrainPayload payload, IPayloadContext context) { context.enqueueWork(() -> show(payload, context.player().level().getGameTime())); }
}
