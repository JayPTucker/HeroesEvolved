package com.jayptucker.heroesevolved.endportal;

import com.jayptucker.heroesevolved.newworld.VolumeGeometry;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The titles as the Dragon comes to meet them (docs/end-portal.md, "The titles"; the user, December 22, 2026: "similar to the
 * 2.0 world ... It will say VOLUME ONE somewhere, then pan past the players, showing the dragon in front of them", with
 * CHAPTER FIVE): the lens's path and times, which the server's own beats ({@link PlungeGeometry#COMES} and after) are set by.
 *
 * <p>One slow move that never stops, as the second volume's ({@link VolumeGeometry}): straight down over bare end stone,
 * forward over the lettering that lies on it; down behind their backs as it looks up; past their shoulders as the Dragon
 * lands before them; and the chapter's hangs before it.</p>
 *
 * <p>Ticks are those of the greeting ({@code endgame/Greeting}); distances along the way in to the island's middle, from
 * where they came down (below 0: behind them).</p>
 */
public final class ChapterGeometry {
    private ChapterGeometry() {}

    /** Down to black over this long as the last of them gets their breath, a moment of nothing, and up from it by {@code IN}. */
    public static final int CLOSE = 16, BLACK = 4, IN = 32;
    /** The lens sets off at {@code COME} and has come to rest by {@code CUT}, when it cuts to where they stand. */
    public static final int COME = 12, CUT = PlungeGeometry.LANDS + 108;
    /** It looks up, and comes down, from and over these. */
    public static final int LOOK = 150, TILT = 128, SINK = 158, SUNK = 146;
    /** The chapter's title comes as the dust goes out, and is gone before the cut. */
    public static final int TITLE = PlungeGeometry.LANDS + 6, SHOWN = TITLE + 16, GOES = CUT - 20, GONE = CUT - 4;

    /** Where it sets off, where the lettering's middle lies, and where it rests. */
    public static final double FROM = -24.5, LETTERS = -14.5, REST = 1.5;
    /** How high over them it is on its way over the lettering (which reads true from there; high enough that both lines of it are in the picture for three seconds), and then: over a kneeling head's height, and over a crowd's. */
    public static final double HIGH = VolumeGeometry.UP + 1.5, LOW = 2.35, OVER_CROWD = 3.1;
    /** The lens; a little down over their shoulders until it has landed, then up at it (degrees); the title's middle that far under the middle of the screen: at its feet. */
    public static final float LENS = VolumeGeometry.LENS, OVER = 3, UP = 9, LETTERS_UNDER = 11.5F;
    /** From here, over this long, it looks up at it. */
    public static final int LIFT = PlungeGeometry.LANDS - 4, LIFTED = 64;
    /** How far before the lens at rest the title hangs, and half its width there, in blocks. */
    public static final double HANGS = 9, HALF = 4.2;

    /** How far along the lens is, {@code t} ticks in: gathering way, steady, then slower and slower. */
    public static double along(float t) {
        double k = Mth.clamp((t - COME) / (CUT - COME), 0, 1), in = .12, out = .35, full = 1 / (1 - in / 2 - out / 2);
        double done = k < in ? full * k * k / (2 * in) : k > 1 - out ? 1 - full * (1 - k) * (1 - k) / (2 * out) : full * (k - in / 2);
        return FROM + (REST - FROM) * done;
    }
    /** How far it has looked up, 0 straight down, 1 at the Dragon; and how far it has come down. */
    public static float up(float t) { return ease((t - LOOK) / TILT); }
    public static float down(float t) { return ease((t - SINK) / SUNK); }
    /** Which way it looks (degrees down). */
    public static float pitch(float t) { return Mth.lerp(up(t), 90, OVER) - (OVER + UP) * ease((t - LIFT) / LIFTED); }
    /** To which side of the middle it goes past them, so that it goes by nobody's head: between the middle two, or beside the one there. */
    public static double lane(int count) { return (count & 1) == 0 ? 0 : count == 1 ? 1.45 : Math.min(1.1, 6D / (count - 1)); }
    /** How high over them it goes past: over their heads where they stand too close to go between. */
    public static double low(int count) { return count > 7 ? OVER_CROWD : LOW; }

    /** How black it is, {@code t} ticks in; and {@code t} ticks before it. */
    public static float black(float t) {
        return t < 0 ? VolumeGeometry.soft((t + CLOSE) / (CLOSE - 2)) : 1 - VolumeGeometry.soft((t - BLACK) / (IN - BLACK));
    }
    /** How much of the chapter's title is there. */
    public static float shown(float t) {
        return VolumeGeometry.soft((t - TITLE) / (SHOWN - TITLE)) * (1 - VolumeGeometry.soft((t - GOES) / (GONE - GOES)));
    }

    /** A turn that starts and ends gently, and is never quick in the middle. */
    private static float ease(float at) {
        float k = Mth.clamp(at, 0, 1), e = .35F, full = 1 / (1 - e);
        return k < e ? full * k * k / (2 * e) : k > 1 - e ? 1 - full * (1 - k) * (1 - k) / (2 * e) : full * (k - e / 2);
    }

    /** {@code along} the way in and {@code aside} from {@code at}, {@code up} over it. */
    public static Vec3 place(Vec3 at, Vec3 in, double along, double aside, double up) {
        return at.add(in.scale(along)).add(PlungeGeometry.across(in).scale(aside)).add(0, up, 0);
    }
}
