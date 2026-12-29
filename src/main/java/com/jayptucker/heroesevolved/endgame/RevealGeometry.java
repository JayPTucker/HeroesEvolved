package com.jayptucker.heroesevolved.endgame;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The Dragon's fall and Sylar standing up out of it, as one cutscene (docs/the-living-seal.md, "The reveal"; the user, December 28,
 * 2026: "sylar revealing himself from being the dragon should be a cutscene so peter and claire stop attacking him during him
 * speaking"): its beats and places, read by the server ({@link Reveal}) and the film ({@code client/hole/RevealFilm}).
 *
 * <p><b>Its one idea: they have never met the Dragon. It has been him looking at them the whole time.</b> So every shot is about who
 * looks at whom: they look at each other, thinking they have won, when it laughs; he comes out from behind a mask; he walks along
 * the line of them, and into the face of whoever is watching; and there turns out to be far more of him than there are of them.</p>
 *
 * <p>Ticks count from the Dragon's last hit: its fall's ({@link EndGeometry#FALL_TICKS}), then the change's own clock from {@link #CHANGE}.
 * {@code lay} is the ground it comes down on, {@code to} the flat way from there to the middle of the line they stand in.</p>
 */
public final class RevealGeometry {
    private RevealGeometry() {}

    /** Black until here, while everybody is put where they stand for it. */
    public static final int SEEN = 9;
    /** It hits the ground; and they look at each other. */
    public static final int LANDS = 28, GLANCES = 44;
    /** The change begins; the swap: he stands inside the shell; and the last plates are off him, all but one. */
    public static final int CHANGE = EndGeometry.FALL_TICKS, SWAP = CHANGE + EndGeometry.SYLAR_AT, BARE = CHANGE + 112;
    /** His first four lines, the one that is each one's own, and the last two. */
    public static final int FACES = line(0), MASK = line(1), LIGHT = line(2), WATCHED = line(3), OWN = CHANGE + EndGeometry.ARRIVAL_AT, CENTURIES = line(4), AGAIN = line(5);
    /** Where the reveal's own lines are over, and either their suits or his last words come ({@link Reveal#plan}). */
    public static final int REST = CHANGE + EndGeometry.CHANGE_TICKS;

    private static int line(int i) { return CHANGE + EndGeometry.REVEAL_AT[i]; }

    // ------------------------------------------------------------------ the mask

    /** On his face is the last of the Dragon's hide. His hand goes up to it; it comes off; and he lets go of what is left of it. */
    public static final int REACHES = MASK + 58, OFF = MASK + 72, LETS_GO = MASK + 108, DUST = LETS_GO + 16;

    // ------------------------------------------------------------------ all of him

    /** One second of him steps out of him; there are more, and more; all of them turn; they are round everyone; and there is one of him. */
    public static final int SECOND = CENTURIES + 36, MORE = CENTURIES + 54, TURN = AGAIN + 8, ROUND = AGAIN + 52, ONE = AGAIN + 104;
    /** How many of him there are out on the island at the most, and how many stand round them. */
    public static final int CROWD = 40, RING = 14;
    /** There are twice as many of him every so many ticks. */
    private static final int DOUBLES = 9;
    /** How many of him there are to be seen, {@code t} ticks in, behind the first: one, then as many again each time. */
    public static int crowd(float t) {
        if (t < SECOND || t >= ROUND) return 0;
        if (t < MORE) return 1;
        return Math.min(CROWD, 2 << (int) ((t - MORE) / DOUBLES));
    }
    /** When the {@code i}th of them came. */
    public static float came(int i) { return i == 0 ? SECOND : MORE + DOUBLES * (31 - Integer.numberOfLeadingZeros(i)); }
    /** Where the {@code i}th of them stands: rows of him behind him and to both sides, further off the later he comes. */
    public static Vec3 second(int i, Vec3 lay, Vec3 to) {
        if (i == 0) return lay.add(to.scale(STANDS - 1.1)).add(across(to).scale(2.6));
        int row = 0, left = i - 1, wide = 6;
        while (left >= wide) { left -= wide; row++; wide += 2; }
        // (The middle one first, then one to each side of it, and no row quite straight.)
        double side = ((left + 1) / 2) * (left % 2 == 0 ? 1 : -1) + (row % 2 == 0 ? .5 : 0);
        return lay.add(across(to).scale(side * 2.9 + .5 * Math.sin(i * 7.1))).add(to.scale(STANDS - 4.7 - 3.6 * row + .6 * Math.cos(i * 3.7)));
    }
    /** A number of the {@code i}th's own, 0 to 1. */
    public static float hash(int i) { return (float) Mth.frac(Math.sin(i * 12.9898) * 43758.5453); }
    /** Where the {@code i}th of the ring round them stands: {@code middle} is theirs, {@code wide} how far the line of them reaches to each side. */
    public static Vec3 ring(int i, Vec3 middle, Vec3 to, double wide) {
        double a = Math.TAU * (i + .5) / RING, out = 3.6;
        return middle.add(across(to).scale(Math.sin(a) * (out + wide))).add(to.scale(Math.cos(a) * out));
    }

    // ------------------------------------------------------------------ where everyone stands

    /** How far off they stand from where it lies: its head comes down a few steps from them. How far apart; and how the ends of the line come forward. */
    public static final double AWAY = 13.5, SIDE = 1.75;
    private static final double BENDS = .035, MOST = 2.6;

    /** The way along the line, to the left of whoever stands in it (he sees it as his right). */
    public static Vec3 across(Vec3 to) { return new Vec3(to.z, 0, -to.x); }
    /** How far off the middle the {@code slot}th of {@code count} stands. */
    public static double off(int slot, int count) { return (slot - (count - 1) / 2.0) * Math.min(SIDE, 26.0 / Math.max(1, count)); }
    /** How far the end of the line is from its middle. */
    public static double wide(int count) { return -off(0, count); }
    /** How far from {@code lay} the line is, {@code side} blocks off its middle. */
    public static double line(double side) { return AWAY - Math.min(MOST, BENDS * side * side); }
    /** Where the {@code slot}th of {@code count} stands (on the flat of {@code lay}: the server finds the ground). */
    public static Vec3 mark(Vec3 lay, Vec3 to, int slot, int count) {
        double side = off(slot, count);
        return lay.add(to.scale(line(side))).add(across(to).scale(side));
    }

    // ------------------------------------------------------------------ the Dragon's fall

    /** Where it is on its way down to {@code lay}, headlong at them; from lower, if it was on the ground when it was beaten. */
    public static Vec3 falls(Vec3 lay, Vec3 to, float t, boolean grounded) {
        double k = Mth.clamp(t / LANDS, 0, 1), left = 1 - k * k;
        return lay.add(to.scale(-(grounded ? 5 : 13) * left)).add(across(to).scale((grounded ? 0 : 4) * left)).add(0, (grounded ? 6 : 24) * (1 - k * k * k), 0);
    }

    // ------------------------------------------------------------------ him

    /** Where he is in the end, and begins his fight: a few steps from where he stood up. */
    private static final double STANDS = 4;
    /** He comes this far to take it off; then right up to them; and this far off again with his back to them. */
    private static final double COMES = 5.2, FACE = 2.1, LEAVES = 6.5;
    private static final int WALKS_UP = 46, WALKS_BACK = 84;

    /** Where he is, {@code t} ticks in, with {@code count} of them there: from {@code lay}, along {@code to} and across it. */
    public static Vec3 him(Vec3 lay, Vec3 to, int count, float t) {
        double[] at = path(count, t);
        return lay.add(to.scale(at[0])).add(across(to).scale(at[1]));
    }
    private static double[] path(int count, float t) {
        double end = wide(count);
        if (t < MASK + 6) return new double[]{0, 0};
        if (t < WATCHED) return new double[]{COMES * eased(t, MASK + 6, REACHES + 4), 0};
        if (t < WATCHED + WALKS_UP) {
            // Up to one end of the line...
            double k = eased(t, WATCHED, WATCHED + WALKS_UP);
            return new double[]{Mth.lerp(k, COMES, line(end) - FACE), -end * k};
        }
        if (t < OWN) {
            // ...and along it, past every one of them.
            double side = Mth.lerp(Mth.clamp((t - WATCHED - WALKS_UP) / (OWN - WATCHED - WALKS_UP), 0, 1), -end, end);
            return new double[]{line(side) - FACE, side};
        }
        if (t < CENTURIES) return new double[]{AWAY - FACE, 0};
        return new double[]{Mth.lerp(eased(t, CENTURIES, CENTURIES + WALKS_BACK), AWAY - LEAVES, STANDS), 0};
    }
    /** Where he stands for whoever is at {@code mark}, on their own screen, for the line that is theirs: right before them. */
    public static Vec3 before(Vec3 lay, Vec3 mark) {
        Vec3 way = lay.subtract(mark).multiply(1, 0, 1);
        return mark.add((way.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : way.normalize()).scale(1.7));
    }
    /** What he looks at: along the line of them as he goes by; and the dark, with his back to them. */
    public static Vec3 sees(Vec3 lay, Vec3 to, int count, float t) {
        Vec3 up = new Vec3(0, 1.55, 0);
        if (t >= CENTURIES && t < TURN) return him(lay, to, count, t).subtract(to.scale(8)).add(up);
        double side = t >= WATCHED + WALKS_UP && t < OWN ? path(count, t)[1] : t >= WATCHED && t < OWN ? -wide(count) : 0;
        return lay.add(to.scale(line(side))).add(across(to).scale(side)).add(up);
    }

    /** {@code t} on its way from {@code from} to {@code until}, 0 to 1, gently at both ends. */
    static double eased(float t, float from, float until) { double k = Mth.clamp((t - from) / (until - from), 0, 1); return k * k * (3 - 2 * k); }

    // ------------------------------------------------------------------ the end of it

    /** After their suits ({@link FreeEnergy}), or without them, a breath; and between two of his last lines. */
    public static final int BREATH = 4, GAP = 6;

    /** How black the picture is at {@code t}: in out of the last hit ({@code from}: where it was begun), and out into their own eyes. */
    public static float black(float t, int from, int end) {
        float in = t < from + 4 ? 1 : 1 - Mth.clamp((t - from - 4) / (SEEN - 4F), 0, 1);
        return Math.max(in, Mth.clamp((t - end + 5) / 4F, 0, 1));
    }
}
