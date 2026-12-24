package com.jayptucker.heroesevolved.cutscene;

/**
 * A level's clock without its jumps. The server tells a client the time once a second, and the client's clock leaps to it: a
 * tick either way whenever the two fall out of step, half a second back every second on a server that runs at half speed, two
 * seconds after a stall. A film timed by that clock leaps with it, and its camera and everyone in it leap too. This one takes the
 * leaps out and makes up the difference by running a little faster or slower for a while, so it is never far from the server's
 * and never goes back. With no corrections it is exactly the level's clock.
 *
 * <p>All in doubles: a world played for a few weeks is millions of ticks old, and a float that size can no longer hold a
 * part of a tick (at 26 million it moves two ticks at a time, ten camera moves a second at any frame rate). Pure sums, so a
 * game test can run it ({@code CutsceneClockGameTests}); the client's is {@code client/FilmClock}.</p>
 */
public final class SteadyClock {
    /** Ticks it takes to make up most of a difference, and how much faster or slower than the server it may run to do it. */
    private static final double EASE = 40, HASTE = .25;
    /** However unsteady the server, it runs at no less than this much of its own pace, and no more than so much over it. */
    private static final double SLOWEST = .4, FASTEST = 1.8;
    /** A difference no film should run through (another world, a server gone for ages): taken at once. */
    private static final double LOST = 200;

    /** What the server's corrections add up to, and how much of it is made up. */
    private double told, made;
    /** The clock with no corrections in it (ticks this client counted), last frame. */
    private double counted = Double.NaN;
    /** How fast the corrections grow (a server at half speed: -.5), and when and what they were last measured from. */
    private double drift, measured = Double.NaN, was;

    public void reset() {
        told = made = drift = was = 0;
        counted = measured = Double.NaN;
    }

    /** The server's word: the level's clock said {@code from}, and is set to {@code to}. */
    public void set(long from, long to) {
        told += to - from;
        if (Double.isNaN(counted)) { made = told; return; }
        if (Double.isNaN(measured)) { measured = counted; was = told; return; }
        double over = counted - measured;
        // Two packets on each other's heels say nothing of its pace.
        if (over < 5) return;
        drift += .35 * (Math.clamp((told - was) / over, SLOWEST - 1, FASTEST - 1) - drift);
        measured = counted;
        was = told;
    }

    /** Once a frame: the level's clock stands at {@code raw} (its ticks and the part of one). */
    public void frame(double raw) {
        double now = raw - told, ran = now - counted;
        if (Double.isNaN(ran) || Math.abs(ran) > LOST || Math.abs(told - made) > LOST) {
            counted = now;
            made = told;
            drift = 0;
            measured = Double.NaN;
            return;
        }
        if (ran <= 0) return;
        counted = now;
        double since = Double.isNaN(measured) ? 0 : counted - measured;
        // Two seconds with no word: how fast it was falling behind says nothing any more.
        double pace = since > 40 ? 0 : drift, due = told + pace * since;
        double rate = Math.clamp(pace + Math.clamp((due - made) / EASE, -HASTE, HASTE), SLOWEST - 1, FASTEST - 1);
        made += rate * ran;
    }

    /** What to add to the level's clock now to have this one. */
    public double offset() { return made - told; }
    public double at(double raw) { return raw + offset(); }
}
