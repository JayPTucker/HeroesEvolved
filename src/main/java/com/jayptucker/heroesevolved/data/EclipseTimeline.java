package com.jayptucker.heroesevolved.data;

import net.minecraft.util.Mth;

/**
 * One Eclipse, measured in game ticks from first contact. Shared by the server (phases,
 * suppression, rolls) and the client (moon position, shadow), so both agree on every frame.
 *
 * @param totalityTicks how long its middle lasts: totality, or a ring Eclipse's ring
 * @param ring          a ring Eclipse: the moon is too far off to cover the sun, and its middle is a {@link Phase#RING}, never dark
 */
public record EclipseTimeline(long startGameTime, int approachTicks, int totalityTicks, int departureTicks, boolean ring) {
    /** A sentinel start, since skipping to totality in a young world can start before tick 0. */
    private static final long UNSCHEDULED = Long.MIN_VALUE;
    public static final EclipseTimeline NONE = new EclipseTimeline(UNSCHEDULED, 0, 0, 0);

    /**
     * (Kept by number in saved worlds, so a new one goes last.) {@code RING} stands where {@code TOTALITY} would in a ring
     * Eclipse, and is a phase of its own so that nothing that waits for the dark (silenced powers, the blackout, the Company's
     * raids) takes it for that; what happens in the middle of either asks {@link #middle}.
     */
    public enum Phase {
        NONE, APPROACH, TOTALITY, DEPARTURE, RING;

        /** The middle of an Eclipse, dark or not: when powers are handed out and Helixite soaks. */
        public boolean middle() { return this == TOTALITY || this == RING; }

        /** Whether some of the sun shows round the moon, and burns whoever stares at it. */
        public boolean burns() { return this == APPROACH || this == DEPARTURE || this == RING; }
    }

    /** One that goes all the way dark. */
    public EclipseTimeline(long startGameTime, int approachTicks, int totalityTicks, int departureTicks) {
        this(startGameTime, approachTicks, totalityTicks, departureTicks, false);
    }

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
        if (time < totalityEnd()) return ring ? Phase.RING : Phase.TOTALITY;
        return Phase.DEPARTURE;
    }

    /**
     * Signed moon offset in sun-radii: -1 at first contact, 0 at mid-totality, +1 at last contact.
     * Through the middle it only drifts a little: over the whole sun, or, too small to cover it, inside its edge.
     */
    public float moonTravel(double time) {
        Phase phase = phaseAt(time);
        float drift = drift();
        return switch (phase) {
            case NONE -> time < startGameTime ? -1 : 1;
            case APPROACH -> -(1 - (float) ((time - startGameTime) / approachTicks)) * (1 - drift) - drift;
            case TOTALITY, RING -> drift * across((float) ((time - totalityStart()) / totalityTicks * 2 - 1));
            case DEPARTURE -> (float) ((time - totalityEnd()) / departureTicks) * (1 - drift) + drift;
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
        float speed = (1 - drift()) / Math.max(1, approachTicks) * totalityTicks / (2 * drift());
        double power = Math.max(1, (speed - steady) / (1 - steady));
        return Math.signum(through) * (float) (steady * far + (1 - steady) * Math.pow(far, power));
    }

    /** How far the moon has come over the sun, 0 (not at all) to 1 (totality, or the ring closed round it). */
    public float coverage(double time) {
        Phase phase = phaseAt(time);
        if (phase == Phase.NONE) return 0;
        if (phase.middle()) return 1;
        return Mth.clamp(1 - (Math.abs(moonTravel(time)) - drift()) / (1 - drift()), 0, 1);
    }

    /**
     * Strength of the shadow on the ground, 0 to 1. Daylight barely changes until the last sliver
     * of sun, then the umbra rushes in over a few seconds, the way a real totality arrives. Under a ring there is no umbra:
     * the day only goes thin and strange, and stays so.
     */
    public float darkness(double time) {
        Phase phase = phaseAt(time);
        if (phase == Phase.NONE) return 0;
        float partial = (float) Math.pow(coverage(time), 4) * PARTIAL_SHADOW;
        if (!phase.middle()) return partial;
        double fromEdge = Math.min(time - totalityStart(), totalityEnd() - time);
        float sweep = Mth.clamp((float) (fromEdge / (ring ? RING_TICKS : UMBRA_SWEEP_TICKS)), 0, 1);
        return Mth.lerp(sweep * sweep * (3 - 2 * sweep), PARTIAL_SHADOW, ring ? RING_SHADOW : 1);
    }

    /** How much of its way the moon drifts through the middle, either side of it: as far as it can without uncovering the sun, or breaking the ring. */
    public float drift() { return ring ? RING_DRIFT : TOTALITY_DRIFT; }

    /** {@link #drift} in totality, and under a ring: the moon's size follows from it ({@link EclipsePass#moon}). */
    public static final float TOTALITY_DRIFT = 0.04F, RING_DRIFT = 0.075F;
    /** How dark a ring Eclipse gets, and how long that takes once the ring has closed (ticks). */
    public static final float RING_SHADOW = 0.62F, RING_TICKS = 120;
    private static final float PARTIAL_SHADOW = 0.45F;
}
