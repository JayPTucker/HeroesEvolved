package com.jayptucker.heroesevolved.endportal;

import static com.jayptucker.heroesevolved.endportal.PlungeGeometry.*;

import com.jayptucker.heroesevolved.sounds.FilmMarks;

/**
 * Where the music of being dragged into the End is at each moment of it: "All the Way Down" ({@code tools/music/all_the_way_down.py}, {@code sounds/music/all_the_way_down.ogg}), played by
 * {@code client/sound/PlungeMusic}. It is one recording, written for four players, which is how many open a portal. The scene is in parts that wait for one another: whoever is taken first
 * falls first, the End takes as long as it takes to load, and the breach opens when the last of them has seen the fall. So two stretches of it go round until the next part begins, and each
 * part then comes in on its own great beat.
 *
 * <p>Nothing in the recording may move without these moving with it, nor a beat of the scene without the recording: a test says so.</p>
 */
public final class PlungeScore {
    private PlungeScore() {}

    /** Seconds into the recording: it has hold of them; the first is off their feet (and the next, {@link #SWEPT_GAP} later); while the End loads. */
    public static final double HELD_AT = 1.1, SWEPT = 2.4, SWEPT_GAP = .35, UNDER_FROM = 5.6, UNDER_TO = 11.2;
    /** The fall, with the night tearing open ahead of them, having them, and nothing left but its light; and while the others are still on their way. */
    public static final double FALL = 14, TEARS = FALL + 5.6, HAS_THEM = FALL + 7, LIT = FALL + 8.6, LIGHT_FROM = 23.8, LIGHT_TO = 29.4;
    /** The breach over the island; the first thrown out of it (and the next, {@link #OUT_NEXT} later). */
    public static final double BREACH = 31.4, THROWN = BREACH + 1.2, OUT_NEXT = .4;
    /** The titles: VOLUME ONE on the ground, the Dragon lands and CHAPTER FIVE is before it, and the last of it has gone as the Dragon speaks. */
    public static final double TITLES = BREACH + 5.25, FIRST_BAR = TITLES + 1.6, LANDS_AT = TITLES + 15.4, SPEAKS_AT = TITLES + 22.3, END = 61.4;

    public static final FilmMarks MARKS = new FilmMarks(new double[] {FALL, BREACH}, new double[] {FALL, TEARS, BREACH, FIRST_BAR, LANDS_AT});

    /** {@code t} ticks since the portal opened, until whoever is watching is through it. */
    public static double pull(float t) { return round(Math.max(0, t) / 20.0, UNDER_FROM, UNDER_TO); }

    /** They are through it and the End is loading, with the music at {@code heard}: it just goes on, and goes round (NaN: it wasn't playing). */
    public static double under(double heard) { return heard >= 0 && heard < FALL ? round(heard, UNDER_FROM, UNDER_TO) : UNDER_FROM; }

    /** {@code t} ticks into the fall through space, with the music at {@code heard}. */
    public static double fall(float t, double heard) { return t <= 0 ? under(heard) : t < LENGTH ? FALL + t / 20.0 : lit(heard); }

    /** They have fallen as far as they fall (or skipped it), and wait in its light for the rest: it goes on from the fall's end. */
    public static double lit(double heard) { return heard >= LIT - .5 && heard < BREACH ? round(heard, LIGHT_FROM, LIGHT_TO) : LIGHT_FROM; }

    /** {@code t} ticks after the breach over the island began to tear, for {@code count} of them. Once the last is down it is counted back from the titles. */
    public static double arrive(float t, int count, double heard) {
        if (t < 0) return lit(heard);
        return t < out(count - 1, count) + FLIGHT ? BREACH + t / 20.0 : TITLES - (PlungeGeometry.arrive(count) - t) / 20.0;
    }

    /** {@code t} ticks into the titles. */
    public static double titles(float t) { return TITLES + Math.max(0, t) / 20.0; }

    /** {@code at}, going round from {@code to} back to {@code from}. */
    private static double round(double at, double from, double to) { return at < to ? at : from + (at - to) % (to - from); }
}
