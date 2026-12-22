package com.jayptucker.heroesevolved.aurora;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Aurora's shared numbers: the tick each move does its thing and how far the drawing and the server both reach. The art
 * ({@code client/effects/setpiece/AuroraArt}) reads the same ones, so the aurora goes taut on the tick the foe is torn
 * loose, a ring reaches a body on the tick it is thrown, and a Lode strikes where it is drawn.
 */
public final class AuroraGeometry {
    private AuroraGeometry() {}

    // Pull: the aurora reaches out (the plan), goes taut, tears loose and carries it home.
    public static final int PULL_TAUT = 8, PULL_TEAR = 11, PULL_HOME = 22;
    public static final double PULL_RANGE = 16, PULL_RANGE_GROWN = 24;
    // Ribbons: the whip leaves the hand, reaches, coils round, lifts.
    public static final int WHIP_OUT = 3, WHIP_LANDS = 7, COILED = 13, LIFTED = 26;
    public static final double RIBBON_RANGE = 14, LASH_RANGE = 9;
    // Lode Volley: the throw, the flight home, blocks a tick.
    public static final int VOLLEY_THROW = 4;
    public static final double LODE_SPEED = 1.6, FLECHETTE_SPEED = 3, LODE_RANGE = 26, FLECHETTE_RANGE = 52, GRIND = 2.6, SAWRING = 4.2;
    // Repulse: the ring lets go, how wide, and how fast it runs out.
    public static final int REPULSE_FIRES = 4, REPULSE_FULL = 34, WAVE_TICKS = 8;
    public static final double REPULSE_TAP = 4.8, REPULSE_MOST = 10.5;
    // The domes.
    public static final double DOME = 3.4, HAVEN = 6.4, MAGNETOSPHERE = 12;
    public static final int DOME_RISE = 6, FRONT_TICKS = 16, PERFECT = 6;
    // Pull's evolution Mass Driver: a slug through hoops.
    public static final int DRIVER_CHARGE = 30;
    public static final double DRIVER_RANGE = 48;
    // Lodestar's cone.
    public static final double LODESTAR_RANGE = 14, LODESTAR_CONE = .62;
    // Rail Line.
    public static final int RAIL_OUT = 6;
    public static final double RAIL_IRON = 40, RAIL_BLOCK = 24, RAIL_SPEED = 1.35;
    // Anvil Call.
    public static final int ANVIL_FORMS = 20, ANVIL_LANDS = 26;
    public static final double ANVIL_HEIGHT = 12, ANVIL_RADIUS = 3.2;
    // Curtain: a wall across the aim.
    public static final double CURTAIN_WIDTH = 9, CURTAIN_HEIGHT = 4;
    public static final int CURTAIN_TICKS = 240;
    // Scrapstorm.
    public static final int STORM_GATHERS = 24, STORM_THROWS = 118, STORM_LANDS = 136;
    public static final double STORM_RADIUS = 9;
    /** How high it carries what it holds. */
    public static final double STORM_LIFTS = 3.4;
    // Pole Shift: the ground is told in red light, everything is thrown up, hangs, is slammed down.
    public static final int SHIFT_FLIPS = 18, SHIFT_HANGS = 34, SHIFT_SLAMS = 110;
    public static final double SHIFT_RADIUS = 20, SHIFT_HEIGHT = 9;
    // Field Lens.
    public static final double LENS_RADIUS = 1.7;
    public static final int LENS_TICKS = 300;
    // Supers.
    public static final int TIDE_RISES = 30, TIDE_CRASHES = 74, DOME_TICKS = 240, LIGHTS_TICKS = 300;
    public static final double TIDE_LENGTH = 26, TIDE_WIDTH = 7, LIGHTS_RADIUS = 40;

    public static double pullRange(int level) { return Mth.lerp((level - 1) / 29.0, PULL_RANGE, PULL_RANGE_GROWN); }

    /** The Repulse ring's radius when let go after {@code held} ticks. */
    public static double repulse(int held) { return Mth.lerp(Math.clamp(held / (double) REPULSE_FULL, 0, 1), REPULSE_TAP, REPULSE_MOST); }

    /** How far a wave that ends at {@code reach} has run at {@code t} ticks after it let go: fast, then easing. */
    public static double wave(double reach, double t) {
        double k = Math.clamp(t / WAVE_TICKS, 0, 1);
        return reach * (1 - (1 - k) * (1 - k));
    }
    /** The tick (after letting go) that wave reaches {@code distance}. */
    public static int waveReaches(double reach, double distance) {
        double k = 1 - Math.sqrt(Math.max(0, 1 - Math.min(1, distance / reach)));
        return Math.max(1, (int) Math.round(k * WAVE_TICKS));
    }

    /** The rail's point at {@code k} (0 the start, 1 the far end): it sags up into an arch, higher the longer it is. */
    public static Vec3 rail(Vec3 from, Vec3 to, double k) {
        double arch = Math.min(3, from.distanceTo(to) * .07);
        return from.lerp(to, k).add(0, 4 * arch * k * (1 - k), 0);
    }
    public static int railTicks(Vec3 from, Vec3 to) { return (int) Math.max(4, Math.round(from.distanceTo(to) / RAIL_SPEED)); }

    /** Where the i-th of {@code n} orbiting Lodes stands round a body, in the server's and the drawing's own turn. */
    public static Vec3 orbit(Vec3 centre, double radius, int i, int n, double time) {
        double a = time * .32 + i * Math.PI * 2 / Math.max(1, n);
        return centre.add(Math.cos(a) * radius, Math.sin(time * .1 + i) * .12, Math.sin(a) * radius);
    }

    /**
     * A thrown Lode at {@code k} of its flight: a straight line from the hand to its end, bowed {@code bow} out to one
     * side and a little up, so three thrown at once spread and close on the same point.
     */
    public static Vec3 lode(Vec3 from, Vec3 to, double bow, double k) {
        k = Math.clamp(k, 0, 1);
        Vec3 way = to.subtract(from);
        double d = way.length(), out = Math.sin(Math.PI * k) * Math.min(2, d * .12);
        Vec3 side = new Vec3(-way.z, 0, way.x);
        side = side.lengthSqr() < 1e-6 ? Vec3.ZERO : side.normalize();
        return from.add(way.scale(k)).add(side.scale(bow * out)).add(0, Math.abs(bow) * out * .25, 0);
    }
    public static int lodeTicks(Vec3 from, Vec3 to, boolean needle) {
        return Math.max(2, (int) Math.ceil(from.distanceTo(to) / (needle ? FLECHETTE_SPEED : LODE_SPEED)));
    }
}
