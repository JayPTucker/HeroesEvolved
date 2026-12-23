package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.flare.FlareWatch;

/** The new world's flare countdown as this client knows it (network/FlareWatchPayload), run on between the server's words by this computer's own clock. */
public final class FlareWatchClient {
    /** For this long after finding out, and through its last day, the countdown is drawn large; otherwise as one small line. */
    private static final long FRESH = 20_000, LAST = 24 * 3_600_000L;
    private static long arrives, length, foundAt;
    /** What is left while the clock stands still, or -1 while it runs. */
    private static long still = -1;

    private FlareWatchClient() {}

    public static void set(long remaining, long length, boolean fresh, boolean still) {
        long now = System.currentTimeMillis();
        FlareWatchClient.length = length;
        FlareWatchClient.still = still ? remaining : -1;
        // Only a real change moves it, or each word from the server would jog the seconds.
        if (Math.abs(arrives - now - remaining) > 1500) arrives = now + remaining;
        if (fresh) foundAt = now;
    }

    /** Forgets it (leaving a world). */
    public static void clear() { arrives = length = foundAt = 0; still = -1; }

    public static boolean active() { return length > 0; }
    public static long remaining() { return still >= 0 ? still : Math.max(0, arrives - System.currentTimeMillis()); }
    /** 0 at its start to 1 as it hits. */
    public static float progress() { return active() ? (float) (1 - Math.min(1, remaining() / (double) length)) : -1; }
    public static boolean large() { return remaining() <= LAST || System.currentTimeMillis() - foundAt < FRESH; }
    /** While "The Sun Will Flare" stands across the screen: the objective at its side waits. */
    public static boolean announcing() { return System.currentTimeMillis() - foundAt < 7_000; }
    public static String countdown() { return FlareWatch.words(remaining()); }
}
