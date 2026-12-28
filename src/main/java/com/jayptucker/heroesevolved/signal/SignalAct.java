package com.jayptucker.heroesevolved.signal;

import static com.jayptucker.heroesevolved.signal.SignalGeometry.*;

/** Everything the Signalman can be in the middle of, besides what his arm says ({@link Aspect}). {@link SignalMotion} is how each looks and {@link SignalFight} what it does. */
public enum SignalAct {
    /** He walks his line and sounds the rails with the hammer; or he stands with his arm up. */
    WALK(0, 0, 1),
    /** A blow over somebody, and on red it stays there. */
    TAP(TAP_LANDS, TAP_ENDS, 1),
    /** The arm itself, all the way round him: out level, and then the other way and low. */
    NECK(ROUND_TELL, ROUND_TELL + ROUND, 1), KNEE(ROUND_TELL, ROUND_TELL + ROUND, 1),
    /** Too far round, with nobody to stop him: his back. */
    OVER(0, SignalGeometry.OVER, OPEN),
    /** Down on the ground, brass caps on a rail. */
    CLIPS(CLIP, CLIP + 14, 1),
    /** The train, or a tenth of him in one second: on his back, and the glasses off the lamp. */
    DOWN(0, SignalGeometry.DOWN, DOUBLE),
    /** He throws the hammer down, puts his hand up to the gantry and takes the other arm off it. */
    TAKES(TAKES_IT, TAKEN, 1),
    /** The lamp cracks and the second arm goes; he feels about for his hammer. */
    CRACKS(12, SignalGeometry.CRACKS, 1),
    /** It's all he can do to keep it up: his hand is under it too. */
    PROPS(0, 0, 1),
    /** On one knee, and still up. */
    KNEELS(0, 0, 1),
    /** It comes down for the last time. */
    LETS_GO(0, 60, 1);

    /** When its blow lands, how long all of it takes, and what a blow does to him meanwhile. */
    public final int lands, length;
    public final float open;

    SignalAct(int lands, int length, float open) { this.lands = lands; this.length = length; this.open = open; }

    /** Whether he can walk while he does it. */
    public boolean walks() { return this == WALK; }
    /** Whether it moves the arm itself: what the arm says doesn't count meanwhile. */
    public boolean swings() { return this == NECK || this == KNEE || this == OVER || this == DOWN || this == LETS_GO; }
    /** {@code age} ticks in, with its blow stretched to land at {@code windup}: how far in that is as it was designed. */
    public double drawn(double age, int windup) {
        if (windup <= 0 || windup == lands || lands == 0) return age;
        return age < windup ? age * lands / windup : age - windup + lands;
    }
    public int length(int windup) { return windup <= 0 ? length : length + windup - lands; }
}
