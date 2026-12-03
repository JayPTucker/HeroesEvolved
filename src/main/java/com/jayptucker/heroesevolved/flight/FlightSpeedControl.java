package com.jayptucker.heroesevolved.flight;

public final class FlightSpeedControl {
    private FlightSpeedControl() {}
    /** A new flyer can cruise at once; each Power Level up to 4 opens the next speed (Trello, November 2026). */
    public static int maximumStep(int level) { return Math.clamp(level, 1, 4); }
    public static int adjust(int current, int direction, int level) {
        return Math.clamp(Math.clamp(current, 0, maximumStep(level)) + Integer.signum(direction), 0, maximumStep(level));
    }
    /**
     * Forward speed at a wheel step. The top step is one and a half times the configured cruise speed (3 blocks a
     * tick at the default 2); the lower steps were raised so the first one is already quick (1.35, 1.9, 2.45, 3).
     */
    public static double speed(int step, double configuredMaximum) {
        return step <= 0 ? 0 : configuredMaximum * (.4D + .275D * Math.clamp(step, 1, 4));
    }
}
