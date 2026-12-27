package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.sounds.FilmMarks;

/**
 * The music of the run out of town: "One Look Back" ({@code tools/music/one_look_back.py}, {@code sounds/music/one_look_back.ogg}); {@code client/sound/SceneMusic} plays it.
 * Its clock is the film's ({@link LeavingGeometry#FROM} on), so tick {@code t} is {@code t / 20} seconds into it, with the beats below as they stood when it was recorded. If a beat
 * moves, the piece must be played again with it: a test says so.
 */
public final class LeavingScore {
    private LeavingScore() {}

    /** Down the street; past the last lamp; the look back; whoever it is stands still, and has turned round; she goes home; the wheat. */
    public static final double STREET = 4.3, LAMP = 8.1, LOOK = 11.9, STOPS = 13.1, TURNS_ROUND = 13.7, SHE_GOES = 14.7, WHEAT = 17.8;
    public static final double FILM_ENDS = 22, END = 28.6;

    public static final FilmMarks MARKS = new FilmMarks(new double[0], new double[] {STREET, LAMP, LOOK, STOPS, WHEAT});
}
