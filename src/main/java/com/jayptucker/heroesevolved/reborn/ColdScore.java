package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.sounds.FilmMarks;

/**
 * The music of Lily taken out of the glass: "Half of a Name" ({@code tools/music/half_of_a_name.py}, {@code sounds/music/half_of_a_name.ogg}); {@code client/sound/SceneMusic}
 * plays it. Its clock is the film's ({@link ShipGeometry#FACES} on), so tick {@code t} is {@code t / 20} seconds into it, with the beats below as they stood when it was
 * recorded. Her lamp rolls to nine notes of it, each at a ninth of its way ({@link ShipGeometry#lamp}). If a beat moves, the piece must be played again with it: a test says so.
 */
public final class ColdScore {
    private ColdScore() {}

    /** The faces; she sees them; her hand; the names; the Navigator's hand, and what she says; the glass; Lily in its arms; half a name; it folds; gone; the lamp stops; the wheel let go; she has turned round. */
    public static final double FACES = 2.3, SEES = 5.2, HAND = 6.2, NAMES = 8.2, LIFTS_HAND = 13.1, WORDS = 13.5, OPENS_GLASS = 17, TAKES = 17.8, CALLS = 18.9, FOLDS = 19.9, GONE = 20.5, LAMP_STOPS = 23.1, LETS_GO = 24, TURNED = 25.4;
    public static final double FILM_ENDS = 26.2, END = 32.6;

    public static final FilmMarks MARKS = new FilmMarks(new double[0], new double[] {SEES, NAMES, LIFTS_HAND, OPENS_GLASS, CALLS, GONE, LETS_GO});
}
