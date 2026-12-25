package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.endportal.PlungeGeometry;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Everyone out of lives, and the Dragon throwing them all off the End (docs/the-living-seal.md, "Everyone down"): its beats
 * and places, read by the server ({@link CastOff}) and by the film ({@code client/hole/CastOffFilm}). Ticks count from the
 * cut to black it begins with. {@code in} is the flat way from them to the island's middle, where it lands, with their backs
 * to the rim; {@code last} is when it has said what it has to say, and what comes after is counted from there.
 */
public final class CastOffGeometry {
    private CastOffGeometry() {}

    /** Black by here, when everyone is set down on their knees by the rim; and seen again by the second. */
    public static final int SET = 10, SEEN = 24;
    /** It comes out of the dark, lands before them, bows its head over them, and speaks. */
    public static final int COMES = 16, LANDS = 62, BOWS = 72, SPEAKS = 92;
    /** After its last word: the wings go up; the first beat of them has everyone off their feet. */
    public static final int RAISES = 2, BEATS = RAISES + SealGeometry.Move.GALE.windup;
    /** How far apart (ticks) one is taken after another. */
    public static final float APART = 1.6F;
    /** After that beat: the lens is out past the rim, then down under them, looking up; it is dark; and they are home. */
    public static final int OUTSIDE = 13, BELOW = 46, DARK = 92, HOME = DARK + 12;

    /** Their line stands this far in from the rim. */
    public static final double FROM_RIM = 5.5;
    /** How far apart in the line they kneel, and how far every other one is back from it. */
    private static final double SIDE = 1.9, BACK = .9;

    /** How long the whole of it is. */
    public static int length(int last) { return last + BEATS + HOME; }

    /** The way along the rim, to the left of somebody looking in. */
    public static Vec3 across(Vec3 in) { return PlungeGeometry.across(in); }

    /** Where the {@code slot}th of {@code count} kneels, round {@code at}. */
    public static Vec3 mark(Vec3 at, Vec3 in, int slot, int count) {
        return at.add(across(in).scale((slot - (count - 1) / 2.0) * SIDE)).add(in.scale(slot % 2 == 0 ? 0 : -BACK));
    }
    /** Where the Dragon stands. */
    public static Vec3 stands(Vec3 at, Vec3 in) { return PlungeGeometry.stands(at, in); }
    /** Where it is on its way there. */
    public static Vec3 comes(Vec3 stand, Vec3 in, float t) {
        return PlungeGeometry.comes(stand, in, PlungeGeometry.COMES + (t - COMES) * (PlungeGeometry.LANDS - PlungeGeometry.COMES) / (float) (LANDS - COMES));
    }

    /** When the {@code slot}th leaves the ground, for a scene whose words are over at {@code last}: the middle of the line first. */
    public static float taken(int last, int slot, int count) { return last + BEATS + APART * (float) Math.abs(slot - (count - 1) / 2.0); }

    /** Up off the ground so fast (blocks a tick), and pulled down again by so much a tick. */
    private static final double UP = .74, FALLS = .034, FAR = 58, EASE = 52;
    /**
     * Where the {@code slot}th is, {@code x} ticks after they were taken off {@code from}: over the rim on the wind of it, and
     * down past the island's side into the dark. Fanned out a little, and no two quite as high.
     */
    public static Vec3 thrown(Vec3 from, Vec3 in, int slot, int count, float x) {
        if (x <= 0) return from;
        double off = slot - (count - 1) / 2.0, out = FAR * (1 - Math.exp(-x / EASE)), up = UP + .1 * Math.sin(slot * 2.4);
        return from.subtract(in.scale(out * (1 + .05 * Math.sin(slot * 1.7)))).add(across(in).scale(off * out * .045)).add(0, up * x - .5 * FALLS * x * x, 0);
    }

    /** How black the picture is at {@code t}, 0 to 1. */
    public static float black(float t, int last) {
        float in = t < SET ? t / SET : 1 - Mth.clamp((t - SET - 3) / (SEEN - SET - 3), 0, 1);
        return Math.max(in, Mth.clamp((t - last - BEATS - DARK + 14) / 14F, 0, 1));
    }
}
