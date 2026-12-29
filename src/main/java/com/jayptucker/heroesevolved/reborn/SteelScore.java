package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.sounds.FilmMarks;

/**
 * The music of Guynorman taking the steel out: "One of Five" ({@code sounds/music/one_of_five.ogg}, made by {@code tools/music/one_of_five.py};
 * {@code client/sound/SceneMusic} plays it). Its clock is the film's, so tick {@code t} of {@link SteelGeometry} is {@code t / 20} seconds into it.
 * A note of its chord goes with every piece he touches, and it stops dead with the room, so those are here as they stood when it was recorded. If one of
 * them moves, the music must be played again with it: a test says so.
 */
public final class SteelScore {
    private SteelScore() {}

    /** Seconds into the recording: he touches each of the four that go in. */
    static final double[] TOUCHED = {12.7, 15.0, 16.6, 17.3};
    /** "No"; they are down on the table; out of their eyes; he has hold of the last; everything stops; there is a room again. */
    public static final double NO = 1.85, LAID = 3.4, EYES = 7.8, GRIPS = 19.0, STOPS = 20.7, ROOM = 21.2;
    /** Whose face it is; and then whose; it all goes on; she has the jar; it rings in the dish. */
    public static final double HIM = 26.8, HIS = 29.9, RUNS = 34.6, CATCHES = 34.75, RINGS = 36.75;
    /** His hand on what is left; all of them; they sit up; the dish goes. */
    public static final double PALM = 39.3, THEM = 45.05, UP = 47.95, SLIDES = 49.65;
    /** The picture has gone; and the last note has, a while after that, under what he asks. */
    public static final double FILM_ENDS = 52.65, END = 59;
    /** What it must be right under. */
    public static final FilmMarks MARKS = new FilmMarks(new double[0], new double[] {TOUCHED[0], STOPS, RUNS, RINGS, SLIDES});
}
