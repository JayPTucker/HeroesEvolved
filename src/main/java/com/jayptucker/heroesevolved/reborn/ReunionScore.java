package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.sounds.FilmMarks;

/**
 * The music of Claire's coming home to Peter's shop: "The Name on the Sign" ({@code sounds/music/the_name_on_the_sign.ogg}, made by
 * {@code tools/music/the_name_on_the_sign.py}; {@code client/sound/SceneMusic} plays it). Its clock is the film's, so tick {@code t} of
 * {@link ReunionGeometry} is {@code t / 20} seconds into it, and its bars were laid through the beats below as they stood when it was
 * recorded. If a line is changed there they move, and the music must be played again with its own ({@code BARS}): a test says so.
 */
public final class ReunionScore {
    private ReunionScore() {}

    /** Seconds into the recording: the light on the shop, "...You're late", he turns round, she has hold of him, they let go, he sees her sleeve, "You can't heal any more" is said, "I'll show you". */
    public static final double LIGHT = 6, LATE = 16.55, TURNS = 20.2, HUG = 34.3, PARTS = 44.8, SEES = 52.6, LOST = 63.6, SHOWS = 78.2;
    /** The picture has gone; and the last note has, a while after that, over the game. */
    public static final double FILM_ENDS = 92.8, END = 98.5;
    /** Nothing in it is hard enough to come in on. */
    public static final FilmMarks MARKS = new FilmMarks(new double[0], new double[] {TURNS, HUG, SEES, SHOWS});
}
