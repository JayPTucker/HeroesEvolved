package com.jayptucker.heroesevolved.sonic;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Something that's still sounding: a note somebody left hanging, the singer's own voice, a foe's sword, a bell that was hit. All it
 * holds is when it began and how it goes; where its rings are is worked out ({@link SonicGeometry#rings}) by whoever asks.
 */
public final class Note {
    public enum Kind {
        /** Left where it was sung. */
        SUNG(true, true),
        /** A hum: they come to it, and its rings are only a hum. */
        HUM(true, false),
        /** A chord: friends its rings reach mend. */
        CHORD(true, false),
        /** Hung up high: its rings come down on whatever's under it. */
        BELL(true, true),
        /** At somebody's shoulder. */
        CARRIED(true, true),
        /** On a foe. */
        STUCK(true, true),
        /** The singer. One ring for everything they sing, and it's rose. */
        SELF(false, true),
        /** A noise a foe made. */
        THEIRS(false, false),
        /** One that isn't theirs to count: off a wall, off a goat, or sung again. */
        ECHO(false, true),
        /** Where they were, a moment ago: whoever was after them goes for it. */
        GHOST(false, false),
        /** Only to be looked at: a Super does its own hitting. */
        SHOWN(false, false);
        /** It's one of the two, three or four they can have. */
        public final boolean counts;
        /** One of its rings, by itself, pushes. */
        public final boolean nudges;
        Kind(boolean counts, boolean nudges) { this.counts = counts; this.nudges = nudges; }
    }
    private static int next;

    public final int id = next++;
    public final ServerPlayer owner;
    public final ServerLevel level;
    public Kind kind;
    /** Where it hangs, and the ground its rings run along. */
    Vec3 at, base;
    /** What it goes about with, or null. */
    Entity on;
    /** Its own ticks since it was sung, and how many of them go by in one of the world's. */
    double phase, rate = 1;
    /** When it stops singing (in its own ticks): the last ring runs on. */
    double stops;
    int period = SonicGeometry.PERIOD, way = SonicGeometry.OUT;
    double reach = SonicGeometry.REACH;
    /** What every ring of it is worth. */
    float loud = 1;
    /** Each of its rings strikes, and doesn't only push. */
    boolean hard;
    /** It's been round once already, or friends have kept it going. */
    boolean again, kept;
    long told = -1000;
    boolean gone;
    /** Which of its rings last reached each body. */
    final Map<Integer, Integer> met = new HashMap<>();
    final double[] radii = new double[SonicGeometry.MOST];
    final int[] which = new int[SonicGeometry.MOST];
    int out;
    /** For the lured, the goats and the rest: whoever it's about. */
    UUID about;

    Note(ServerPlayer owner, Kind kind, Vec3 at, double stops) {
        this.owner = owner; this.level = owner.serverLevel(); this.kind = kind; this.at = at; this.stops = stops;
        this.base = SonicGeometry.base(level, at, kind == Kind.BELL ? 14 : 6);
    }
    /** One ring, and that's all of it. */
    static Note once(ServerPlayer owner, Kind kind, Vec3 at) { return new Note(owner, kind, at, 1); }
    Note on(Entity e) { on = e; follow(); return this; }

    void follow() {
        if (on == null) return;
        at = kind == Kind.CARRIED ? SonicGeometry.shoulder(on, 1) : on.position().add(0, on.getBbHeight() * .6, 0);
        base = SonicGeometry.base(level, on.position().add(0, .1, 0), 6);
    }
    public Vec3 at() { return at; }
    public Vec3 base() { return base; }
    public Entity on() { return on; }
    public double phase() { return phase; }
    public double rate() { return rate; }
    public int way() { return way; }
    public int period() { return period; }
    public boolean over() { return kind == Kind.BELL; }
    public boolean sounding() { return phase < stops; }
    /** Nothing of it's left, not even its last ring. */
    boolean done() { return phase >= stops && phase > lastRing() + SonicGeometry.life(reach, way); }
    private double lastRing() { return Math.max(0, Math.ceil(stops / period) - 1) * period; }
    void rings() { out = SonicGeometry.rings(phase, stops, period, reach, way, radii, which); }
}
