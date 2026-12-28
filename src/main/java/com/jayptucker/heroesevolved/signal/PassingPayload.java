package com.jayptucker.heroesevolved.signal;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.dungeon.TunnelGeometry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Where the light of the 9:14 is ({@link Passing} says so whenever that changes): in the hall or on the line before it, which rails sing
 * ({@code lines}, a bit each) and which of them has it standing at the end ({@code lit}), how long they sing, how far it has got with that or with its run,
 * and whether it is held at red meanwhile.
 */
public record PassingPayload(boolean hall, Phase phase, int lines, int lit, int sings, int age, boolean red) implements CustomPacketPayload {
    public enum Phase { QUIET, SINGS, RUNS }
    public static final PassingPayload NONE = new PassingPayload(false, Phase.QUIET, 0, 0, 1, 0, false);
    public static final Type<PassingPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "passing"));
    public static final StreamCodec<FriendlyByteBuf, PassingPayload> STREAM_CODEC = StreamCodec.of((buf, p) -> { buf.writeBoolean(p.hall); buf.writeEnum(p.phase); buf.writeByte(p.lines); buf.writeByte(p.lit); buf.writeVarInt(p.sings); buf.writeVarInt(p.age); buf.writeBoolean(p.red); },
            buf -> new PassingPayload(buf.readBoolean(), buf.readEnum(Phase.class), buf.readByte(), buf.readByte(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean()));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    // ---------------------------------------------------------------- the client's own
    private static PassingPayload now = NONE;
    private static long since, turned = -1000;
    public static PassingPayload now() { return now; }
    /** Ticks into what it is doing. */
    public static double age(double time) { return now.age + (now.red ? 0 : Math.max(0, time - since)); }
    /** How red it is, 0 to 1: half a second to come up, and rather less to go. */
    public static float red(double time) {
        double k = Math.clamp((time - turned) / (now.red ? 8 : 6), 0, 1);
        return (float) (now.red ? k : 1 - k);
    }
    public static double nose(double time) { return TunnelGeometry.nose(now.hall, now.phase == Phase.RUNS ? age(time) : 0); }
    public static void show(PassingPayload next, long time) {
        if (next.red != now.red) turned = time;
        now = next;
        since = time;
    }
    public static void forget() { now = NONE; turned = -1000; }
    public static void handle(PassingPayload payload, IPayloadContext context) { context.enqueueWork(() -> show(payload, context.player().level().getGameTime())); }
}
