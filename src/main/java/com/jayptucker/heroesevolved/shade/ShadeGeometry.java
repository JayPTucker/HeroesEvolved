package com.jayptucker.heroesevolved.shade;

import net.minecraft.world.phys.Vec3;

/**
 * Shade's numbers that both the server and the drawing need: how far a shadow reaches, when a hand that has crept over the
 * ground strikes, how big the Hand Shadows are. Ticks unless it says blocks. Nothing here looks at light: that is
 * {@link Shadows}.
 */
public final class ShadeGeometry {
    private ShadeGeometry() {}

    // ---- The rule

    /** Blocks of lit ground your shadow can stretch over at Level 1, and how many more by Level 30. */
    /** How far the evening through a seam, and an Aurora's glow at night, throw shadows (blocks). */
    public static final double SEAM_LIGHT = 10, AURORA_LIGHT = 8;
    public static final double LIT = 6, LIT_MORE = 6;
    /** Blocks it can go in all: dark ground costs nothing, but it ends somewhere. */
    public static final double DARK = 32;
    /** Block light that makes ground lit. */
    public static final int BRIGHT = 8;
    /** The longest a body's shadow is drawn or counted, and the shortest. */
    public static final double LONGEST = 16, SHORTEST = .7;
    /** The half width of a shadow, for "is this in it". */
    public static final double HALF = .55;
    /** How far a torch in somebody's hand lights the ground, which no light engine knows about. */
    public static final double HELD_LIGHT = 5;

    public static double lit(int level) { return LIT + LIT_MORE * (Math.clamp(level, 1, 30) - 1) / 29.0; }

    /** How many shadows you cast: 2, 4, 6 and 8 at Levels 1, 10, 20 and 30. */
    public static int shadows(int level) { return level >= 30 ? 8 : level >= 20 ? 6 : level >= 10 ? 4 : 2; }

    /** A shadow goes round corners and up walls from Level 6, and over water and gaps from Level 10. */
    public static final int WALLS = 6, WATER = 10, EVENING = 20;

    // ---- Rule 5: the shadow moves first

    /** Ticks a hand takes over the ground: this many to start, and one for every so many blocks. */
    public static final int CREEP = 6;
    public static final double CREEP_SPEED = 2.6;
    /** From touching their shadow to the blow: the hand comes up behind them. */
    public static final int RISE = 5;

    /** When a hand sent {@code far} blocks touches. */
    public static int touch(double far) { return CREEP + (int) Math.round(far / CREEP_SPEED); }

    // ---- Underhand

    /** The longest a hand waits in their shadow, and what waiting all that time makes of the blow. */
    public static final int WAIT = 60;
    public static final double WAITED = 2.2;
    public static final double LANDING = 3;
    public static final int TRIP_AT = 5;

    // ---- Go Under

    /** Ticks down, and up again. */
    public static final int DROP = 3, COME_UP = 5;
    /** The farthest shadow you can come up out of, along the ground. */
    public static final double STEP = 24;
    /** Ticks you can lie on lit ground, and with Long Breath. */
    public static final int BREATH = 80, LONG_BREATH = 200;
    /** In the shadow of somebody who can hunt you. */
    public static final int RIDE_PLAYER = 200;
    /** How far down a fall into your own shadow finds the ground. */
    public static final double FALL = 200;
    /** Blocks a tick: on lit ground, and on dark. (A sprint is .281.) */
    public static final double FLAT_LIT = .42, FLAT_DARK = .56;
    /** The Evening Road: how far, and how low the sun or the moon must be (the sine of its height). In front of a lamp. */
    public static final double ROAD = 200, ROAD_LAMP = 64, ROAD_LOW = .42;
    /** A body lying flat. */
    public static final float THICK = .2F;

    // ---- Stay Put

    public static final int HELD = 60, HANDS_UP = 6, SNARE = 600, DOWN_AFTER = 20, DOWN_TICKS = 40;
    /** The great hand that catches you. */
    public static final double CATCH = 24;

    // ---- Lights Out

    public static final double LIGHT_RANGE = 24, DUSK = 12, PATCH = 3, RUN_AHEAD = 10;
    public static final int COVERED = 600, PATCH_TICKS = 200, HAND_SHUTS = 7;

    // ---- Hand Shadows

    /** The Crocodile: up, open, shut. */
    public static final int CROC_UP = 6, CROC_BITE = 12, CROC_GONE = 24, CROC_GROWS = 40;
    public static final double CROC_LONG = 3.4;
    /** The Stag: how long it runs, and how fast. */
    public static final int STAG_TICKS = 26;
    public static final double STAG_SPEED = .85;
    /** The Owl's glide. */
    public static final int OWL_TICKS = 100;
    public static final double OWL_SPEED = .72;
    /** The Tortoise. */
    public static final int SHELL_TICKS = 80, SHELL_SHUTS = 7;
    public static final double SHELL = 2;
    /** The Heron: drawn back, and then once. */
    public static final int HERON_BACK = 7, HERON_IN = 9;
    public static final double HERON_LONG = 5.5;

    /** How big a Hand Shadow is made by the light beside you: nearer is bigger, as on any wall. */
    public static double handSize(double toLamp, boolean lamp, boolean larger) {
        double size = lamp ? Math.clamp(2.4 - toLamp * .14, 1, 2.2) : 1;
        return larger ? 3 : size;
    }

    // ---- Turnabout

    public static final int STANDS_UP = 12, LISTENS = 160, LONG_LEASH = 80, RUNS_BY = 80, RESTLESS = 40;
    /** How much taller than its owner a shadow stands. */
    public static final double TALL = 2;
    /** The runaway: blocks a tick, and how near you have to tread. */
    public static final double RUNS = .3, TREAD = 1.3;

    // ---- Signatures

    public static final double LOW_SUN = 24;
    public static final int LOW_SUN_TICKS = 60, LOW_SUN_CLOSES = 66, LOW_SUN_HEAP = 78;
    public static final int CUT_LOOSE_AT = 9, CUT_LOOSE_TICKS = 300, CUT_LOOSE_BOSS = 160;

    // ---- Supers

    public static final int FALLS_DARK = 8, FALLS_BLOWS = 40, FALLS_LIGHT = 54, FALLS_SHADOWS = 60, FALLS_BODIES = 70;
    public static final double FALLS_RANGE = 18;
    public static final int HANDS_UP_AT = 14, HANDS_TICKS = 200;
    public static final double HANDS_RADIUS = 7;
    public static final int NIGHT_TICKS = 300, NIGHT_FALLS = 24;
    public static final double NIGHT = 32;

    // ---- Shared with the drawing

    /** Where the hand of shadow is as it creeps: {@code age} ticks in, of a way {@code far} long, as a share of it. */
    public static double crept(double age, double far) {
        double k = Math.clamp(age / touch(far), 0, 1);
        return k * k * (3 - 2 * k);
    }

    /** Behind a body: where a hand rises that strikes it from the side it isn't looking. */
    public static Vec3 behind(Vec3 feet, float yaw, double away) {
        double a = Math.toRadians(yaw);
        return feet.add(Math.sin(a) * away, 0, -Math.cos(a) * away);
    }
}
