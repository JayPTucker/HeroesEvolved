package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.sounds.FilmMarks;

/**
 * The music of the last night's three films, made by {@code tools/music}: "Up You Get" ({@code sounds/music/up_you_get.ogg}) as he pulls the light down
 * ({@link LastNightGeometry.Pulls}), "Not That Way" ({@code not_that_way}) as the arm takes him up ({@link LastNightGeometry.Climbs}), and "The Gap"
 * ({@code the_gap}) from her door to the night after ({@link LastNightGeometry.Holds}); {@code client/sound/SceneMusic} plays them. The clock of each is its film's, so tick
 * {@code t} is {@code t / 20} seconds into it, with the beats below as they stood when it was recorded. If one of them moves, that piece must be played again with it: a
 * test says so.
 */
public final class LastNightScore {
    private LastNightScore() {}

    /** He has his arm round the light, and then he pulls. In seconds into its recording. */
    public static final class Pulls {
        private Pulls() {}
        /** "It'll go cold, love"; up the wall; he is there; the yard; "Home"; he pulls; it lurches; he sees them; he asks, three times; he steps off, and is down. */
        public static final double COLD = 1.3, WALL = 3.7, CROWN = 6.4, YARD = 10.3, STIRS = 13.4, PULLS = 15, LURCHES = 16.1, SEES = 20.4, ASKS = 22.1, AGAIN = 24.1, THRICE = 26.1, STEPS = 27.4, LANDS = 28.7;
        public static final double FILM_ENDS = 29.8, END = 35;
        public static final FilmMarks MARKS = new FilmMarks(new double[0], new double[] {CROWN, STIRS, LURCHES, ASKS, LANDS});
    }

    /** The arm has not had enough. */
    public static final class Climbs {
        private Climbs() {}
        /** Its fingers; it goes; up the wall, a step of the scale to a pull; over the rail; there is something to stand on. */
        public static final double FINGERS = .7, GOES = 2.2, WALL = 5.2, PULL = .85, OVER = 10.3, SPREADS = 11.6;
        public static final double FILM_ENDS = 14.1, END = 19;
        public static final FilmMarks MARKS = new FilmMarks(new double[0], new double[] {WALL, SPREADS});
    }

    /** Her door, the shard, and the whole Earth. */
    public static final class Holds {
        private Holds() {}
        /** The radio; supper; "Look up, love"; he sees whose light it is; the hand goes in, and is out; he goes over, and is caught; laid down. */
        public static final double RADIO = 3.1, EAT = 5.6, SUPPER = 9.5, LOOK = 12.6, LILY = 16.5, STEPS = 20.2, IN = 21.8, OUT = 23.5, SHARD = 25.6, FALLS = 27, CAUGHT = 29, LAID = 31.2;
        /** The two of them: their light goes up, and up out of the air, is one, has gone all the way round, and the flare breaks on it; their hands; it tears; it leans; Claire; Peter; the push; it bursts. */
        public static final double TWO = 33, RISES = 35.3, ROUND = 38, MEET = 39.3, CLOSED = 43.4, BREAKS = 44.2, HANDS = 47.6, TEARS = 50.3, LEANS = 54.3, SHE = 55.6, HE = 59.8, PUSH = 63.1, BURSTS = 65;
        /** It is only further off ("Is it gone?", "No"); the night; they go down; the candle; it is dark. */
        public static final double FAR = 66.9, GONE = 67.6, FURTHER = 69.8, NIGHT = 72.3, KNEES = 75.3, CANDLE = 78.9, BLACK = 82.9;
        public static final double FILM_ENDS = 83.8, END = 90.2;
        public static final FilmMarks MARKS = new FilmMarks(new double[0], new double[] {LILY, OUT, CAUGHT, ROUND, CLOSED, TEARS, SHE, BURSTS, FURTHER, CANDLE});
    }
}
