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
        static final double[] OFF = {9.6, 16.05, 20.4, 22.5, 24.35, 29.35, 31.75, 35.6, 38.55, 58.0, 63.8};
        static final double[] TICKS = {13.75, 18.25, 21.1, 23.05, 26.55, 30.2, 33.75, 36.35, 59.5};
        /** The first page goes down; "Where is she?"; nobody answers; she goes home with hers; the tenth page, and the last; "He's missing, though"; he is back up on the wall; it is dark. */
        public static final double LOWERS = 3.9, WHERE = 41.35, NOBODY = 44.05, STILL = 47.45, GOES = 51.45, TENTH = 53.55, LAST = 61.5, THOUGH = 67.7, PINNED = 70.15, BLACK = 74.05;
        public static final double FILM_ENDS = 75.35, END = 82;
        public static final FilmMarks MARKS = new FilmMarks(new double[0], new double[] {OFF[0], OFF[4], OFF[8], OFF[9], PINNED});
    }
}
