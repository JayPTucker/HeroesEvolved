package com.jayptucker.heroesevolved.story.sylar;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The timing and the path of "too fast" ({@link SylarDrain}): Sylar folds in, lifts the player by the throat, talks,
 * drains them and lets go. One place for the numbers, read by the server (where the body is held, when the drop lands)
 * and by the drawing ({@code client/SylarGripView}: the held view and the choke; {@code SylarArt}'s drain), so the
 * body the player sees rises along the very path the server holds it on, and the drain lands as its last piece seats.
 */
public final class SylarGrip {
    /** From his fold in to the grip; the lift; the drain (the art's life); after letting go, how long the choke eases. */
    public static final int ARRIVE = 16, LIFT = 18, DRAIN = 70, EASE = 30;
    /** How high he lifts them (less where a ceiling is lower), and how near and far from them he may stand. */
    public static final double LIFT_HEIGHT = 1.3, NEAR = 4.5, FAR = 7;
    /** The gear rings round the body the drain takes apart: rings, and teeth on each. */
    public static final int RINGS = 3, TEETH = 12;

    private SylarGrip() {}

    /**
     * Where the held body's feet are {@code t} ticks into the grip: eased up from {@code from} to {@code hold} over
     * {@link #LIFT}, then hanging with a slow bob, as feet do that can't find the ground.
     */
    public static Vec3 held(Vec3 from, Vec3 hold, float t) {
        if (t <= 0) return from;
        float k = Math.min(1, t / LIFT), e = k * k * (3 - 2 * k);
        Vec3 at = from.lerp(hold, e);
        return k >= 1 ? at.add(0, Math.sin((t - LIFT) * 0.2) * 0.04, 0) : at;
    }

    /**
     * How tight his grip is, 0 to 1, {@code t} ticks into it: closing as he lifts, held while he talks, near the end of
     * breath through the drain ({@code drain}: the tick it began, or below 0 before), and easing away after he lets go
     * ({@code release}, likewise).
     */
    public static float choke(float t, float drain, float release) {
        if (t <= 0) return 0;
        float k = 0.55F * Math.min(1, t / LIFT);
        if (drain >= 0 && t >= drain) k = Mth.lerp(Math.min(1, (t - drain) / 20F), 0.55F, 0.95F);
        if (release >= 0 && t >= release) k *= 1 - Math.min(1, (t - release) / EASE);
        return Math.max(0, k);
    }

    /**
     * When tooth {@code i} of ring {@code ring} breaks off and starts for his hand, in ticks into the drain: the rings
     * come apart from the feet up, a tooth at a time, the last leaving with time to reach him before {@link #DRAIN}.
     */
    public static float leaves(int ring, int i) {
        return 6 + (ring * TEETH + i) * (DRAIN - 6 - FLIGHT - 6) / (float) (RINGS * TEETH);
    }

    /** How long a tooth takes from the ring to his hand. */
    public static final int FLIGHT = 14;

    /** How many teeth have reached his hand {@code t} ticks into the drain. */
    public static int arrived(float t) {
        int n = 0;
        for (int r = 0; r < RINGS; r++) for (int i = 0; i < TEETH; i++) if (t >= leaves(r, i) + FLIGHT) n++;
        return n;
    }
}
