package com.jayptucker.heroesevolved.flight;

import net.minecraft.world.phys.Vec3;

/** Flight's numbers, read by the server and by the art: a ring fills as the feet arrive, and a gust gets there as it is seen to. */
public final class FlightGeometry {
    private FlightGeometry() {}

    // ---- Height
    /** Blocks of falling that make somebody as fast as they get, and with Ram Air. */
    public static final double FULL = 20, RAM_AIR = 14;
    /** One more for every so many blocks fallen, on top of a blow's 3. */
    public static final double BLOW = 3, PER = 4;
    /** Blocks fallen without touching anything that light Terminal; how long it's free; the longest it lasts. */
    public static final double TERMINAL = 40;
    public static final int TERMINAL_TICKS = 160, TERMINAL_MOST = 300, BLACK_OUT = 40;
    /** Ticks after a blow given or taken that count as a fight; a stall; how far up somebody with nothing left gets before one. */
    public static final int FIGHT = 120, STALL = 20;
    public static final double STALLS = 10;
    /** The longest the slate line under a flyer is drawn. */
    public static final double LINE = 64;

    /** How much of a fall a blow can use, at a Level: four and half the Level more, a point for four blocks. */
    public static double room(int level) { return PER * (4 + Math.min(level, 20) / 2.0); }
    public static double blow(double fallen, int level) { return BLOW + Math.min(fallen / PER, 4 + Math.min(level, 20) / 2.0); }
    /** Ribbons off the boots, then the hands, then the shoulders. */
    public static int ribbons(int level) { return level >= 20 ? 6 : level >= 10 ? 4 : 2; }

    // ---- The five moves
    public static final double BEAT = 4, KICK = 6, BRAKE = 10, BRAKE_WIDE = 2.2, PASS_WIDE = 2.4;
    public static final int PASS = 14, BRAKE_TICKS = 8;
    /** Meteor Drop: how wide it lands, tap or hold; the line it runs through; the wind of a pull-out; how far the stamp throws you. */
    public static final double DROP = 3.2, RUN = 11, LONG = 14, PULL = 4.5, STAMP = 6;
    /** Ticks its ring stands before anyone can start to fall. */
    public static final int WIND_UP = 7, OVER = 22;
    public static double dropRadius(double swift) { return DROP + 1.6 * Math.clamp(swift, 0, 1); }
    public static final double HOOK_REACH = 7, HOOK_CLIMB = 24, HOOK_FRIEND = 10;
    public static final int HOOK_PLAYER = 40;
    /** Tempest: rings a small one, one built up by laps; the column of still air; how far it goes out when it's flown down. */
    public static final float SMALL = .3F, GREAT = .62F;
    /** A Twister's ring at full size, how long it takes to form, and how far off it draws from. */
    public static final float RING = 6;
    public static final int FORMS = 10;
    public static double draws(double radius) { return radius * 2.2 + 1; }
    public static final double STILL = 4, FLAT = 8, STRING = 5, KITE = 8;
    public static final int SMALL_LIFE = 80, GREAT_LIFE = 160, STILL_LIFE = 160;

    // ---- The tree
    public static final int LOOP = 20, FLY_ZONE = 10;
    public static final double LOOP_RADIUS = 4, ZONE = 16, BACKWASH = 4, NEEDLE = 2;
    public static final double WARM_RADIUS = 1.8, WARM_HEIGHT = 18;

    /** Up, over and back, at {@code k} of the way round: from where they were, along the way they were going. */
    public static Vec3 loop(Vec3 way, double k) {
        double a = Math.PI * 2 * k;
        return way.scale(Math.sin(a) * LOOP_RADIUS).add(0, (1 - Math.cos(a)) * LOOP_RADIUS, 0);
    }
    /** Meteor Drop flat out: up, over, and down on their heads. */
    public static Vec3 over(Vec3 from, Vec3 to, double k) { return from.lerp(to, k).add(0, Math.sin(Math.PI * Math.pow(k, .8)) * 5, 0); }
}
