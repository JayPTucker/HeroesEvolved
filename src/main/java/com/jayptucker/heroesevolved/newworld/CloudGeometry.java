package com.jayptucker.heroesevolved.newworld;

/**
 * The fall through the clouds while a player's own game loads the new world ({@code client/newworld/CloudFall}): its clock,
 * in ticks, and when it may end. The server only knows that they hang in the sky meanwhile ({@link NewWorldGeometry#HANG_MOST}).
 */
public final class CloudGeometry {
    private CloudGeometry() {}

    /** The least it lasts (the gap and the town in it are always seen), and the most, whatever has loaded by then. */
    public static final int LEAST = 54, MOST = 55 * 20;
    /** Out of the light it begins in, and into the white it ends in. */
    public static final int IN = 14, OUT = 14;
    /** The gap in the clouds: when it starts to open, is open, starts to shut and is shut. */
    public static final int GAP = 15, OPEN = 26, SHUT = 41, SHUTS = 52;
    /** The sun on the dome: when it begins to catch, and when it is gone. */
    public static final int GLINT = 25, GLINTS = 41;

    /**
     * How many chunks round the one under them must be there and drawn, {@code age} ticks in, for the clouds to break: all
     * that is in sight at first, then less and less for a slow computer.
     */
    public static int round(int age) { return age < 200 ? 10 : age < 600 ? 4 : 2; }
    /** The share of those that is enough. */
    public static final float ENOUGH = .97F;

    /** Whether the clouds break now, {@code age} ticks in, with {@code drawn} of what {@link #round} asks for drawn. */
    public static boolean over(int age, float drawn) { return age >= MOST || age >= LEAST && drawn >= ENOUGH; }

    public static float gap(float age) { return smooth(GAP, OPEN, age) * (1 - smooth(SHUT, SHUTS, age)); }
    public static float glint(float age) { return smooth(GLINT, GLINT + 5, age) * (1 - smooth(GLINT + 7, GLINTS, age)); }

    public static float smooth(float from, float to, float v) {
        float k = Math.clamp((v - from) / (to - from), 0, 1);
        return k * k * (3 - 2 * k);
    }
}
