package com.jayptucker.heroesevolved.client;

import net.minecraft.util.Mth;

/**
 * When something new starts driving a body, carries what was drawn across to it. Whoever uses one keeps the difference
 * between the last thing drawn and the new target at the change, and adds {@link #left} of it: all of it on the first
 * frame, so nothing jumps, and none once the blend ends. The new target stays live the whole time (a walk keeps
 * walking, an aim keeps aiming), and a blend interrupted by another carries on from what is on screen.
 *
 * <p>All times are in milliseconds on the clock the gesture runs on.
 */
final class Blend {
    /** Not drawn for this long (out of view, or in first person), there is nothing on screen to carry over. */
    private static final int STALE = 300;

    private long source, changed, seen;
    private int length;
    private boolean leaving, fresh = true;

    /**
     * Call once a frame. True when {@code source} changed and the last thing drawn should be carried over: the caller
     * then sets its differences. {@code stale()} says when they should be nothing instead.
     *
     * @param began   when the new source began, for a body first seen after it did
     * @param leaving back to nothing in particular: eases out of the old pose as well as into the new
     */
    boolean changes(long source, long now, long began, int length, boolean leaving) {
        boolean was = fresh;
        boolean same = !fresh && source == this.source;
        boolean gone = !fresh && !drawn(now);
        fresh = false;
        seen = now;
        if (same && !gone) return false;
        this.source = source;
        this.leaving = leaving;
        // Nothing on screen to blend from: be there already.
        this.length = gone ? 0 : length;
        changed = was ? Math.min(began, now) : now;
        return true;
    }

    /** How much of the difference is left: 1 as the blend begins, 0 once it has ended. */
    float left(long now) {
        if (length <= 0) return 0;
        float p = Mth.clamp((now - changed) / (float) length, 0, 1), rest = 1 - p;
        // Into a gesture most of the way is covered at once, so a strike still lands on its tick.
        return leaving ? rest * rest * (3 - 2 * rest) : rest * rest * rest;
    }

    boolean stale() { return length <= 0; }

    /** Whether this was on screen a moment ago. */
    boolean drawn(long now) { return now >= seen && now - seen <= STALE; }

    long seen() { return seen; }
}
