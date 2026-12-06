package com.jayptucker.heroesevolved.events;

/**
 * The blackout's numbers (December 2026), read by the server ({@link Blackout}) and the drawing
 * ({@code client/effects/setpiece/BlackoutArt}), so the ground cracks for exactly as long as something takes to climb
 * out of it.
 */
public final class BlackoutGeometry {
    /** The ground cracks open this long before something climbs out: the telegraph (two seconds). */
    public static final int RISE_TICKS = 40;
    /** How wide the crack opens. */
    public static final float RISE_RADIUS = 1.4F;
    /** The first wave comes this long after the sun goes; then one every {@link #WAVE_EVERY}. */
    public static final int FIRST_WAVE = 200, WAVE_EVERY = 600;
    /** They climb out this far from someone outdoors... */
    public static final int NEAR = 14, FAR = 24;
    /** ...and never more than {@link #MOST} at once within {@link #COUNT_REACH} of them. */
    public static final int MOST = 8, COUNT_REACH = 48;
    /** Bells are rung this far from everyone, at the dark and before each wave. */
    public static final int BELL_REACH = 128;

    private BlackoutGeometry() {}

    /** How far the crack has opened {@code age} ticks after it began, 0 to 1. */
    public static float opened(float age) {
        float k = Math.clamp(age / RISE_TICKS, 0, 1);
        return k * k * (3 - 2 * k);
    }
}
