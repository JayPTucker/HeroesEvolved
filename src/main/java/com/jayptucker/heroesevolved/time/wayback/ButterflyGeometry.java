package com.jayptucker.heroesevolved.time.wayback;

import com.jayptucker.heroesevolved.story.sylar.FrozenCityGeometry;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The butterfly effect (the user, December 21, 2026; docs/time-travel-plan.md, "The butterfly effect"): Sylar is one hit
 * from dead when the Space-Time player from some later day folds in between him and everyone, a hand thrown out at him,
 * and shouts "NO!". Before they can do more they fade in and out of reality and are gone: coming here undid the days they
 * came from. He took Space-Time years ago and never knew it could travel; now he has watched someone do it. He laughs, and
 * folds away.
 * <p>
 * Its beats, where each of them stands, how much of the visitor is here at each tick and the film's six shots, shared by
 * the server ({@link WayBackButterfly}) and the film (client/effects/intro/ButterflyFilm). It plays on one stage, the road
 * in front of Primatech Paper where the fight's last phase is, with the avenue and the held blast behind the visitor.
 * Ticks count from the scene's start.
 */
public final class ButterflyGeometry {
    /** The visitor folds in, and shouts. */
    public static final int APPEAR = 44, SHOUT = APPEAR + 2;
    /** They come one step at him, and the fading takes them. */
    public static final int STEP = APPEAR + 14, FADE = APPEAR + 28;
    /** They look at their own hands going, and then reach for him once more. */
    public static final int HANDS = FADE + 8, AGAIN = FADE + 74;
    /** He sees how it is done: his brass assembles round them, he gets up, and says so. */
    public static final int SEES = 128, RISE = SEES + 6, SAYS = SEES + 18;
    /** He laughs, and tells them what they have done. */
    public static final int LAUGHS = 208;
    /** The last of them goes; he turns to everyone else, and folds away. */
    public static final int GONE = 278, TURNS = GONE + 6, FOLD = GONE + 22;
    /** The film ends, and Sylar's theft begins (WayBackTheft). */
    public static final int END = FOLD + 38;
    /**
     * Where each shot starts: low on him on one knee; past his shoulder at the visitor; close on them as they go; past
     * them at him as he gets up; close on his laugh; wide on the road.
     */
    public static final int[] SHOTS = {0, APPEAR - 5, HANDS, SEES, LAUGHS - 4, GONE - 14};

    /**
     * When the visitor is not here at all: they drop out of reality for longer each time (a tick and a length each).
     * They are gone for good at {@link #GONE}.
     */
    static final int[][] OUT = {{FADE + 2, 3}, {FADE + 15, 4}, {FADE + 31, 6}, {FADE + 47, 6}, {FADE + 68, 8}, {FADE + 94, 10},
            {FADE + 122, 12}, {FADE + 152, 14}, {FADE + 184, 12}};

    private ButterflyGeometry() {}

    /** The tick each of those begins on (the film sounds them). */
    public static int[] outs() { return java.util.Arrays.stream(OUT).mapToInt(out -> out[0]).toArray(); }

    /** Where Sylar kneels: the road in front of Primatech Paper, facing north up the avenue. */
    public static Vec3 sylar() { return FrozenCityGeometry.anchor(3).add(0, 0, 1.2); }

    /** Where the visitor folds in: between him and everyone. */
    public static Vec3 folds() { return sylar().add(0.35, 0, -4.1); }

    /** Where their one step brings them. */
    public static Vec3 reaches() { return sylar().add(0.3, 0, -3.3); }

    /** Where the visitor is at {@code t}. */
    public static Vec3 visitor(float t) { return lerp(folds(), reaches(), ease((t - STEP) / (FADE - STEP))); }

    /** Where traveller {@code i} of {@code n} stands: a loose half ring up the road, off the middle so the visitor hides nobody. */
    public static Vec3 watching(int i, int n) {
        double angle = Math.toRadians(-20 + (i - (n - 1) / 2.0) * 24), r = 7.2 + (i % 2) * 0.7;
        return sylar().add(Math.sin(angle) * r, 0, -Math.cos(angle) * r);
    }

    /** How much of the visitor is here at {@code t}: 0 not at all, 1 as solid as anyone. */
    public static float presence(float t) {
        if (t < APPEAR || t >= GONE) return 0;
        float here = Mth.clamp((t - APPEAR) / 2, 0, 1);
        if (t < FADE) return here;
        // Each time back there is a little less of them, and it never holds quite still.
        here = Mth.lerp((t - FADE) / (GONE - FADE), 0.92F, 0.4F) * (1 - 0.14F * Math.abs(Mth.sin(t * 1.9F)));
        for (int[] out : OUT)
            here *= 1 - Mth.clamp((t - out[0] + 1.5F) / 1.5F, 0, 1) * (1 - Mth.clamp((t - out[0] - out[1]) / 2, 0, 1));
        return here * (1 - Mth.clamp((t - GONE + 6) / 6, 0, 1));
    }

    /** The shot at {@code t}: where the camera is and what it looks at, or null once the film is over. */
    public static Vec3[] camera(float t) {
        if (t < 0 || t >= END) return null;
        Vec3 s = sylar(), v = reaches();
        int shot = shot(t);
        float k = ease((t - SHOTS[shot]) / ((shot + 1 < SHOTS.length ? SHOTS[shot + 1] : END) - SHOTS[shot]));
        return switch (shot) {
            // Low in the road in front of him, creeping in: beaten, one knee down, Primatech Paper behind him.
            case 0 -> new Vec3[] {lerp(s.add(-1.5, 0.75, -3.3), s.add(-1.2, 0.7, -2.6), k), s.add(0, 0.95, 0)};
            // Behind his shoulder, up the avenue at the held blast: the visitor folds in against it, hand out.
            case 1 -> new Vec3[] {lerp(s.add(1.15, 1.35, 1.7), s.add(1.0, 1.4, 1.25), k), v.add(-0.1, 1.2, -0.4)};
            // Close on them from the front, a little to their right: their hands, their face, the road through them.
            case 2 -> new Vec3[] {lerp(v.add(-1.15, 1.55, 1.75), v.add(-0.75, 1.5, 1.6), k), v.add(0, 1.25, 0)};
            // Past them, at him getting up: he is seen through them.
            case 3 -> new Vec3[] {lerp(v.add(1.7, 1.85, -3.6), v.add(1.35, 1.75, -3.0), k), s.add(0.1, 1.2, 0)};
            // Close on him as he laughs, from under his eyes.
            case 4 -> new Vec3[] {lerp(s.add(-0.85, 1.3, -2.2), s.add(-0.6, 1.3, -1.75), k), s.add(0, 1.5, 0)};
            // Wide, from the road's west side: what is left of them, him, and everyone left standing there.
            default -> new Vec3[] {lerp(s.add(-7.6, 2.5, 0.6), s.add(-6.9, 2.2, 0.1), k), s.add(0.2, 1.0, -2.6)};
        };
    }

    /** Which shot is on at {@code t}. */
    public static int shot(float t) {
        int shot = 0;
        while (shot + 1 < SHOTS.length && t >= SHOTS[shot + 1]) shot++;
        return shot;
    }

    private static Vec3 lerp(Vec3 a, Vec3 b, float k) { return a.add(b.subtract(a).scale(k)); }

    private static float ease(float k) {
        k = Mth.clamp(k, 0, 1);
        return k * k * (3 - 2 * k);
    }
}
