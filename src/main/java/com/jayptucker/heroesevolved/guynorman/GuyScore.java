package com.jayptucker.heroesevolved.guynorman;

import com.jayptucker.heroesevolved.sounds.FightScore;

/**
 * The music Guynorman is fought to: "Everything Twice" ({@code tools/music/everything_twice.py}, {@code sounds/music/everything_twice.ogg}). A bar is {@link #BAR} ticks, the arm's swing. In bars: the
 * yard, the stair and the light, one for each of his parts, and he is down. Nothing in the recording may move without these.
 */
public final class GuyScore {
    private GuyScore() {}

    public static final int BAR = 26;
    public static final FightScore SCORE = FightScore.of(BAR / 20.0, BAR / 20.0, 162, 225, new int[] {0, 4, 48}, new int[] {54, 4, 48}, new int[] {108, 4, 48});
}
