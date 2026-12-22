package com.jayptucker.heroesevolved.redshift;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The places, reaches and timings Redshift's server and its drawing share: how far apart the late images stand, how fast
 * the light comes down a road, how a pass gathers speed and lets it go, where a front is at each tick. A foe is hit on the
 * tick the light is drawn going through it because both ask here.
 */
public final class RedshiftGeometry {
    private RedshiftGeometry() {}

    // ---- The road and its light

    /** Blocks between late images on a run; a pass or a lap lays them closer. */
    public static final double SPACING = 4, CLOSE = 2;
    /** How far to each side of the road the light on it reaches, before the body it meets. */
    public static final double HALF = .85;
    /** Blocks a tick the light comes down a road, and the ticks between a stop and its setting off. */
    public static final double LIGHT = 1.7;
    public static final int BEHIND = 14;
    /** The most images a road may hold past red, and the longest road there is. */
    public static final int MOST = 24;
    public static final double LONGEST = 200;
    /** Ticks from a road's last footfall before its images start going home on their own, and between one and the next. */
    public static final int LINGER = 50, SOFT_EVERY = 14, SOFT = 12;

    /** Three images at Level 1, five at 10, seven at 20, nine at 30. */
    public static int images(int level) { return 3 + 2 * Math.clamp(level / 10, 0, 3); }

    /** How far light has gone {@code e} ticks after setting off at {@code v} blocks a tick: it turns, then comes. */
    public static double go(double e, double v) { return e <= 0 ? 0 : v * (e - 1.2 * (1 - Math.exp(-e / 1.2))); }

    /** The ticks light at {@code v} takes over {@code blocks}. */
    public static double when(double blocks, double v) {
        double e = blocks / v + 1.2;
        for (int i = 0; i < 4; i++) e += (blocks - go(e, v)) / v;
        return Math.max(0, e);
    }

    /** How fast light must come so a whole road of {@code length} is home within {@code ticks}. */
    public static double hurry(double length, double ticks) { return Math.max(LIGHT, length / Math.max(4, ticks - 1.2)); }

    // ---- The run

    /** Blocks of running to top speed (half on a road), the top itself in sprints, and what counts as flat out. */
    public static final double GATHER = 20, FLAT_OUT = .85;
    public static double top(int level) { return 3 + 5 * (Math.clamp(level, 1, 30) - 1) / 29.0; }
    /** Blocks run flat out with every image out that close the Starbow. */
    public static final double STARBOW = 60;
    /** The stride's phase, a tick, for blocks covered: long strides, never a blur of legs. */
    public static float stride(double blocks) { return (float) Math.min(.78, blocks * .72); }

    // ---- A pass along a path (Flyby, Orbit, Horizon)

    /** How much of a pass's time is spent gathering its speed. */
    public static final double RISE = .28;
    /** The share of a path covered at {@code k} of its time: gathered over {@link #RISE}, then steady to the end. */
    public static double pass(double k) {
        k = Math.clamp(k, 0, 1);
        return (k < RISE ? k * k / (2 * RISE) : k - RISE / 2) / (1 - RISE / 2);
    }
    /** When (0 to 1 of its time) a pass has covered {@code share} of its path. */
    public static double passed(double share) {
        double s = Math.clamp(share, 0, 1) * (1 - RISE / 2);
        return s < RISE / 2 ? Math.sqrt(2 * RISE * s) : s + RISE / 2;
    }

    // ---- Moves

    public static final double FLYBY = 10, FLYBY_LINE = 14, FLYBY_STRAIGHT = 24, FLYBY_PACE = 1.55, BESIDE = .95;
    public static final double ORBIT = 8, ORBIT_PACE = 1.45, SWEEP = 3;
    public static final int SWEEP_TICKS = 9, SWEEP_HITS = 4;
    public static final double HORIZON = 160;
    /** Slow Light's reach round its road, the least images it needs, and how it goes red and lets go. */
    public static final double SLOW = 16;
    public static final int SLOW_IN = 10, SLOW_OUT = 12;
    /** A wake: how near the road catches, how far behind the first is dragged, how far apart. */
    public static final double WAKE = 2.4, WAKE_LAG = 2.6, WAKE_GAP = 1.15, CURL = 2.6;
    public static final int WAKE_TICKS = 100, CURL_TICKS = 60, OPEN_TICKS = 200, OPEN_LONG = 600;
    /** How fast an open road carries whoever steps on it. */
    public static final double CARRIES = 1.15;

    // ---- Bow Shock's front

    public static final double FRONT_PACE = 1.35, FRONT_THROWN = 2.1, NEEDLE_PACE = 2.6;
    public static final double FRONT_REACH = 16, FRONT_FAR = 24, NEEDLE_REACH = 32;
    public static final int FRONT_STANDS = 120, SLAM_WARNS = 9;
    public static final double SLAM = 5;
    /** How far off a foe may be for a move made right after a dodge: the dodge itself has carried them five blocks. */
    public static final double DODGED = 9;
    /** Half as wide as it will be, for {@code straight} blocks run in a line before it: 1.6 to 3. */
    public static double front(double straight) { return 1.6 + 1.4 * Math.clamp(straight / 40, 0, 1); }
    /** Where a front is {@code e} ticks after it is let go: quick away, easing at the end of its reach. */
    public static double frontAt(double e, double pace, double reach) {
        double k = Math.clamp(e * pace / reach, 0, 1.35);
        return reach * (k < .7 ? k : .7 + .3 * (1 - Math.pow(1 - Math.min(1, (k - .7) / .65), 1.6)));
    }
    public static int frontTicks(double pace, double reach) { return (int) Math.ceil(1.35 * reach / pace); }

    // ---- Past Red

    public static final int PAST_RED = 160, LEFT = 40, LEFT_MOST = 200;
    /** Ticks a runner is Left Behind after {@code held} ticks past red: two seconds, and one for each past eight. */
    public static int left(int held) { return Math.min(LEFT_MOST, LEFT + Math.max(0, held - PAST_RED)); }

    // ---- Signatures and Supers

    /** Long Exposure: the shutter opens, everyone in it is caught, it closes; how far it reaches. */
    public static final int EXPOSE = 8, SHUTTER = 60;
    public static final double EXPOSURE = 16;
    /** The Long Way Round: gone by, the first ring, and home. */
    public static final int GONE = 18, ROUND = 58;
    public static final double WARNING = 64;
    /** Dark Star: how wide the ring is run, how long it holds, when it lets go. */
    public static final double STAR = 7;
    /** How far off Doppler tells who is coming from who is going. */
    public static final double DOPPLER = 32;
    public static final int STAR_IN = 14, STAR_ENDS = 100;
    /** How far the ring's runner has gone round, in radians, at {@code e}: faster and faster until the light can't leave. */
    public static double starTurn(double e) { double k = Math.min(1, e / STAR_IN); return .55 * STAR_IN * k * k * k + 1.65 * Math.max(0, e - STAR_IN); }
    public static final double LATE_RADIUS = 12, RUN_RADIUS = 24;
    public static final int LATE_TICKS = 160, RUN_TICKS = 240;

    // ---- Shapes both sides walk

    /** A point {@code r} out from {@code centre} at {@code angle} on the ground. */
    public static Vec3 round(Vec3 centre, double r, double angle) { return centre.add(Math.cos(angle) * r, 0, Math.sin(angle) * r); }

    /** Between two yaws in degrees, the short way. */
    public static float yaw(float a, float b, float k) { return a + Mth.wrapDegrees(b - a) * k; }

    public static float yaw(Vec3 way) { return (float) Math.toDegrees(Math.atan2(-way.x, way.z)); }
}
