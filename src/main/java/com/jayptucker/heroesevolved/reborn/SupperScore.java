package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.sounds.FilmMarks;

/**
 * The music of how supper at Guynorman's ends: "Nine Evenings" ({@code sounds/music/nine_evenings.ogg}, made by
 * {@code tools/music/nine_evenings.py}; {@code client/sound/SceneMusic} plays it). Its clock is the film's, so tick {@code t} of
 * {@link SupperGeometry} is {@code t / 20} seconds into it. It turns with every evening and climbs a step with every clock he breaks, so all of
 * those are here as they stood when it was recorded. If one of them moves, the music must be played again with it: a test says so.
 */
public final class SupperScore {
    private SupperScore() {}

    /** Seconds into the recording: each of the nine evenings, and each of the nine clocks. */
    static final double[] EVENINGS = {2.1, 5.1, 7.4, 9.7, 11.6, 12.85, 13.75, 14.45, 15.05}, CLOCKS = {32.15, 33.85, 35.35, 36.65, 37.75, 38.65, 39.45, 40.15, 43.25};
    /** It is tonight; "Get out."; he looks at the drawer; his arm goes along the table; it is all on the floor; he is alone; the drawer answers him; he has turned to it. */
    public static final double TONIGHT = 15.6, OUT = 17.4, DRAWER = 21.2, SWEEP = 23.25, SPENT = 26.7, ALONE = 47.6, ANSWERS = 52.4, REACHED = 54.4;
    /** The picture has gone; and the last note has, a while after that, over the game. */
    public static final double FILM_ENDS = 57.8, END = 63;
    /** What it must be right under. (Between his clocks there is no time to cross over: it is put right before the first of them, and before the last.) */
    public static final FilmMarks MARKS = new FilmMarks(new double[0], new double[] {EVENINGS[3], SWEEP, CLOCKS[0], CLOCKS[8], ANSWERS});
}
