package com.jayptucker.heroesevolved.flare;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The eruption, the film everyone online sees as Sylar's death lets go of everything he stored (docs/time-travel-plan.md,
 * "The eruption and the countdown"): out of the End, across space, into the sun, the sun erupting, and the ejection
 * heading for Earth. Its clock and its stage, shared by the server ({@link SolarFlare}: how long it protects and when the
 * flare's first lines come) and the drawing ({@code client/effects/EruptionFilm}, {@code client/effects/setpiece/EruptionArt}).
 * <p>
 * The stage is its own space, in blocks, drawn round the camera over a black sky, never in the world: each shot is its
 * own set (the island at the origin, then the sun, then Earth), and {@link #camera} says where the lens is and what it
 * looks at, tick by tick.
 */
public final class EruptionGeometry {
    public enum Shot { LEAVE, CROSS, STRIKE, ERUPT, EARTH }

    /** Where each shot starts, in ticks of the film. */
    public static final int LEAVE = 0, CROSS = 100, STRIKE = 230, ERUPT = 330, EARTH = 470;
    /** Its whole length: 32 seconds. */
    public static final int LENGTH = 640;
    /** Someone who logs in while it plays sees the rest only if at least this much is left. */
    public static final int LATE_MIN = 100;
    /** Sneak held this long skips it (the protection still runs to its end). */
    public static final int SKIP_HOLD = 20;
    /** Black or white held over each cut, ticks either side. */
    public static final int CUT = 6;
    /**
     * The film's lens, degrees from the top of the frame to the bottom: its own, not the player's field of view, which at
     * 70 and wider stretched the sun and Earth into ovals toward the frame's sides. The shots are framed for it.
     */
    public static final float LENS = 50;

    public static Shot shot(float t) {
        if (t < CROSS) return Shot.LEAVE;
        if (t < STRIKE) return Shot.CROSS;
        if (t < ERUPT) return Shot.STRIKE;
        if (t < EARTH) return Shot.ERUPT;
        return Shot.EARTH;
    }

    /** Ticks into the shot playing at {@code t}. */
    public static float into(float t) {
        return t - switch (shot(t)) { case LEAVE -> LEAVE; case CROSS -> CROSS; case STRIKE -> STRIKE; case ERUPT -> ERUPT; case EARTH -> EARTH; };
    }

    // ------------------------------------------------------------------
    // Out of the End: the island at the origin, its top at y 0.
    // ------------------------------------------------------------------

    public static final float ISLAND_RADIUS = 46, ISLAND_DEPTH = 42, PILLAR_RING = 34;
    public static final int PILLARS = 10;
    /** The core swells in the island's heart from this tick, and the wave leaves it upward from {@link #LIFT}. */
    public static final int SWELL = 6, LIFT = 34;

    /** The wave's front over the island at {@code s} ticks into the shot: rising faster and faster out of the void. */
    public static float frontHeight(float s) {
        if (s < LIFT) return 4;
        float k = s - LIFT;
        return Math.min(1400, 4 + .12F * k * k);
    }

    /** How wide the wave's front is at that height. */
    public static float frontRadius(float height) { return 8 + height * .22F; }

    // ------------------------------------------------------------------
    // Across space: the lens at the origin looking down +z, chasing the front; the sun far ahead.
    // ------------------------------------------------------------------

    /** The front rides this far ahead of the lens. */
    public static final float CHASE = 46;
    /** Stars stream past this fast (blocks a tick) and are strewn this deep. */
    public static final float STREAM = 22, STREAM_DEPTH = 900;
    public static final Vec3 CROSS_SUN = new Vec3(0, 8, 1100);
    /** The sun's radius as it nears, from a spark to a disc. */
    public static float crossSun(float s) { float k = Mth.clamp(s / (STRIKE - CROSS), 0, 1); return 10 + 190 * k * k * k; }

    // ------------------------------------------------------------------
    // The strike: the sun at the origin, the wave arriving from behind the lens.
    // ------------------------------------------------------------------

    public static final float STRIKE_SUN = 60;
    /** The wave reaches the sun's face this many ticks into the shot. */
    public static final int IMPACT = 34;
    /** Where it strikes: on the face turned to the lens, a little up and to the right. */
    public static final Vec3 IMPACT_AT = new Vec3(14, 16, -55.9);
    /** Where the wave comes from (behind and above the lens). */
    public static final Vec3 STRIKE_FROM = new Vec3(30, 60, -260);

    /** How bright the flare's flash is on the sun at {@code s} ticks into the strike: nothing, a white peak at the impact, fading. */
    public static float flash(float s) {
        if (s < IMPACT - 2) return 0;
        float k = s - IMPACT;
        return k < 0 ? .5F : (float) Math.exp(-k / 14F);
    }

    /** The white over the whole frame at the impact: two frames rising, gone in a few more (a longer wash reads as fog). */
    public static float whiteout(float s) {
        float k = s - IMPACT;
        if (k < -2) return 0;
        return k < 0 ? .4F + .3F * (k + 2) : (float) Math.exp(-k / 3.5F);
    }

    // ------------------------------------------------------------------
    // The eruption: the sun at the origin, seen side-on; the ejection leaves its edge along +x.
    // ------------------------------------------------------------------

    public static final float ERUPT_SUN = 50;
    /** The loop rises from the edge, then breaks open into the ejection from this tick. */
    public static final int BREAK = 44;
    /** The ejection's centre along +x and its radius, {@code s} ticks into the shot. */
    public static float ejectionOut(float s) { float k = Math.max(0, s - BREAK); return ERUPT_SUN + 6 + k * 1.15F + .004F * k * k; }
    public static float ejectionRadius(float s) { float k = Math.max(0, s - BREAK); return 8 + k * .62F; }
    /** The loop's height over the edge before it breaks. */
    public static float loopHeight(float s) { return 6 + 26 * smooth(0, BREAK, s); }

    // ------------------------------------------------------------------
    // Toward Earth: Earth at the origin, the sun far off along +z; the ejection's front closes on Earth.
    // ------------------------------------------------------------------

    public static final float EARTH_RADIUS = 14, FAR_SUN = 9;
    public static final Vec3 EARTH_SUN = new Vec3(0, 0, 560);
    /** The front's distance from the sun at {@code s} ticks into the shot: it never quite reaches Earth. */
    public static float frontFromSun(float s) {
        float k = Mth.clamp(s / (LENGTH - EARTH), 0, 1);
        return 40 + 470 * (1 - (1 - k) * (1 - k));
    }

    // ------------------------------------------------------------------
    // The lens
    // ------------------------------------------------------------------

    /** Where the lens is and what it looks at, {@code t} ticks into the film: {eye, look at}. */
    public static Vec3[] camera(float t) {
        float s = into(t);
        return switch (shot(t)) {
            case LEAVE -> {
                // Wide on the island while it swells, then tilting up after the front until it is gone.
                float up = Math.min(110, frontHeight(s) * .4F);
                yield new Vec3[] {new Vec3(95 - s * .12, 14 + s * .1, -100 + s * .08), new Vec3(0, 8 + up, 0)};
            }
            case CROSS -> {
                Vec3 eye = new Vec3(Mth.sin(s * .031F) * 2.5, Mth.cos(s * .023F) * 1.8, 0);
                yield new Vec3[] {eye, eye.add(.6, .9, 100)};
            }
            case STRIKE -> new Vec3[] {new Vec3(-12, 14, -190 + s * .32), new Vec3(4, 8, 0)};
            // Side-on and close: the sun's edge on the right, the loop and the ejection filling the rest as it grows.
            case ERUPT -> new Vec3[] {new Vec3(70 + s * .1, 10, -175 + s * .05), new Vec3(85 + s * .5, 0, 0)};
            case EARTH -> new Vec3[] {new Vec3(-34 + s * .03, 9 - s * .01, -40 + s * .05), new Vec3(6, 1, 150)};
        };
    }

    /** How dark the screen is between shots: black closing over each cut and opening after it, and over the end. */
    public static float black(float t) {
        float d = Float.MAX_VALUE;
        for (int cut : new int[] {CROSS, ERUPT, EARTH}) d = Math.min(d, Math.abs(t - cut));
        float shade = d >= CUT ? 0 : 1 - d / CUT;
        if (t > LENGTH - 24) shade = Math.max(shade, Mth.clamp((t - (LENGTH - 24)) / 20, 0, 1));
        return shade;
    }

    /** White over the first moments (the rupture's light still fading) and over the strike's flare. */
    public static float white(float t) {
        float start = t < 8 ? (1 - t / 8) * (1 - t / 8) : 0;
        return Math.max(start, shot(t) == Shot.STRIKE ? whiteout(into(t)) * .9F : 0);
    }

    public static float smooth(float a, float b, float x) {
        float k = Mth.clamp((x - a) / (b - a), 0, 1);
        return k * k * (3 - 2 * k);
    }

    private EruptionGeometry() {}
}
