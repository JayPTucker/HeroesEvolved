package com.jayptucker.heroesevolved.newworld;

import com.jayptucker.heroesevolved.sounds.FilmMarks;

/**
 * The music of the First feeling a power wake: "One of Them Knows" ({@code tools/music/one_of_them_knows.py}, {@code sounds/music/one_of_them_knows.ogg});
 * {@code client/sound/SceneMusic} plays it. Its clock is the film's ({@link FeltGeometry#FEELS} on), so tick {@code t} is {@code t / 20} seconds into it, with the beats below as
 * they stood when it was recorded. There is nothing in it until every head comes round. If a beat moves, the piece must be played again with it: a test says so.
 */
public final class FeltScore {
    private FeltScore() {}

    /** Every head; beside the First; "Too late."; it looks up; "One of them knows."; black. */
    public static final double FEELS = 3.1, BESIDE = 4.4, SAYS = 5, LOOKS = 6.4, KNOWS = 6.8, CUT = 9;
    public static final double FILM_ENDS = 9.4, END = 14;

    public static final FilmMarks MARKS = new FilmMarks(new double[0], new double[] {FEELS, KNOWS, CUT});
}
