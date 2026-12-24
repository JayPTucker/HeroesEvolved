package com.jayptucker.heroesevolved.duplication;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Where every one of a Duplicator stands and when, from the same numbers on the server and in the drawing. A crowd (a ring,
 * a gate of seven, a tide of sixty-four) is never entities: the server asks these for what it hits and each client asks
 * them for whom to draw.
 */
public final class DupGeometry {
    /** Ticks for one to open out like cut paper, and to fold shut. */
    public static final int SPLIT = 9, FOLD = 8;
    /** From one to the next in a row of paper people, hand in hand. */
    public static final double LINK = 1.36;
    /** The least health one of them can be left with by a split, and what the one left at home keeps. */
    public static final float LEAST = 4, HOME_HEARTS = 4;
    public static final double LEASH = 64, LONG_LEASH = 128, NEAR = 16;
    /** The most of them a Full House ever makes. */
    public static final int CROWD = 16;
    public static final int BESIDE = 60, HOUSE_LONGEST = 160;
    /** All Together: when everyone's blow lands. */
    public static final int STRIKE = 10;
    /** The pile that holds a foe up, and how high. */
    public static final double HELD_UP = 2.75;
    /** The step up off their own shoulders, and what a leg-up throws, in blocks a tick. */
    public static final double STEP_UP = 1.02, LEG_UP = 1.13;
    /** Scatter: radius of a tapped ring and of one held as long as it can be; ticks it takes to open, stands, and is gone. */
    public static final double RING = 5, WIDE_RING = 9;
    public static final int RING_OPENS = 8, RING_STANDS = 20, RING_ENDS = 28, RING_COUNT = 16;
    /** The row that runs straight on: how far, how long it takes, how many abreast. */
    public static final double ROW_FAR = 12;
    public static final int ROW_RUNS = 14, ROW_COUNT = 5;
    public static final double NET = 3.4;
    public static final int NET_LASTS = 80;
    /** A bridge of their own backs: blocks for each of them, and how long it holds. */
    public static final double BRIDGE_EACH = 4;
    public static final int BRIDGE_LASTS = 100;
    public static final double WALL_WIDE = 1.05;
    public static final int WALL_LASTS = 120, TAKES = 200, NOW_LASTS = 200;

    private DupGeometry() {}

    /** How many of them there can be at a Level. */
    public static int most(int level) { return level >= 30 ? 5 : level >= 20 ? 4 : level >= 10 ? 3 : 2; }

    /**
     * What {@code n} of them landing one blow together is worth: the first one whole, half again for each of the next
     * four, and a tenth for every one of a crowd past that.
     */
    public static double sum(int n) { return n <= 1 ? 1 : 1 + .5 * (Math.min(n, 5) - 1) + .1 * Math.max(0, n - 5); }

    public static double ease(double t) { t = Mth.clamp(t, 0, 1); return t * t * (3 - 2 * t); }
    public static double out(double t) { t = 1 - Mth.clamp(t, 0, 1); return 1 - t * t * t; }
    /** Paper snapping open: a little past where it stops, and back. */
    public static double snap(double t) { t = Mth.clamp(t, 0, 1); return 1 - Math.pow(1 - t, 3) * Math.cos(4.2 * t); }

    public static Vec3 turned(Vec3 way, double angle) {
        double c = Math.cos(angle), s = Math.sin(angle);
        return new Vec3(way.x * c - way.z * s, 0, way.x * s + way.z * c);
    }
    public static float yaw(Vec3 way) { return (float) Math.toDegrees(Math.atan2(-way.x, way.z)); }

    // ---- Round a foe

    /** The side of a foe that the {@code k}th of {@code n} takes, the bearer being the 0th, at {@code far} from its middle. */
    public static Vec3 round(Vec3 foe, Vec3 from, int k, int n, double far) {
        Vec3 way = from.subtract(foe).multiply(1, 0, 1);
        way = way.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : way.normalize();
        return foe.add(turned(way, Math.PI * 2 * k / Math.max(1, n)).scale(far));
    }

    /** Where the {@code k}th of the ones walking along keeps, behind and to the sides of them. */
    public static Vec3 beside(Vec3 at, Vec3 way, int k) {
        Vec3 right = new Vec3(-way.z, 0, way.x);
        double side = (k % 2 == 0 ? 1 : -1) * (1.5 + .55 * (k / 2)), back = .9 + 1.15 * (k / 2);
        return at.add(right.scale(side)).add(way.scale(-back));
    }

    // ---- Scatter

    public static double ring(double age, double wide) { return .35 + (wide - .35) * out(age / RING_OPENS); }
    public static Vec3 ringed(Vec3 centre, Vec3 way, int i, double age, double wide) { return centre.add(turned(way, Math.PI * 2 * i / RING_COUNT).scale(ring(age, wide))); }
    /** How far along the row has run, in blocks. */
    public static double row(double age) { return ROW_FAR * Mth.clamp(age / ROW_RUNS, 0, 1); }

    // ---- Chain Reaction: a gate of seven, swinging round

    public static final int CHAIN = 7, CHAIN_LINE = 16, CHAIN_SPINS = 50, CHAIN_GOES = CHAIN_LINE + CHAIN_SPINS, CHAIN_ENDS = CHAIN_GOES + 16;
    public static final double CHAIN_TURNS = 2.5;
    public static double chainReach() { return LINK * CHAIN; }
    /** How many of the seven are in the line yet. */
    public static double linked(double age) { return Mth.clamp((age - 1) / 2, 0, CHAIN); }
    /** How far round the line has come: slow off its hinges, and then not. */
    public static double chain(double age) {
        double t = Mth.clamp((age - CHAIN_LINE) / CHAIN_SPINS, 0, 1);
        return Math.PI * 2 * CHAIN_TURNS * t * t * (1.35 - .35 * t);
    }
    /** The outer ones are always a little behind the inner: the line bows as it goes. */
    public static Vec3 chained(Vec3 at, Vec3 way, int i, double age) {
        double far = LINK * (i + 1), t = Mth.clamp((age - CHAIN_LINE) / CHAIN_SPINS, 0, 1), lag = .045 * i * ease(t * 3);
        double lift = i < 3 ? 0 : (i - 2) * .22 * ease((t - .35) * 2.4);
        return at.add(turned(way, chain(age) - lag).scale(far)).add(0, lift, 0);
    }

    // ---- Doubling

    public static final int DOUBLES = 6, EACH = 6, RUNS_FROM = DOUBLES * EACH, OVER = 26, HALVES_FROM = RUNS_FROM + OVER, TIDE_ENDS = HALVES_FROM + DOUBLES * EACH;
    public static final int ABREAST = 16;
    public static final double SHOULDER = .92, DEEP = 1.15;
    /** How many of them there are. */
    public static int tide(double age) {
        if (age < 0) return 1;
        if (age < RUNS_FROM) return 2 << Math.min(DOUBLES - 1, (int) (age / EACH));
        if (age < HALVES_FROM) return 64;
        return Math.max(1, 64 >> 1 + Math.min(DOUBLES - 1, (int) ((age - HALVES_FROM) / EACH)));
    }
    /** How far the front of them has come: a walk, then a run, then a walk again. */
    public static double front(double age) {
        double walk = .13, run = .72;
        if (age < RUNS_FROM) return age * walk + Math.pow(Mth.clamp(age / RUNS_FROM, 0, 1), 3) * 2.2;
        double at = RUNS_FROM * walk + 2.2;
        if (age < HALVES_FROM) return at + (age - RUNS_FROM) * run;
        at += OVER * run;
        return at + (age - HALVES_FROM) * walk;
    }
    /** Half the width of the front. */
    public static double halfTide(double age) { return Math.min(ABREAST, tide(age)) * SHOULDER * .5; }
    public static int rows(double age) { return Math.max(1, (tide(age) + ABREAST - 1) / ABREAST); }
    /** Where the {@code i}th of {@code n} walks: rows of sixteen, each row filling from the middle out. */
    public static Vec3 walks(Vec3 from, Vec3 way, int i, double age) {
        int n = tide(age), row = i / ABREAST, in = i % ABREAST, wide = Math.min(ABREAST, n - row * ABREAST);
        Vec3 right = new Vec3(-way.z, 0, way.x);
        double side = (in - (wide - 1) * .5) * SHOULDER + (row % 2) * .3;
        return from.add(way.scale(front(age) - row * DEEP)).add(right.scale(side));
    }

    // ---- A Full House

    /** Where the {@code i}th of the crowd stands about them, from their middle: never two in one place, never quite still. */
    public static Vec3 house(int i, double time) {
        double a = i * 2.39996 + .4, far = 1.35 + .52 * Math.sqrt(i + .6) + .06 * Math.sin(time * .11 + i * 1.7);
        return new Vec3(Math.cos(a) * far, 0, Math.sin(a) * far);
    }

    // ---- The Supers

    /** Pile On: who jumps when, how long a jump is, when the heap heaves, when it folds flat. */
    public static final int PILERS = 12, PILE_FROM = 12, PILE_EVERY = 3, PILE_JUMP = 9, PILE_HEAVES = PILE_FROM + PILERS * PILE_EVERY + PILE_JUMP + 6, PILE_FLAT = PILE_HEAVES + 16, PILE_ENDS = PILE_FLAT + 24;
    public static int jumps(int i) { return PILE_FROM + i * PILE_EVERY; }
    /** Where the {@code i}th of them lies on the heap, off its middle, at {@code size} of the foe under it. */
    public static Vec3 heaped(int i, double size) {
        double a = i * 2.39996, row = i < 5 ? 0 : i < 9 ? 1 : 2, far = (row == 0 ? .82 : row == 1 ? .48 : .12) * Math.max(.8, size);
        return new Vec3(Math.cos(a) * far, .12 + row * .46, Math.sin(a) * far);
    }
    public static final int ARMS = 12, ARMS_CLOSE = 12, ARMS_LASTS = 172;
    public static final double ARMS_WIDE = 4.6;
    public static final int PLUS_LASTS = 240;
    public static final double PLUS = 24;
}
