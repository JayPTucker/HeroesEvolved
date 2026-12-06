package com.jayptucker.heroesevolved.flight;

public final class FlightSpeedControl {
    private FlightSpeedControl() {}
    /** A new flyer can cruise at once; each Power Level up to 4 opens the next speed (Trello, November 2026). */
    public static int maximumStep(int level) { return Math.clamp(level, 1, 4); }
    public static int adjust(int current, int direction, int level) {
        return Math.clamp(Math.clamp(current, 0, maximumStep(level)) + Integer.signum(direction), 0, maximumStep(level));
    }
    /**
     * Forward speed at a wheel step for Flame Flight's jets: the top step is one and a half times the configured cruise
     * speed (3 blocks a tick at the default 2); the lower steps were raised so the first one is already quick (1.35,
     * 1.9, 2.45, 3), which the jets really fly since December 2026 ({@code PyroFlightService} eases past vanilla's air
     * friction, which had held the top to 2.27). Flight itself flies faster: {@link #cruise}.
     */
    public static double speed(int step, double configuredMaximum) {
        return step <= 0 ? 0 : configuredMaximum * (.4D + .275D * Math.clamp(step, 1, 4));
    }

    /**
     * Flight's cruise at a wheel step, as a share of the configured cruise speed (December 2026, the user's ask: Flight
     * had few moves for a fight, so it should at least be fast). At the default 2 that is 1.1, 1.6, 2.5 and 3.2 blocks a
     * tick, and since the same change the flyer really flies them ({@code FlightService.applyForwardFlightMovement}).
     * Before it, vanilla's air friction held every step to three quarters of its {@link #speed}: the top flew at 2.2,
     * not 3, so 3.2 is 45% faster than what players knew. The first step stays above the barrier's re-arm line
     * ({@link SoundBarrier#REARM}) and the second under the barrier itself, so only the two top steps break it.
     */
    private static final double[] CRUISE = {0, .55, .8, 1.25, 1.6};

    public static double cruise(int step, double configuredMaximum) {
        return Math.min(MAXIMUM, configuredMaximum * CRUISE[Math.clamp(step, 0, 4)]);
    }

    /** No cruise is faster than Skyburst's peak, whatever the config says. */
    public static final double MAXIMUM = 10;

    /**
     * The fastest a flyer cruises while the world ahead of them is still loading: the top speed as it was really flown
     * before December 2026, so flying faster never asks more chunks a second of the server than it did.
     */
    public static final double OUTRUN = 2.2;

    /**
     * How far ahead the world must be loaded before a flyer may cruise faster than {@link #OUTRUN}: a second of travel,
     * but never past the view distance's edge less two chunks, and at least two chunks.
     */
    public static double lookahead(double speed, int viewDistance) {
        return Math.clamp(speed * 20, 32, Math.max(32, (viewDistance - 2) * 16));
    }
}
