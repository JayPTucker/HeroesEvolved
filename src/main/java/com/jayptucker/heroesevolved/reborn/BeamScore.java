package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.sounds.FilmMarks;

/**
 * The music of the two hands on Lily's tracker: "Both Hands" ({@code tools/music/both_hands.py}, {@code sounds/music/both_hands.ogg}); {@code client/sound/SceneMusic} plays it.
 * Its clock is the film's ({@link BeamGeometry#REACH} on), so tick {@code t} is {@code t / 20} seconds into it, with the beats below as they stood when it was recorded. It goes on
 * under what Guynorman says after. If a beat moves, the piece must be played again with it: a test says so.
 */
public final class BeamScore {
    private BeamScore() {}

    /** Both reach for it; their hands meet; the colours; they can't let go; blue; it goes off; over the roofs; spent; the clock lets go, and is on the floor; everybody looks at him. */
    public static final double REACH = 1.2, MEET = 1.9, RUNS = 2.4, HELD = 3.1, BLUE = 4.3, OFF = 5.3, OUTSIDE = 5.55, SPENT = 7.5, CLOCK = 10, FLOOR = 10.45, LOOKS = 11.1;
    public static final double FILM_ENDS = 13.1, END = 21;

    public static final FilmMarks MARKS = new FilmMarks(new double[0], new double[] {MEET, OFF, SPENT, FLOOR});
}
