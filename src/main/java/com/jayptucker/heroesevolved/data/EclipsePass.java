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
 * @param moon  the moon's half-width ({@link #MOON}, or {@link #SMALL_MOON} in a ring Eclipse)
 * @param fire  how far the ring round a small moon has caught, 0 to 1: always 0 when the moon covers the sun
 */
public record EclipsePass(float x, float z, float shows, float dark, float corona, float blaze, float moon, float fire) {
    /**
     * The moon's half-width: as much more than the sun's as it takes to touch the sun's edge from inside at the very start
     * and end of totality ({@link EclipseTimeline#TOTALITY_DRIFT} of the way from there to first contact).
     */
    public static final float MOON = (1 + EclipseTimeline.TOTALITY_DRIFT) / (1 - EclipseTimeline.TOTALITY_DRIFT);
    /** The same in a ring Eclipse, when it is farther off: as much less than the sun's as lets the ring close, and break, at its edge. */
    public static final float SMALL_MOON = (1 - EclipseTimeline.RING_DRIFT) / (1 + EclipseTimeline.RING_DRIFT);
    public static final EclipsePass NONE = new EclipsePass(0, 9, 1, 0, 0, 0, MOON, 0);
    /** The moon's way across: mostly along the sun's own path, a little aslant, as its orbit is to the sun's. */
    private static final float ACROSS_X = .42F, ACROSS_Z = -.9075F;
    /** How little of the sun is left when the corona starts to show, and when the last bead does. */
    private static final float CORONA_FROM = .035F, BEAD_FROM = .09F;
    /** How long the corona takes to come up once the sun is gone, and the last bead to go out (ticks). */
    private static final float CORONA_TICKS = 50, BEAD_TICKS = 34;
    /** The ring catches this long before it closes, and burns whole this long after (ticks); it goes out the same way. */
    private static final float FIRE_BEFORE = 50, FIRE_AFTER = 70;

    /** {@code round}: a round sun and moon (a shader pack's), or the game's square ones. */
    public static EclipsePass at(EclipseTimeline timeline, double now, boolean round) {
        Phase phase = now < 0 && !timeline.scheduled() ? Phase.NONE : timeline.phaseAt(now);
        if (phase == Phase.NONE) return NONE;
        float moon = timeline.ring() ? SMALL_MOON : MOON;
        // From where their edges meet to where they part. (A square's edges meet along one side, whichever the moon comes from.)
        float way = timeline.moonTravel(now) * (1 + moon) / (round ? 1 : Math.max(Math.abs(ACROSS_X), Math.abs(ACROSS_Z)));
        float x = ACROSS_X * way, z = ACROSS_Z * way, shows = shows(x, z, moon, round), dark = timeline.darkness(now);
        double edge = Math.min(now - timeline.totalityStart(), timeline.totalityEnd() - now);
        if (timeline.ring()) return new EclipsePass(x, z, shows, dark, 0, 0, moon, smooth(((float) edge + FIRE_BEFORE) / (FIRE_BEFORE + FIRE_AFTER)));
        if (phase != Phase.TOTALITY) return new EclipsePass(x, z, shows, dark, .45F * smooth(1 - shows / CORONA_FROM),
                smooth(1 - shows / BEAD_FROM) * (.35F + .65F * smooth(1 - shows / (BEAD_FROM / 3))), moon, 0);
        float bead = Mth.clamp(1 - (float) edge / BEAD_TICKS, 0, 1);
        return new EclipsePass(x, z, 0, dark, .45F + .55F * smooth((float) edge / CORONA_TICKS), bead * bead, moon, 0);
    }

    /** How much of the sun a moon {@code moon} in half-width, standing at {@code x, z}, leaves showing. */
    static float shows(float x, float z, float moon, boolean round) {
        if (!round) return 1 - overlap(x, moon) * overlap(z, moon) / 4;
        double d = Math.sqrt(x * x + z * z), k = moon;
        if (d >= 1 + k) return 1;
        if (d <= Math.abs(k - 1)) return k >= 1 ? 0 : (float) (1 - k * k);
        double sun = Math.acos((d * d + 1 - k * k) / (2 * d)), over = Math.acos((d * d + k * k - 1) / (2 * d * k));
        double both = sun + k * k * over - .5 * Math.sqrt((-d + 1 + k) * (d + 1 - k) * (d - 1 + k) * (d + 1 + k));
        return (float) Mth.clamp(1 - both / Math.PI, 0, 1);
    }

    private static float overlap(float at, float moon) { return Math.max(0, Math.min(1, at + moon) - Math.max(-1, at - moon)); }

    private static float smooth(float value) {
        float t = Mth.clamp(value, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
