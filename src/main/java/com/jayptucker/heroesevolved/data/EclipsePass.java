package com.jayptucker.heroesevolved.data;

import com.jayptucker.heroesevolved.data.EclipseTimeline.Phase;
import net.minecraft.util.Mth;

/**
 * One moment of the moon going over the sun, as a real one goes: where the moon is and what light is left. Everything the
 * sky draws of an Eclipse ({@code render/EclipseSkyRenderer}, and the moon over the struck sun in {@code render/StruckSun})
 * is read from this, so they can't disagree; it is only numbers, so tests can ask it too.
 *
 * <p>Lengths are in halves of the sun, in the sun's own frame: {@code x} level across its path, {@code z} ahead of it, to
 * the west. The moon goes round the same way the sky's other lights do but falls behind them, so it comes on from the west
 * and goes off to the east, as in life.
 *
 * @param x     the moon's middle
 * @param z     the moon's middle
 * @param shows how much of the sun's face still shows, 1 (all of it) to 0
 * @param dark  how dark the day is ({@link EclipseTimeline#darkness})
 * @param corona how much of the corona can be seen: none till the last sliver of the sun, all of it in full dark
 * @param blaze the last bead of the sun, and the first: 0 but for the seconds round either end of totality
 */
public record EclipsePass(float x, float z, float shows, float dark, float corona, float blaze) {
    public static final EclipsePass NONE = new EclipsePass(0, 9, 1, 0, 0, 0);
    /**
     * The moon's half-width: as much more than the sun's as it takes to touch the sun's edge from inside at the very start
     * and end of totality ({@link EclipseTimeline#TOTALITY_DRIFT} of the way from there to first contact).
     */
    public static final float MOON = (1 + EclipseTimeline.TOTALITY_DRIFT) / (1 - EclipseTimeline.TOTALITY_DRIFT);
    /** The moon's way across: mostly along the sun's own path, a little aslant, as its orbit is to the sun's. */
    private static final float ACROSS_X = .42F, ACROSS_Z = -.9075F;
    /** How little of the sun is left when the corona starts to show, and when the last bead does. */
    private static final float CORONA_FROM = .035F, BEAD_FROM = .09F;
    /** How long the corona takes to come up once the sun is gone, and the last bead to go out (ticks). */
    private static final float CORONA_TICKS = 50, BEAD_TICKS = 34;

    /** {@code round}: a round sun and moon (a shader pack's), or the game's square ones. */
    public static EclipsePass at(EclipseTimeline timeline, double now, boolean round) {
        Phase phase = now < 0 && !timeline.scheduled() ? Phase.NONE : timeline.phaseAt(now);
        if (phase == Phase.NONE) return NONE;
        // From where their edges meet to where they part. (A square's edges meet along one side, whichever the moon comes from.)
        float way = timeline.moonTravel(now) * (1 + MOON) / (round ? 1 : Math.max(Math.abs(ACROSS_X), Math.abs(ACROSS_Z)));
        float x = ACROSS_X * way, z = ACROSS_Z * way, shows = shows(x, z, round), dark = timeline.darkness(now);
        if (phase != Phase.TOTALITY) return new EclipsePass(x, z, shows, dark, .45F * smooth(1 - shows / CORONA_FROM),
                smooth(1 - shows / BEAD_FROM) * (.35F + .65F * smooth(1 - shows / (BEAD_FROM / 3))));
        double edge = Math.min(now - timeline.totalityStart(), timeline.totalityEnd() - now);
        float bead = Mth.clamp(1 - (float) edge / BEAD_TICKS, 0, 1);
        return new EclipsePass(x, z, 0, dark, .45F + .55F * smooth((float) edge / CORONA_TICKS), bead * bead);
    }

    /** How much of the sun a moon standing at {@code x, z} leaves showing. */
    static float shows(float x, float z, boolean round) {
        if (!round) return 1 - overlap(x) * overlap(z) / 4;
        double d = Math.sqrt(x * x + z * z), k = MOON;
        if (d >= 1 + k) return 1;
        if (d <= k - 1) return 0;
        double sun = Math.acos((d * d + 1 - k * k) / (2 * d)), moon = Math.acos((d * d + k * k - 1) / (2 * d * k));
        double both = sun + k * k * moon - .5 * Math.sqrt((-d + 1 + k) * (d + 1 - k) * (d - 1 + k) * (d + 1 + k));
        return (float) Mth.clamp(1 - both / Math.PI, 0, 1);
    }

    private static float overlap(float at) { return Math.max(0, Math.min(1, at + MOON) - Math.max(-1, at - MOON)); }

    private static float smooth(float value) {
        float t = Mth.clamp(value, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
