package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.sounds.FilmMarks;

/**
 * The music of the lighthouse's two films: "All of It" ({@code sounds/music/all_of_it.ogg}, made by {@code tools/music/all_of_it.py}), how its keeper ends
 * ({@link Morning}), and "Nine, and One" ({@code nine_and_one}), the nine counted in ({@link CountedGeometry}); {@code client/sound/SceneMusic} plays them.
 * The clock of each is its film's, so tick {@code t} is {@code t / 20} seconds into it, with the beats below as they stood when it was recorded. If one of them
 * moves, that piece must be played again with it: a test says so.
 */
public final class LighthouseScore {
    private LighthouseScore() {}

    /** The keeper's, in seconds into its recording. */
    public static final class Dawn {
        private Dawn() {}
        /** He sits down; his eye opens; he is gone, and the pole goes over ({@code keeper/KeeperMotion}). */
        public static final double SITS = 3.6, LOOKS = 7.4, GOES = 11.6;
        /** The shots of {@code client/reborn/MorningFilm}: his back, his face, what he sees, him in it, nobody, and the lens. */
        public static final double BEHIND = 2.2, FACE = 5.2, SEES = 8.7, LIT = 10.2, EMPTY = 11.8, LENS = 14.1;
        public static final double FILM_ENDS = 16.5, END = 22.5;
        public static final FilmMarks MARKS = new FilmMarks(new double[0], new double[] {3.7, SEES, LENS});
    }

    /** The nine's: on the film's clock with the tenth page in it ({@link CountedGeometry#shows}); without that, the music crosses over from one page to the next, as the film does. */
    public static final class Counted {
        private Counted() {}
        /** When each page goes aside, and there is somebody behind it: the nine, the tenth, and nobody. Each of them has a note of Lily's tune. */
        static final double[] OFF = {9.65, 16.1, 20.45, 22.55, 24.4, 29.45, 31.85, 35.7, 38.65, 58.1, 63.9};
        static final double[] TICKS = {13.8, 18.3, 21.15, 23.1, 26.65, 30.3, 33.85, 36.45, 59.6};
        /** The first page goes down; "Where is she?"; nobody answers; she goes home with hers; the tenth page, and the last; "He's missing, though"; he is back up on the wall; it is dark. */
        public static final double LOWERS = 3.95, WHERE = 41.5, NOBODY = 44.2, STILL = 47.6, GOES = 51.6, TENTH = 53.7, LAST = 61.6, THOUGH = 67.8, PINNED = 70.25, BLACK = 74.15;
        public static final double FILM_ENDS = 75.45, END = 82;
        public static final FilmMarks MARKS = new FilmMarks(new double[0], new double[] {OFF[0], OFF[4], OFF[8], OFF[9], PINNED});
    }
}
