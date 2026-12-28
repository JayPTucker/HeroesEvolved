package com.jayptucker.heroesevolved.signal;

/** Every number of the Signalman and what stands in his hall (docs/the-nine-fourteen.md), read by the fight, the art and the tests. Times are in ticks, lengths in blocks. */
public final class SignalGeometry {
    private SignalGeometry() {}

    /** A hand counts as on a lever for this long after it last was; and how long the points take one pair of hands. */
    public static final int HAND = 8, POINTS_ALONE = 80;
}
