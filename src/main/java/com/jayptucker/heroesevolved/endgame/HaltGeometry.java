package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.endgame.ReckoningGeometry.Cast;
import net.minecraft.util.Mth;

/**
 * The Space-Time owner's last try to stop time, in the black hole's pull (docs/the-living-seal.md, "His death and the
 * black hole"). The user, December 23, 2026: "Peter would shout to the space-time user after his powers are taken, saying
 * to stop time as claire begins to fly away, which may pan to the space-time user trying to stop it, then their powers get
 * taken", and "We may see the space-time user's clock under their feet, indicating them trying to use their powers, but
 * the black hole sucks theirs first".
 *
 * <p>Hurt, they turn back to the hole and throw a hand out at it; their clock is drawn round on the ground under them and
 * its hands slow; the hole begins to tear their power out, the hands shudder and run backward, and the clock is torn up
 * off the ground after it; they go down on their knees. Nothing ever stops. Every beat is in ticks from {@link #at}, read
 * by the server ({@code endgame/hole/Inrush}), the body ({@link LastCutMotion}), the clock ({@code HaltArt}) and the film.</p>
 */
public final class HaltGeometry {
    private HaltGeometry() {}

    /** Turned round to it by here; the hand is out, and the clock begins to be drawn; its hands are in it by the third. */
    public static final int TURNED = 9, REACH = 14, DRAWN = 24;
    /** The clock's hands slow from here; the hole begins to tear the power out; the hands shudder and run backward. */
    public static final int SLOWS = 30, TEAR = 36, FAILS = 50;
    /** The last of it is torn out, and the clock off the ground after it; they are down on their knees by the second. */
    public static final int BREAK = 66, DOWN = 77;
    /** The whole of it (eight of the hole's jolts), and how long the torn clock takes to fly into the hole. */
    public static final int TICKS = 88, FLIES = 26;
    /** The clock's size on the ground, in blocks. */
    public static final float RADIUS = 1.9F;

    /**
     * When it begins, in ticks after the hole turns on everyone: as Peter (or whichever of the two is here) has shouted for
     * it; with neither of them here, almost at once, by themselves.
     */
    public static int at(Cast cast) { return switch (cast) { case BOTH -> ReckoningGeometry.TRY; case PETER, CLAIRE -> ReckoningGeometry.ONE_TRY; case NONE -> 6; }; }

    /** Where the minute hand has turned to at {@code t}, in turns: running, slowed nearly to a stop, then dragged backward. */
    public static float minute(float t) {
        float run = Mth.clamp(t - REACH, 0, SLOWS - REACH) * .05F, k = Mth.clamp((t - SLOWS) / (FAILS - SLOWS), 0, 1);
        float slow = .05F * (FAILS - SLOWS) * (k - k * k / 2), back = Math.max(0, t - FAILS);
        return run + slow - .005F * back * back;
    }
}
