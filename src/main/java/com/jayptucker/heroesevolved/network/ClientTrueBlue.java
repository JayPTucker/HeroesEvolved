package com.jayptucker.heroesevolved.network;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/**
 * True Blue as this client knows it: whose hand this player could take or offer theirs to, and every one playing near,
 * between the last two ticks the server told of so it moves smoothly.
 */
public final class ClientTrueBlue {
    /** One playing. */
    public static final class Live {
        private TrueBluePayload was, now;
        private int quiet;

        private Live(TrueBluePayload first) { was = now = first; }

        public int id() { return now.id(); }
        public int aurora() { return now.aurora(); }
        public int sunborn() { return now.sunborn(); }
        public int spent() { return now.spent(); }
        /** Which side of the middle this one of the two stands on: 1 the right. */
        public int side(int entity) { return entity == now.aurora() ? now.side() : -now.side(); }
        public boolean stopped() { return now.stopped(); }
        /** Its age runs on by this client's own ticks, so a late word never holds it still. */
        public float age(float partial) { return now.age() + quiet - 1 + partial; }
        /** How far from the last word but one to the last: all the way, once nothing new has come for a tick. */
        private float k(float partial) { return quiet > 1 ? 1 : partial; }
        public Vec3 hands(float partial) { return was.hands().lerp(now.hands(), k(partial)); }
        public float stands(float partial) { return Mth.rotLerp(k(partial), was.stands(), now.stands()); }
        public float yaw(float partial) { return Mth.rotLerp(k(partial), was.yaw(), now.yaw()); }
        public float pitch(float partial) { return Mth.lerp(k(partial), was.pitch(), now.pitch()); }
        public float reach(float partial) { return Mth.lerp(k(partial), was.reach(), now.reach()); }
        public Vec3 way(float partial) { return Vec3.directionFromRotation(pitch(partial), yaw(partial)); }
        public boolean has(int entity) { return entity == now.aurora() || entity == now.sunborn(); }
    }

    private static final Map<Integer, Live> LIVE = new HashMap<>();
    private static HandsPayload hands = HandsPayload.NONE;
    private static int left;

    private ClientTrueBlue() {}

    static void hands(HandsPayload payload) { hands = payload; left = payload.ticks(); }

    static void run(TrueBluePayload payload) {
        if (payload.age() < 0) { LIVE.remove(payload.id()); return; }
        Live live = LIVE.get(payload.id());
        if (live == null) { LIVE.put(payload.id(), new Live(payload)); return; }
        live.was = live.now; live.now = payload; live.quiet = 0;
    }

    /** One client tick. One whose end never arrived is forgotten, so nobody is left held in place. */
    public static void tick() {
        if (left > 0) left--;
        for (Live live : LIVE.values()) live.quiet++;
        LIVE.values().removeIf(live -> live.quiet > 20);
    }

    public static Collection<Live> live() { return LIVE.values(); }

    /** The one this body is one of the two in, or null. */
    public static Live of(int entity) {
        for (Live live : LIVE.values()) if (live.has(entity)) return live;
        return null;
    }

    /** What the Combo key would do about it for this player ({@link HandsPayload}); its partner is -1 when there is nobody. */
    public static HandsPayload hands() { return hands; }
    /** Ticks left of a hand held out. */
    public static int left() { return left; }

    public static void clear() { LIVE.clear(); hands = HandsPayload.NONE; left = 0; }
}
