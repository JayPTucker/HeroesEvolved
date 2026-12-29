package com.jayptucker.heroesevolved.sounds;

/**
 * How a recording is kept to the film it was written for ({@code client/sound/FilmScore} plays it): {@code blows} are the great beats
 * it may come in on hard, to be on them, and {@code beats} the moments it should be right under, for which it crosses over beforehand if
 * it is a little out. Both are in seconds into the recording, in order. {@code endgame/EndingScore}, {@code endportal/PlungeScore}, {@code endportal/GreetingScore}, {@code endgame/CastOffScore}, {@code wither/ChapterFourScore}, {@code reborn/ReunionScore},
 * {@code reborn/SupperScore}, {@code reborn/NightScore}, {@code reborn/LighthouseScore}, {@code reborn/KiteScore}, {@code reborn/LastNightScore}, {@code reborn/MendScore}, {@code reborn/LeavingScore}, {@code reborn/BeamScore}, {@code newworld/FeltScore}, {@code reborn/ColdScore}, {@code reborn/HallScore}, {@code reborn/NineFifteenScore} and {@code reborn/DoorScore} have theirs.
 */
public record FilmMarks(double[] blows, double[] beats) {
    /** What to do about being where it is: go on, cross over to where it should be, or come in hard on a blow. */
    public enum Step { ON, CROSS, STRIKE }

    /** How far out it may be before it is worth crossing over with nothing in particular coming, in seconds. */
    private static final double NEAR = 1.5;
    /** Ticks it is left alone after it has crossed over, unless the scene has really gone somewhere else (this many seconds away): a game that stutters would have it cross again and again. */
    private static final int SETTLED = 60;
    private static final double ELSEWHERE = 3;

    /** It should be at {@code wanted} and is being heard at {@code heard}, both in seconds into it; it began, or last crossed over, {@code since} ticks ago. */
    public Step step(double wanted, double heard, int since) {
        double off = Math.abs(wanted - heard), blow = blow(wanted, .16);
        // Right on a blow. (Heard already, a moment early: never twice.)
        if (!Double.isNaN(blow)) return off <= .25 || heard >= blow && heard < blow + 1.2 ? Step.ON : Step.STRIKE;
        if (off > ELSEWHERE) return Step.CROSS;
        if (since < SETTLED) return Step.ON;
        if (off > NEAR) return Step.CROSS;
        // A little out: that is only ever heard at a beat, so it is put right under what comes before one.
        double until = until(wanted);
        // (Late enough that a server a tenth behind is still within .3 s on the beat, whenever it began to be behind. And no finer than that: with this many bodies
        // in the scene the server's clock wanders by a quarter of a second by itself, and the same music twice, that far apart, is worse than being that far out.)
        return off > .3 && until > 1 && until < 2.6 ? Step.CROSS : Step.ON;
    }

    /** The blow at or just before {@code at}, no longer ago than {@code within} seconds, or NaN. */
    public double blow(double at, double within) {
        for (double b : blows) if (at >= b && at < b + within) return b;
        return Double.NaN;
    }

    /** How long it is from {@code at} to the next beat, in seconds. */
    private double until(double at) {
        for (double b : beats) if (b > at) return b - at;
        return Double.MAX_VALUE;
    }
}
