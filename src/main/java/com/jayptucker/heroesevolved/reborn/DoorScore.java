package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.sounds.FilmMarks;

/**
 * The music of the iron door and of what comes after it, the next chapter's title and the sky: "Her Side of the Door" ({@code tools/music/her_side_of_the_door.py},
 * {@code sounds/music/her_side_of_the_door.ogg}); {@code client/sound/SceneMusic} plays it. Its clock is the film's ({@link TowerGeometry#SEES} on), so tick {@code t} is
 * {@code t / 20} seconds into it, with the beats below as they stood when it was recorded. If one of them moves, the piece must be played again with it: a test says so.
 */
public final class DoorScore {
    private DoorScore() {}

    /** They see her; they go in; the glass, it clears, it is open; she is caught; the needles; "We have to go!"; they run. */
    public static final double SEES = 2.5, GOES = 4.4, HANDS = 7.15, CLEARS = 10.4, OPENS = 11.3, CAUGHT = 12.8, NEEDLES = 14.9, HURRY = 16.9, RUNS = 18.8;
    /** There is no button on this side; she sees the dials; she goes back in; she hits it; time stops; the runner is near; the door is shut. */
    public static final double NO_BUTTON = 22.2, DIALS = 25.2, BACK_IN = 28, SLAMS = 30.7, SLOW = 31.8, NEARS = 33.5, SHAKES = 34.65, SHUT = 37.75;
    /** Whoever has the sun throws it at the iron; her window; what she says, three times, and for her dad; they are dragged off. */
    public static final double GATHERS = 39.65, BLASTS = 41.15, FADES = 42.55, WINDOW = 44.75, SAYS = 48.35, SAYS_2 = 52.45, SAYS_3 = 58.45, TELLS = 62.95, DRAGGED = 67.55;
    /** The two curtains are one; it fills the room; her shadow, and nobody's; it hits the door; the tower; the yard; it leaks; it is nearly on them; it is spent. */
    public static final double JOINED = 70.25, BLUE = 71.05, FILLS = 71.95, SHADOW = 74.55, WHITE = 76.55, STRIKES = 76.85, QUAKES = 79.75, YARD = 81.45, LEAKS = 83.45, NEARLY = 85.95, SPENT = 87.25;
    /** The scarf; "Lily..."; up the wall; the title; the sky cracks, twice, and tears; somebody comes down out of it, is gone behind the hills, and that is heard. */
    public static final double SCARF = 90.85, LILY = 94.45, RISES = 96.65, TITLE = 101.65, CRACKS = 106.45, WORSE = 107.25, TEARS = 108.05, SOMEONE = 108.75, LOST = 112.95;
    public static final double FILM_ENDS = 115.65, END = 122.6;

    public static final FilmMarks MARKS = new FilmMarks(new double[0], new double[] {OPENS, RUNS, BACK_IN, SLOW, SHUT, BLASTS, WINDOW, JOINED, STRIKES, YARD, SPENT, TITLE, TEARS});
}
