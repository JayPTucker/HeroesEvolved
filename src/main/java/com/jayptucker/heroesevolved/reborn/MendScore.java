package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.sounds.FilmMarks;

/**
 * The music of the evening after ({@link MendGeometry}), made by {@code tools/music}: "What He Held" ({@code sounds/music/what_he_held.ogg}) for the barn, and "A Lamp in the
 * Window" ({@code a_lamp_in_the_window}) for the shop; {@code client/sound/SceneMusic} plays them. The clock of each is its half's, so tick {@code t} is {@code t / 20}
 * seconds into it, with the beats below as they stood when it was recorded. If one of them moves, that piece must be played again with it: a test says so. Between
 * the two it is dark for as long as the slowest screen takes, and the first one's last note is held into that.
 */
public final class MendScore {
    private MendScore() {}

    /** The barn, in seconds into its recording. */
    public static final class Barn {
        private Barn() {}
        /** The match; the arm; the jar; the blankets; her face; his hands, and "I can start". */
        public static final double MATCH = .7, ALONG = 1.3, JAR = 9.1, BLANKET = 13.3, HER = 17.8, HANDS = 21.7, START = 23;
        /** The plate goes round, to where there is nobody; his hand closes; her bandage, and it is off; Claire, "Really?"; between the two of them; it stops; it is dark. */
        public static final double PLATE = 26.3, NOBODY = 37.1, DOWN = 38.4, CLOSES = 45.25, BANDAGE = 48.85, OFF = 51.75, CLAIRE = 55, BETWEEN = 61.8, STOPS = 63.5, BLACK = 67;
        public static final double FILM_ENDS = 67.5, END = 74;
        public static final FilmMarks MARKS = new FilmMarks(new double[0], new double[] {JAR, START, PLATE, NOBODY, CLOSES, CLAIRE, BETWEEN});
    }

    /** The shop. */
    public static final class Shop {
        private Shop() {}
        /** The page; it is open; somebody's shadow on it; a finger, and it fits; it goes down, and there she is; his face. */
        public static final double PAGE = 4.4, OPEN = 6.5, SHADOW = 8.6, FINGER = 11.9, FITS = 12.8, LOWERS = 15.4, LOWERED = 16.5, FACE = 20;
        /** The stove; it catches, and is burnt; her blanket; her hand; the lamp in the window; it is dark; the next chapter's name. */
        public static final double STOVE = 26.4, DOOR = 27.1, CATCHES = 29.5, BURNT = 35.7, COVERS = 36.5, HOLDS = 39.6, HELD_FAST = 40.7, WINDOW = 43.8, BLACK = 48.6, TITLE = 49.8;
        public static final double FILM_ENDS = 55, END = 63;
        public static final FilmMarks MARKS = new FilmMarks(new double[0], new double[] {FITS, CATCHES, HELD_FAST, TITLE});
    }
}
