package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.sounds.FilmMarks;

/**
 * "Nine-fifteen" ({@code sounds/music/nine_fifteen.ogg}, made by {@code tools/music/nine_fifteen.py}): the end of the red lamp's tunnel ({@link NineFifteen}), and the last note of
 * the tune its fight is short of; {@code client/sound/SceneMusic} plays it. The clock is the film's, in seconds, with the beats below as they stood when it was recorded. If one of
 * them moves, it must be played again: a test says so.
 */
public final class NineFifteenScore {
    private NineFifteenScore() {}

    /** It arrives; his face; feet in the dust; her hand is up; it comes down, and there is music again; she gets to him; the bricks; and the arm is at clear, which is the last note. */
    public static final double BOOM = 3.5, FACE = 4.8, DUST = 7.5, HER = 12.5, DOWN = 15.3, REACHES = 17.3, BRICKS = 21.1, CLEAR = 22.35, FILM_ENDS = 23.7, END = 30;
    public static final FilmMarks MARKS = new FilmMarks(new double[] {BOOM}, new double[] {DOWN, CLEAR});
}
