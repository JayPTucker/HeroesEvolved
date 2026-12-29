package com.jayptucker.heroesevolved.speed;

import net.minecraft.util.Mth;

/** Every reach and every tick of Superspeed's wake and its five keys, read by the server and by what's drawn. */
public final class WakeGeometry {
    private WakeGeometry() {}

    // ---- The wake
    /** How far to either side of a runner it takes things, how long it is at a jog and flat out, and while they can't stop. */
    public static final double WIDE = 2, SHORT = 3, LONG = 12, CANT_STOP = 24;
    /** Slower than this (blocks a tick) nothing comes; this fast, it's as long as it gets. */
    public static final double JOG = .32, FLAT_OUT = 1.9;
    /** Where the first one hangs, and how far apart the rest are at the most. */
    public static final double FIRST = 1.9, GAP = 1.25;
    /** How far a thing swings out for each block back and each radian turned, and the widest it ever gets. */
    public static final double SWING = .55, WIDEST = 4.5;
    /** How long a foe's off its feet, and a person; how long after a throw before it can be picked up again. */
    public static final int OFF_FEET = 60, PERSON = 20, AGAIN = 40;
    /** What being caught costs, and what a wall or a tree costs on the way. */
    public static final float BRUSH = 2, KNOCK = 2;
    /** What each one past their sparks costs in pace, and the slowest it ever makes them. */
    public static final double WEIGHS = .1, SLOWEST = .35;
    /** The most that ever comes. */
    public static final int MOST = 16;

    public static int sparks(int level) { return level >= 20 ? 7 : level >= 10 ? 5 : 3; }
    public static double length(double pace, boolean haul, boolean cantStop) {
        if (cantStop) return CANT_STOP;
        return (SHORT + (LONG - SHORT) * Math.clamp((pace - JOG) / (FLAT_OUT - JOG), 0, 1)) * (haul ? 1.5 : 1);
    }
    /** How far back the {@code i}th of {@code n} is, in a wake this long. */
    public static double place(int i, int n, double length) {
        return FIRST + i * Math.min(GAP, Math.max(.45, (length - FIRST) / Math.max(1, n - 1)));
    }
    /** What's left of their pace with {@code over} more than they can drag without noticing. */
    public static double pace(int over) { return Math.max(SLOWEST, 1 - WEIGHS * Math.max(0, over)); }

    // ---- Letting go
    /** What it does to whatever it hits: this and their tier. A wall's half as much again. */
    public static final float THROWN = 4;
    /** How fast it goes on, for how fast they were. */
    public static double thrown(double pace) { return Mth.clamp(pace * .85 + .45, .7, 2.4); }
    /** A stop with nothing behind them throws what's in front of them this far. */
    public static final double AHEAD = 4.5;
    /** The longest skid, how wide it burns, and how long somebody who stops in the air hangs there. */
    public static final int SKID = 20, HANGS = 20;
    public static final double SKID_WIDE = 1.8;
    /** A hairpin: how far the end of the wake reaches as it comes round. */
    public static final double WHIP = 7;

    // ---- Accelerate
    /** Winding up, on the spot. */
    public static final int WINDS = 20;
    public static final double KICK = 8, SWERVE = 6, GONE = 6;

    // ---- Blitz
    public static final double BLITZ = 14, LINE = 10, PAST = 2.2, SHOULDER = 6, SNATCH = 14, DIVE = 24, DIVE_WIDE = 3;
    public static final int LINE_MOST = 6, LINE_EVERY = 3;

    // ---- Wind Arms
    public static final double CLAP = 8, CLAP_WIDE = 3, TIDY = 12, BLOWN_BACK = 10;
    public static final int WEDGE = 80;

    // ---- Cyclone
    public static final double LAP = 6.5, TIGHT = 3;
    /** One lap, a tight one, and how long a ring goes along with them. */
    public static final int LAPS = 12, TIGHTS = 30, ALONG = 80, UP = 14;
}
