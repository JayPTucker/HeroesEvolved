package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.sounds.FilmMarks;

/**
 * The music of the two films at the third mast: "Come Down, Love" ({@code sounds/music/come_down_love.ogg}, made by {@code tools/music/come_down_love.py}), in
 * which he comes for its light ({@link KiteGeometry.Comes}), and "You're Over There" ({@code over_there}), in which he goes after it ({@link KiteGeometry.Goes});
 * {@code client/sound/SceneMusic} plays them. The clock of each is its film's, so tick {@code t} is {@code t / 20} seconds into it, with the beats below as they
 * stood when it was recorded. If one of them moves, that piece must be played again with it: a test says so.
 */
public final class KiteScore {
    private KiteScore() {}

    /** He comes for it, in seconds into its recording. */
    public static final class Comes {
        private Comes() {}
        /** When something plucks at the light: the note it is goes flat. */
        static final double[] TUGS = {4.9, 5.8, 7.1, 7.7};
        /** It is up; a hand has it; he winds, a bar to a pull; from the other end of it; his palm; he sees them; "It comes down again"; it does. */
        public static final double UP = 2.2, HAND = 8.3, WINDS = 10.7, PULL = 1.3, FROM = 15.9, PALM = 21.2, SEES = 25.8, DOWN = 27.9, FALLS = 31.9;
        public static final double FILM_ENDS = 33.6, END = 38;
        public static final FilmMarks MARKS = new FilmMarks(new double[0], new double[] {UP, FROM, PALM, FALLS});
    }

    /** He goes after it. */
    public static final class Goes {
        private Goes() {}
        /** It stands over the mast; it bends; his face; "You're over there"; he goes, his first foot down and then a beat to a step; from high up; "Noonday"; it is dark. */
        public static final double SKY = 2, LEANS = 2.6, FACE = 5.9, OVER_THERE = 9, WALKS = 12.3, WALK = 12.6, FAR = 22.6, NOONDAY = 24.6, BLACK = 27;
        public static final double FILM_ENDS = 27.6, END = 34;
        public static final FilmMarks MARKS = new FilmMarks(new double[0], new double[] {SKY, WALK, FAR, NOONDAY});
    }
}
