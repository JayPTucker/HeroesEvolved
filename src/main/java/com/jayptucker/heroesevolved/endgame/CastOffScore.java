package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.sounds.FilmMarks;

/**
 * The music of the Dragon throwing everyone off the End ({@link CastOffGeometry}), in seconds from the cut to black it begins with: "Somewhere Else" ({@code tools/music/somewhere_else.py}), played by
 * {@code client/sound/SceneMusic}. The one great beat in it is the first of the wings. It goes on over the change of worlds, through the loading, and is still there, very quietly, as they come round at home.
 */
public final class CastOffScore {
    private CastOffScore() {}

    /** They can see again; it lands; what it says; its wings go up; the beat that has them off their feet; the lens is under them; it is dark; and they are home, which is where the film ends. */
    public static final double SEEN = 1.2, LANDS = 3.1, SPEAKS = 4.6, RAISES = 9.2, BEATS = 10.3, BELOW = 12.6, DARK = 14.9, FILM_ENDS = 15.5;
    /** The recording's end. */
    public static final double END = 32;

    public static final FilmMarks MARKS = new FilmMarks(new double[] {}, new double[] {LANDS, BEATS});
}
