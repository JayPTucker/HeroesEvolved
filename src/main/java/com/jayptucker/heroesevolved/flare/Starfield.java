package com.jayptucker.heroesevolved.flare;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The stars someone adrift in space sees (client/effects/setpiece/DriftArt), one fixed sky: where each lies and how bright it is.
 * The film draws them round its lens.
 */
public final class Starfield {
    public static final int COUNT = 520;

    private Starfield() {}

    /** Star {@code i}'s direction from the lens, a unit vector. */
    public static Vec3 dir(int i) {
        float u = hash(701, i) * 2 - 1, a = hash(703, i) * Mth.TWO_PI, r = Mth.sqrt(1 - u * u);
        return new Vec3(r * Mth.cos(a), u, r * Mth.sin(a));
    }

    /** How bright it is, .25 to 1. */
    public static float bright(int i) { return .25F + .75F * hash(707, i) * hash(709, i); }

    /** The film's hash (Canvas.hash), here so the screen draws the same sky without the drawing classes. */
    public static float hash(int seed, int i) {
        int h = seed * 374761393 + i * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xFFFF) / 65535F;
    }
}
