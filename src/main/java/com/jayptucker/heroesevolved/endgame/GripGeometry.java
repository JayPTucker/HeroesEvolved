package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.endgame.ReckoningGeometry.Cast;
import com.jayptucker.heroesevolved.endgame.ReckoningGeometry.Line;
import com.jayptucker.heroesevolved.endgame.ReckoningGeometry.Who;
import com.jayptucker.heroesevolved.endgame.hole.HoleGeometry;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Peter's hold on Sylar, the wave that breaks it, and Sylar's way up to his black hole (docs/the-living-seal.md, "His death
 * and the black hole"). Jay, December 23, 2026: "once the sword explodes and the space-time player flies back, Peter would
 * grab Sylar with his telekinesis and then when Sylar says his final line, he will blast a wave of energy, knocking Claire
 * and Peter back and that's when he will rise into the sky and open the black hole".
 *
 * <p>Two clocks: the last cut's own ({@link LastCutGeometry#cut}) for the catch, and the victory's ({@code a}, 0 as his last
 * words end) for the wave and the rise. Where he hangs, how far the wave's front has got and where it throws the two of them
 * are read by the server ({@link LastCut}, {@link Reckoning}), the film ({@code client/hole/LastCutFilm}, which moves the
 * bodies by them on every screen), his body ({@code story/actor/RuptureMotion}) and the drawing
 * ({@code client/effects/setpiece/GripArt}), so the hand shuts on him where he is and the front reaches a body as it is
 * thrown. Without Peter nobody lifts him: he goes down on his knee, and gets up off it for the wave.</p>
 */
public final class GripGeometry {
    private GripGeometry() {}

    // ------------------------------------------------------------------
    // The catch (the cut's own clock; only with Peter there)
    // ------------------------------------------------------------------

    /**
     * Cracking, he starts at the one he threw with a hand out ({@link #LURCH}); Peter's hand is out at him
     * ({@link #SEIZE}) and the far one has shut on him by {@link #CLOSED}, a step short of them; it pulls him up off his
     * feet from {@link #HOIST}, and he hangs there from {@link #UP}.
     */
    public static final int LURCH = LastCutGeometry.CRACK + 14, SEIZE = LastCutGeometry.CRACK + 26, CLOSED = SEIZE + 5, HOIST = SEIZE + 10, UP = HOIST + 9;
    /** How long before {@link #SEIZE} Peter's arm goes back for it. */
    public static final int WINDUP = 4;
    /** How far he gets toward them, and how high Peter holds him, in blocks. */
    public static final double LURCHED = .75, HELD = .55;
    /** How far a line of Peter's said with his hand shut harder jolts him up, and for how long. */
    private static final double JOLT = .16;
    private static final int JOLTED = 26;

    /** How high Peter holds him: nothing without him. */
    public static double held(Cast cast) { return cast.peter() ? HELD : 0; }

    /** Where his feet are at {@code c} on the cut's own clock, from {@code ground}, where he stood to be run through. */
    public static Vec3 caught(Cast cast, Vec3 ground, Vec3 facing, float c) {
        if (!cast.peter() || c <= LURCH) return ground;
        // Two steps at them, stopped dead; then back over where he stood as he is pulled up, past it, and down onto it.
        double out = LURCHED * smooth((c - LURCH) / (CLOSED - LURCH)) * (1 - drive((c - HOIST) / (UP - HOIST + 3)));
        double k = (c - HOIST) / (UP - HOIST), up = k <= 0 ? 0 : HELD * (drive(k) + .28 * bump((k - .55) / 1.3));
        return ground.add(facing.scale(out)).add(0, up, 0);
    }

    /** Where he hangs {@code u} ticks into what they say to him: jolted up by each thing Peter throws at him. */
    public static Vec3 hung(Cast cast, Vec3 ground, float u) {
        if (!cast.peter()) return ground;
        return ground.add(0, HELD + JOLT * wrung(cast, u) + adrift(u), 0);
    }

    /** How hard Peter's hand is shut on him {@code u} ticks in, past holding him: 1 as he throws a line at him, and gone again. */
    public static float wrung(Cast cast, float u) {
        if (!cast.peter()) return 0;
        Line[] lines = ReckoningGeometry.lines(cast);
        int now = ReckoningGeometry.current(cast, u);
        if (now < 0 || lines[now].who() != Who.PETER || !ReckoningGeometry.thrown(cast, now)) return 0;
        float age = u - lines[now].at() - CLENCHED;
        return age <= 0 ? 0 : Math.min(1, age / 3) * (float) (1 - smooth((age - 5) / (JOLTED - 5)));
    }
    /** How long after his line begins his hand shuts (ActorMotion's CLENCH). */
    public static final int CLENCHED = 3;

    /** Hanging in it, he is never quite still. */
    private static double adrift(float t) { return .025 * Math.sin(t * .11) + .012 * Math.sin(t * .27); }

    // ------------------------------------------------------------------
    // The wave (the victory's clock)
    // ------------------------------------------------------------------

    /** All he has draws in to his heart from here, and Peter feels it by the second; {@link EndGeometry#WAVE} is when it goes. */
    public static final int GATHER = EndGeometry.WAVE - 28, STRAINS = GATHER + 7;
    /** How far the front of it ever gets, and how quickly it slows. */
    private static final double REACH = 26, SLOWS = 9;

    /** How far out the front is {@code x} ticks after it goes. */
    public static double front(float x) { return x <= 0 ? 0 : REACH * (1 - Math.exp(-x / SLOWS)); }
    /** How long after it goes the front gets {@code far} blocks out. */
    public static float reaches(double far) { return far >= REACH * .97 ? (float) (SLOWS * 3.5) : (float) (-SLOWS * Math.log(1 - far / REACH)); }

    /** It throws the two of them from here (the front is on them by then); the ground has them, they stop, they look up at him. */
    public static final int THROWN = EndGeometry.WAVE + 1, AIR = 13, SLID = 22, LOOK = 31;
    /** They begin to get up, and are on one knee by the second (both from {@link #THROWN}). */
    public static final int RISES = 42, KNELT = 58;
    /** How high it carries them, and how much of the way they slide on their backs. */
    private static final double THROWN_UP = 1.15, SKID = .24;
    /** Where it would throw each of them, out along the stabber's way and to their own side: straight away from him, the nearer the farther. */
    private static final double[] NEAR = {5.4, 3.3}, BESIDE = {2.15, 6.7};

    /** Where it throws {@code who} to (at his ground's height), {@code k} of the whole way. */
    public static Vec3 lands(Cast cast, Who who, Vec3 ground, Vec3 facing, Vec3 to, double k) {
        double[] at = cast != Cast.BOTH || who == Who.CLAIRE ? NEAR : BESIDE;
        return ReckoningGeometry.mark(cast, who, ground, facing, to).lerp(ground.add(facing.scale(at[0])).add(to.scale(at[1])), k);
    }

    /** How much of the way the server tries to have them thrown, most first (the ground ends, or something is in the way). */
    public static final double[] FAR = {1, .85, .7, .55, .4, .25};

    /** Where {@code from} to {@code land} has them {@code x} ticks after {@link #THROWN}. */
    public static Vec3 blown(Vec3 from, Vec3 land, float x) {
        if (x <= 0) return from;
        if (x >= SLID) return land;
        Vec3 down = from.lerp(land, 1 - SKID);
        down = new Vec3(down.x, land.y, down.z);
        if (x >= AIR) {
            double k = (x - AIR) / (SLID - AIR), hop = Math.min(1, (x - AIR) / 4);
            return down.lerp(land, 1 - (1 - k) * (1 - k)).add(0, .1 * 4 * hop * (1 - hop), 0);
        }
        double k = x / AIR, across = 1 - (1 - k) * (1 - k) * (1 - .55 * k);
        return new Vec3(Mth.lerp(across, from.x, down.x), Mth.lerp(k, from.y, down.y) + 4 * THROWN_UP * k * (1 - k), Mth.lerp(across, from.z, down.z));
    }

    // ------------------------------------------------------------------
    // His way up (the victory's clock)
    // ------------------------------------------------------------------

    /** He starts up from here and hangs under where it will be by the second; his hands go up for it at the third. */
    public static final int RISE_FROM = EndGeometry.WAVE + 34, RISEN = EndGeometry.HOLE_OPEN - 10, REACHES = EndGeometry.HOLE_OPEN - 16;
    /** How far up he goes, at most and at least, and how far under the hole he stops. */
    private static final double HIGHEST = 10, LOWEST = 3, UNDER = 6.5;

    /** How high over {@code ground} he is as it opens at {@code core}. */
    public static double risen(Vec3 ground, Vec3 core) { return Mth.clamp(core.y - UNDER - ground.y, LOWEST, HIGHEST); }

    /** Where his feet are {@code a} ticks on the victory's clock, until the hole opens and has him. */
    public static Vec3 rising(Cast cast, Vec3 ground, Vec3 core, float a) {
        double from = held(cast), high = risen(ground, core);
        double loose = drive((a - EndGeometry.WAVE) / 5);
        // Let go of, he only sinks a little: he holds himself up now (and with nobody's hand on him, he leaves the ground here).
        double base = Mth.lerp(loose, from + (from > 0 ? adrift(a) : 0), .34);
        double k = Mth.clamp((a - RISE_FROM) / (RISEN - RISE_FROM), 0, 1), up = k * k * (3 - 2 * k);
        return ground.add(0, Mth.lerp(up, base, high) + .06 * k * Math.sin(a * .13), 0);
    }

    /** Where he hangs as the hole opens, and so where it pulls him from. */
    public static Vec3 opens(Cast cast, Vec3 ground, Vec3 core) { return rising(cast, ground, core, EndGeometry.HOLE_OPEN); }

    /** Where it has him {@code a} ticks on the victory's clock once it is open: faster and faster, into its heart by {@link EndGeometry#SWALLOWED}. */
    public static Vec3 pulled(Vec3 from, Vec3 core, float a) {
        float k = Mth.clamp((a - EndGeometry.HOLE_OPEN) / (float) (EndGeometry.SWALLOWED - EndGeometry.HOLE_OPEN), 0, 1);
        return from.lerp(core.subtract(0, 1, 0), k * k * k);
    }

    /** They are up off their knee and running from here (the victory's clock), and are braced where it catches them by the second. */
    public static final int RUN_FROM = EndGeometry.HOLE_OPEN + 6, CAUGHT = EndGeometry.HOLE_OPEN + HoleGeometry.INRUSH_FROM - 20;

    private static double smooth(double k) { k = Mth.clamp(k, 0, 1); return k * k * (3 - 2 * k); }
    /** Slow to leave, then all at once. */
    private static double drive(double k) { k = Mth.clamp(k, 0, 1); return 1 - Math.pow(1 - k, 3); }
    private static double bump(double k) { return k <= 0 || k >= 1 ? 0 : Math.sin(Math.PI * k); }
}
