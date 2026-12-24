package com.jayptucker.heroesevolved.newworld;

/**
 * The fall while a player's own game loads the new world ({@code client/newworld/LoadingFall}), its loading screen: its
 * clock, in ticks, and when it may end. The server only knows that they hang in the sky meanwhile
 * ({@link NewWorldGeometry#HANG_MOST}).
 */
public final class LoadingGeometry {
    private LoadingGeometry() {}

    /** The least it lasts (eyes open, and long enough to see the sky and the word), and the most, whatever has loaded by then. */
    public static final int LEAST = 96, MOST = 55 * 20;
    /** Out of the light it begins in, down to shut eyes. */
    public static final int IN = 14;
    /** They try to open their eyes, and lose them again; then they open them, and have them open. */
    public static final int TRY = 16, LOST = 38, OPEN = 42, OPENED = 62;
    /** The land is there: one blink. The lids come down, stay down, and open again on a clear sky. */
    public static final int SHUT = 5, DARK = 3, CLEAR = 9;
    /** Where that leaves them in the time they have in their own eyes ({@link NewWorldGeometry#EYES}): a look at the sky, then over. */
    public static final int EYES_FROM = 64;
    /** How fast they fall from there, so that they leave their own eyes as low as anyone does. */
    public static final double FALL = NewWorldGeometry.EYES_DROP / (NewWorldGeometry.EYES - EYES_FROM);
    /** On a slow computer their lids grow heavy, this often, and never shut: a shut blink means the land is there. */
    public static final int HEAVY = 170;
    /** As open as they get before that blink. */
    public static final float DAZED = .9F;

    /**
     * How many chunks round the one under them must be there and drawn, {@code age} ticks in, for them to come to: all
     * that is in sight at first, then less and less for a slow computer.
     */
    public static int round(int age) { return age < 200 ? 10 : age < 600 ? 4 : 2; }
    /** The share of those that is enough. */
    public static final float ENOUGH = .97F;

    /** Whether they come to now, {@code age} ticks in, with {@code drawn} of what {@link #round} asks for drawn. */
    public static boolean over(int age, float drawn) { return age >= MOST || age >= LEAST && drawn >= ENOUGH; }

    /** How open their eyes are (0 shut, 1 wide) {@code age} ticks in. */
    public static float open(float age) {
        float tried = .4F * smooth(TRY, TRY + 10, age) * (1 - smooth(LOST - 5, LOST, age)), opened = DAZED * smooth(OPEN, OPENED, age);
        float heavy = age < LEAST + 40 ? 0 : (float) Math.pow(Math.sin(Math.PI * ((age - LEAST - 40) % HEAVY) / HEAVY), 12);
        return Math.max(tried, opened * (1 - .4F * heavy));
    }

    /** And as they come to, {@code since} ticks after the land was there: shut by {@link #SHUT}. */
    public static float shutting(float since) { return 1 - smooth(0, SHUT, since); }

    public static float smooth(float from, float to, float v) {
        float k = Math.clamp((v - from) / (to - from), 0, 1);
        return k * k * (3 - 2 * k);
    }
}
