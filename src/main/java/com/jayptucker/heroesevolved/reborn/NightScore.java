package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.sounds.FilmMarks;

/**
 * The music of the two films of the night Guynorman comes to town: "Is She In?" ({@code sounds/music/is_she_in.ogg}, made by
 * {@code tools/music/is_she_in.py}) and "Six" ({@code six_oclock}); {@code client/sound/SceneMusic} plays them. The clock of each is its film's, so
 * tick {@code t} of {@link NightGeometry} is {@code t / 20} seconds into it, with the beats below as they stood when it was recorded. If one of
 * them moves, that piece must be played again with it: a test says so. When a lamp comes on in the second film depends on the street, and its music doesn't
 * wait for one: they ring in its key ({@code NightFilm.SCALE}, F sharp major).
 */
public final class NightScore {
    private NightScore() {}

    /** The first film, in seconds into its recording. */
    public static final class In {
        private In() {}
        /** The last eight lamps before the one that stays: each takes a voice of the music with it. */
        static final double[] OUT = {2.1, 3.6, 5.1, 6.2, 7.0, 7.6, 8.05, 8.4}, KNOCKS = {12.0, 12.5, 13.0}, AGAIN = {36.05, 36.9, 37.8};
        /** The door moves; "Evening. Is she in?"; Peter's door; "Everybody in"; "a polo shirt"; "Guy?"; he hears his name; he turns round; the lamp goes; the arm is down. */
        public static final double OPENS = 14.9, ASKS = 16.1, PORCH = 20.65, NOW = 21.9, POLO = 26.55, GUY = 30.35, HEARD = 32.15, ROUND = 33.35, LAMP = 39.25, SMASH = 40.3;
        public static final double FILM_ENDS = 40.85, END = 46.5;
        public static final FilmMarks MARKS = new FilmMarks(new double[0], new double[] {KNOCKS[0], ROUND, AGAIN[0], LAMP});
    }

    /** The second. */
    public static final class Six {
        private Six() {}
        /** "She'll be home"; it is down beside them; from inside the house; he knocks twice; he sets off home, a beat to each of his steps from {@link #WALK}. */
        public static final double HOME = 2.4, DOWN = 6.9, DOOR = 8.2, STREET = 13.4, WALK = 13.7, STEP = .55;
        static final double[] KNOCKS = {11.8, 12.35}, GLASS = {35.9, 36.45, 37.0};
        /** He is out of the picture; "Is everybody okay?"; the last lamp, and nobody under it; "...Wait"; it is dark. */
        public static final double GONE = 28.4, OKAY = 28.8, LAST = 29.8, WAIT = 31.95, BLACK = 34.6;
        public static final double FILM_ENDS = 38.5, END = 44;
        public static final FilmMarks MARKS = new FilmMarks(new double[0], new double[] {WALK, WALK + 18 * STEP, LAST, GLASS[0]});
    }
}
