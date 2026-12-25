package com.jayptucker.heroesevolved.data;

import net.minecraft.util.Mth;

/**
 * One Eclipse, measured in game ticks from first contact. Shared by the server (phases,
 * suppression, rolls) and the client (moon position, shadow), so both agree on every frame.
 */
public record EclipseTimeline(long startGameTime, int approachTicks, int totalityTicks, int departureTicks) {
    /** A sentinel start, since skipping to totality in a young world can start before tick 0. */
    private static final long UNSCHEDULED = Long.MIN_VALUE;
    public static final EclipseTimeline NONE = new EclipseTimeline(UNSCHEDULED, 0, 0, 0);

    public enum Phase { NONE, APPROACH, TOTALITY, DEPARTURE }

    /** Ticks over which the umbra sweeps in (or out) at the edges of totality. */
    public static final float UMBRA_SWEEP_TICKS = 60;

    public boolean scheduled() {
        return startGameTime != UNSCHEDULED;
    }

    public long totalityStart() {
        return startGameTime + approachTicks;
    }

    public long totalityEnd() {
        return totalityStart() + totalityTicks;
    }

    public long endGameTime() {
        return totalityEnd() + departureTicks;
    }

    public Phase phaseAt(double time) {
        if (!scheduled() || time < startGameTime || time >= endGameTime()) return Phase.NONE;
        if (time < totalityStart()) return Phase.APPROACH;
        if (time < totalityEnd()) return Phase.TOTALITY;
        return Phase.DEPARTURE;
    }

    /**
     * Signed moon offset in sun-radii: -1 at first contact, 0 at mid-totality, +1 at last contact.
     * The moon covers the whole sun for the length of totality, drifting only slightly.
     */
    public float moonTravel(double time) {
        Phase phase = phaseAt(time);
        return switch (phase) {
            case NONE -> time < startGameTime ? -1 : 1;
            case APPROACH -> -(1 - (float) ((time - startGameTime) / approachTicks)) * (1 - TOTALITY_DRIFT) - TOTALITY_DRIFT;
            case TOTALITY -> TOTALITY_DRIFT * across((float) ((time - totalityStart()) / totalityTicks * 2 - 1));
            case DEPARTURE -> (float) ((time - totalityEnd()) / departureTicks) * (1 - TOTALITY_DRIFT) + TOTALITY_DRIFT;
        };
    }

    /**
     * How far through its little drift the moon is in totality, both -1 to 1. It comes in at the speed it crossed the sun at
     * and all but stops: at one steady crawl it stopped dead as it touched the sun's edge, and the last beads hung there for
     * half a minute. It goes out the same way.
     */
    private float across(float through) {
        float steady = .4F, far = Math.abs(through);
        // How many times faster than a steady drift it is going at either end.
        float speed = (1 - TOTALITY_DRIFT) / Math.max(1, approachTicks) * totalityTicks / (2 * TOTALITY_DRIFT);
        double power = Math.max(1, (speed - steady) / (1 - steady));
        return Math.signum(through) * (float) (steady * far + (1 - steady) * Math.pow(far, power));
    }

    /** How much of the sun is hidden, 0 (none) to 1 (totality). */
    public float coverage(double time) {
        Phase phase = phaseAt(time);
        if (phase == Phase.NONE) return 0;
        if (phase == Phase.TOTALITY) return 1;
        return Mth.clamp(1 - (Math.abs(moonTravel(time)) - TOTALITY_DRIFT) / (1 - TOTALITY_DRIFT), 0, 1);
    }

    /**
     * Strength of the shadow on the ground, 0 to 1. Daylight barely changes until the last sliver
     * of sun, then the umbra rushes in over a few seconds, the way a real totality arrives.
     */
    public float darkness(double time) {
        Phase phase = phaseAt(time);
        if (phase == Phase.NONE) return 0;
        float partial = (float) Math.pow(coverage(time), 4) * PARTIAL_SHADOW;
        if (phase != Phase.TOTALITY) return partial;
        double fromEdge = Math.min(time - totalityStart(), totalityEnd() - time);
        float sweep = Mth.clamp((float) (fromEdge / UMBRA_SWEEP_TICKS), 0, 1);
        return Mth.lerp(sweep * sweep * (3 - 2 * sweep), PARTIAL_SHADOW, 1);
    }

    /** Fraction of the moon's offset left during totality, so it visibly drifts but never uncovers. */
    public static final float TOTALITY_DRIFT = 0.04F;
    private static final float PARTIAL_SHADOW = 0.45F;
}
