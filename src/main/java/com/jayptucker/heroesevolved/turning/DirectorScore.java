package com.jayptucker.heroesevolved.turning;

import com.jayptucker.heroesevolved.sounds.FightScore;

/**
 * The music the Director is fought to: "Two Hundred and Eleven" ({@code tools/music/two_hundred_and_eleven.py}, {@code sounds/music/two_hundred_and_eleven.ogg}). A bar is {@link #BAR} ticks, eleven steps
 * of {@link #STEP}: a clock's round and one short of it. In bars: a stretch for each of his phases, the first from when he comes out of his door; and he is down, and it strikes twelve. Nothing in the
 * recording may move without these.
 */
public final class DirectorScore {
    private DirectorScore() {}

    public static final int STEP = 3, BAR = 11 * STEP;
    public static final FightScore SCORE = FightScore.of(BAR / 20.0, BAR / 20.0, 146, 257.9, new int[] {0, 4, 48}, new int[] {54, 2, 48}, new int[] {106, 2, 36});

    /** The part of it that goes with what he shows of himself ({@link DirectorEntity#state}, {@link DirectorEntity#phase}). */
    public static int part(int state, int phase) { return state == DirectorEntity.KNEELING ? FightScore.DOWN : phase; }
}
