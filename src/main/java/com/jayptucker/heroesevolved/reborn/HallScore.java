package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.sounds.FilmMarks;

/**
 * The music of Noonday's locked hall: "Counting for Years" ({@code tools/music/counting_for_years.py}, {@code sounds/music/counting_for_years.ogg});
 * {@code client/sound/SceneMusic} plays it. Its clock is the film's ({@link TowerGeometry#CASE_AT} on), so tick {@code t} is {@code t / 20} seconds into it, with the
 * beats below as they stood when it was recorded. A clock strikes twelve in it, evenly, from {@link #CASE} to {@link #OUT}. If a beat moves, the piece must be played
 * again with it: a test says so.
 */
public final class HallScore {
    private HallScore() {}

    /** The open case; the sun on the table; up the light; there she is; the First, across the table; what it says, three times; it folds away; the lamps go, and the last of them. */
    public static final double CASE = 2.6, SUN = 5.7, UP = 10, HER = 11.8, FIRST = 13.8, READ = 14.5, BURNS = 18.2, NOON = 23.1, LEAVES = 25.6, DARK = 26, OUT = 27.8;
    public static final double FILM_ENDS = 29.1, END = 35.6;

    public static final FilmMarks MARKS = new FilmMarks(new double[0], new double[] {CASE, SUN, HER, FIRST, BURNS, LEAVES, OUT});
}
