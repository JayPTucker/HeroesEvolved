package com.jayptucker.heroesevolved.wither;

import com.jayptucker.heroesevolved.sounds.FilmMarks;

/**
 * The music of Chapter Four's title ({@link ChapterFourGeometry}), in seconds from its first tick: "Under the Crown"
 * ({@code tools/music/under_the_crown.py}). It is what Chapter Five's title has, the great tune from its beginning; the tune's third bar
 * is Claire's own, and has her to itself as the lens comes up to her cage. Its last chord is the Wither's own key, and the Wither's score
 * ({@code client/sound/WitherMusic}) comes in under it from {@link #ITS_OWN}.
 */
public final class ChapterFourScore {
    private ChapterFourScore() {}

    /** The light on VOLUME ONE; the bar that is hers; the lens is on her; the tear; the Wither's feet on the ground; the chapter's card; and the film's end. */
    public static final double FIRST_BAR = 1.6, HERS = 8.35, ON_HER = 11.1, TEARS = 13.6, LANDS = 15.1, CARD = 15.8, FILM_ENDS = 21.6;
    /** The recording's end. */
    public static final double END = 28.6;
    /** When the Wither's own score begins to come in, in ticks into the film: the card is going, and this rings out over it. */
    public static final int ITS_OWN = ChapterFourGeometry.END - 16;

    public static final FilmMarks MARKS = new FilmMarks(new double[] {}, new double[] {FIRST_BAR, HERS, LANDS});
}
