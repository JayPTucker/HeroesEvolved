package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.endgame.ReckoningGeometry.Cast;
import com.jayptucker.heroesevolved.endgame.hole.DriftGeometry;
import com.jayptucker.heroesevolved.endgame.hole.HoleGeometry;
import com.jayptucker.heroesevolved.network.LastCutPayload;
import com.jayptucker.heroesevolved.newworld.NewWorldGeometry;

/**
 * Where the ending's music is at each moment of the ending. It is one recording ({@code sounds/music/how_it_ends.ogg}, made by
 * {@code tools/music/how_it_ends.py} and {@code the_landing.py}), written to the films as they run with Peter and Claire both
 * there. The films are shorter without one of them, the island takes as long as it takes, and the new world loads when it loads:
 * so every place here is worked out from the films' own numbers, in seconds into the recording, and the player of it
 * ({@code client/sound/FilmScore}) crosses over to it whenever that isn't where it is. Each blow of the scene falls on its own beat in
 * the music whichever way the scene went.
 *
 * <p>Nothing in the recording may move without these moving with it.</p>
 */
public final class EndingScore {
    /**
     * How long the parts are that were put into the recording after the rest was written ({@code PUT_IN} in how_it_ends.py): the tries inside stopped time, what
     * Peter and the one who stabbed him say to each other, Claire's last line to him, and his not healing and going up. Everything after one of them is written
     * as it was without it, and this much later.
     */
    private static final double TRIES = 25, PARTING = 16.5, HERS = 6.7, RISING = 9.1, ALL = TRIES + PARTING + HERS + RISING;
    /** Seconds into the recording: his last hit (what comes before it is how it would have ended), what Peter and Claire say to him, his last words, and the end of them, as he breaks. */
    public static final double LAST_HIT = UndoneGeometry.LEAD / 20.0, TALK = TRIES + PARTING + 55.9,
            WORDS = TRIES + PARTING + HERS + 102.65, STRIKE = TRIES + PARTING + HERS + 126.65;
    /** Peter goes in after her and the island begins to go; adrift in space; what plays while the new world loads. */
    public static final double LEAP = ALL + 166.25, ADRIFT = ALL + 211.1, LOADING = ADRIFT + DriftGeometry.LENGTH / 20.0;
    /** They strike the new world; the volume's title; the Endborn king, and his order (nothing sounds after it). */
    public static final double LANDED = ALL + 239.45, TITLE = LANDED + NewWorldGeometry.AFTER / 20.0, THRONE = ALL + 272.25, ORDERED = ALL + 285.75, END = ALL + 286.4;

    /** The great downbeats, in order: the music is in step by each of these, and one that is jumped to is begun on, not faded into. */
    public static final double[] BLOWS = {16.1, TRIES + 32.96, TRIES + 38.23, TRIES + 42.02, STRIKE, STRIKE + 2.8, STRIKE + 17, ALL + 153.94, ALL + 163.83, LEAP, LANDED, THRONE, ORDERED};

    /** Four bars that go round for as long as the new world takes to load: the same place in the bar at both ends of them. */
    public static final double WAIT_FROM = ALL + 213.88, WAIT_TO = ALL + 230.2;
    /** Two bars that go round while an End with more in it than most is eaten. */
    public static final double ISLAND_FROM = LEAP + 3 * 4.036, ISLAND_TO = LEAP + 5 * 4.036;
    /** How far off the end of the island may be before it is worth crossing over to be in step with it, in seconds. */
    private static final double NEAR = 1.5;
    /** Peter leaps this many ticks before the hole turns on the players. */
    private static final int LEAPS_BEFORE = 35;

    private EndingScore() {}

    /**
     * {@code t} ticks into Sylar's death (the film's clock: 0 as his last hit lands, below it how it would have ended).
     * {@code left}: how many ticks of the island there are still to go, or below 0 while nobody knows.
     */
    public static double death(LastCutPayload cut, float t, float left) {
        if (t < LastCutGeometry.TEND_AT + cut.tend()) return LAST_HIT + t / 20.0;
        // From here on each part is counted back from what it leads to, so that is what falls on its beat.
        if (t < cut.over()) return TALK - (cut.over() - t) / 20.0;
        if (t < cut.words()) return WORDS - (cut.words() - t) / 20.0;
        int leap = leap(cut);
        if (t < leap) return STRIKE + (t - cut.after()) / 20.0;
        return island(LEAP + (t - leap) / 20.0, left < 0 ? Double.NaN : ADRIFT - left / 20.0);
    }

    /** When Peter goes in after her on the film's clock; without the two of them, when the first of the players is swept off their feet. */
    public static int leap(LastCutPayload cut) { return cut.company().cast() == Cast.NONE ? cut.players() + HoleGeometry.SWEEP_FROM : cut.players() - LEAPS_BEFORE; }

    /** {@code free}: where it is if it has just gone on since the leap; {@code due}: where it has to be for the last of the island to go with its last bar (NaN, unknown). */
    private static double island(double free, double due) {
        if (due >= free - NEAR) return due;
        if (free < ISLAND_TO) return free;
        return due >= ISLAND_FROM ? due : round(free, ISLAND_FROM, ISLAND_TO);
    }

    /** {@code t} ticks adrift in space. */
    public static double adrift(float t) { return ADRIFT + t / 20.0; }

    /** {@code t} ticks since the drift, with the new world still loading. */
    public static double loading(float t) { return round(LOADING + t / 20.0, WAIT_FROM, WAIT_TO); }

    /** Falling, with {@code left} ticks to go to the ground; {@code waited} as for {@link #loading} (a long way up it still goes round). */
    public static double falling(float left, float waited) {
        double at = LANDED - left / 20.0;
        return at < WAIT_TO - 3 ? loading(waited) : at;
    }

    /**
     * How many ticks it is to the ground from {@code above} blocks over it: {@code eyes} ticks into looking about them (-1 once
     * they are thrown down), falling {@code speed} blocks a tick, which stays the same until they are thrown down and grows from then on.
     */
    public static float toGround(double above, float eyes, double speed) {
        float ticks = eyes < 0 ? 0 : Math.max(0, NewWorldGeometry.EYES - eyes);
        double left = above - .6 - ticks * speed, fast = eyes < 0 ? Math.max(.1, speed) : NewWorldGeometry.THROWN;
        if (left <= 0) return ticks + (float) (left / fast);
        // As the game moves anything that falls.
        while (left > fast && ticks < 2000) { left -= fast; fast = (fast + .08) * .98; ticks++; }
        return ticks + (float) (left / fast);
    }

    /** {@code since} ticks after they struck, with the title or without it ({@code titleOver}: when what comes before the Endborn's scene is over). */
    public static double landed(int since, int titleOver) { return since < titleOver ? LANDED + since / 20.0 : THRONE + (since - titleOver) / 20.0; }

    /** {@code at}, going round from {@code to} back to {@code from}. */
    private static double round(double at, double from, double to) { return at < to ? at : from + (at - to) % (to - from); }

    /** What whoever plays it does next: go on; cross over, one under the other; or begin again right on a blow ({@link #blow}). */
    public enum Step { ON, CROSS, STRIKE }

    /** Ticks it is left alone after it has crossed over, unless the scene has really gone somewhere else (this many seconds away): a game that stutters would have it cross again and again. */
    private static final int SETTLED = 60;
    private static final double ELSEWHERE = 3;

    /** It should be at {@code wanted} and is being heard at {@code heard}, both in seconds into it; it began, or last crossed over, {@code since} ticks ago. */
    public static Step step(double wanted, double heard, int since) {
        double off = Math.abs(wanted - heard), blow = blow(wanted, .16);
        // Right on a blow. (Heard already, a moment early: never twice.)
        if (!Double.isNaN(blow)) return off <= .25 || heard >= blow && heard < blow + 1.2 ? Step.ON : Step.STRIKE;
        if (off > ELSEWHERE) return Step.CROSS;
        if (since < SETTLED) return Step.ON;
        if (off > NEAR) return Step.CROSS;
        // A little out: that is only ever heard at a blow, so it is put right under what comes before one.
        double until = untilBlow(wanted);
        // (Late enough that a server a tenth behind is still within .3 s on the blow, whenever it began to be behind. And no finer than that: with this many bodies
        // in the scene the server's clock wanders by a quarter of a second by itself, and the same music twice, that far apart, is worse than being that far out.)
        return off > .3 && until > 1 && until < 2.6 ? Step.CROSS : Step.ON;
    }

    /** The blow at or just before {@code at}, no longer ago than {@code within} seconds, or NaN. */
    public static double blow(double at, double within) {
        for (double b : BLOWS) if (at >= b && at < b + within) return b;
        return Double.NaN;
    }

    /** How long it is from {@code at} to the next blow, in seconds. */
    static double untilBlow(double at) {
        for (double b : BLOWS) if (b > at) return b - at;
        return Double.MAX_VALUE;
    }
}
