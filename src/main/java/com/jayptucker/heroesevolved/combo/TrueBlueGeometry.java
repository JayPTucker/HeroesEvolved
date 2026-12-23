package com.jayptucker.heroesevolved.combo;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * True Blue's numbers, read by the server ({@link TrueBlue}), the bodies ({@link TrueBlueMotion}) and the drawing
 * ({@code client/effects/setpiece/TrueBlueArt}): when each thing happens, where the two stand and their hands meet, how
 * wide the beam is and how strong. What it burns is exactly what is drawn.
 */
public final class TrueBlueGeometry {
    private TrueBlueGeometry() {}

    // ---- when, in ticks from the second press
    /** Side by side with their hands together; the colours start down their arms; the two run together and turn blue. */
    public static final int JOIN = 12, RUNS = 10, BLUE = 32;
    /** It goes off; it is spent (unless one of them lets go sooner); they stand apart again, this long after that. */
    public static final int FIRE = 50, SPENT = FIRE + 64, PARTS = 14;
    /** How often it burns whoever stands in it. */
    public static final int BEAT = 4;

    // ---- where
    /** How near the two have to be for one to take the other's hand. */
    public static final double NEAR = 3.5;
    /** Each stands this far to the side of the middle; their hands meet this far ahead of it and this high over their feet. */
    public static final double ASIDE = .6, AHEAD = .62, HIGH = 1.3;
    /** How far it reaches. */
    public static final double RANGE = 48;
    /** Its full half width, and how far from the hands it takes to get there. */
    public static final double WIDE = 1.5, OPENS = 5;

    // ---- how it is aimed
    /** Degrees a tick the pair turn with the Aurora's look before it fires, and the beam does once it has. */
    public static final float TURN = 7, SWING = 1.8F;
    /** How far to either side of the way they stand the beam can swing, and how far up and down. */
    public static final float CONE = 50, UP = 75, DOWN = 40;

    public static Vec3 way(float yaw, float pitch) { return Vec3.directionFromRotation(pitch, yaw); }

    /** To the right of someone facing {@code yaw}. */
    public static Vec3 right(float yaw) { Vec3 f = way(yaw, 0); return new Vec3(-f.z, 0, f.x); }

    /** Where one of the two stands: {@code side} 1 on the right of the middle, -1 on the left. */
    public static Vec3 spot(Vec3 middle, float yaw, int side) { return middle.add(right(yaw).scale(side * ASIDE)); }

    public static Vec3 hands(Vec3 middle, float yaw) { return middle.add(way(yaw, 0).scale(AHEAD)).add(0, HIGH, 0); }

    /** Its half width {@code d} blocks out from the hands. */
    public static double wide(double d) { return Mth.lerp(Mth.clamp(d / OPENS, 0, 1), .35, WIDE); }

    /** How far the colours have come down their arms, how blue they are where they meet. */
    public static float runs(float t) { return Mth.clamp((t - RUNS) / 14, 0, 1); }
    public static float blue(float t) { float k = Mth.clamp((t - BLUE + 6) / 16, 0, 1); return k * k * (3 - 2 * k); }

    /** How strong it is at {@code t}, when it is spent at {@code spent}: at once, a long steady push, then it thins and is gone. */
    public static float power(float t, float spent) {
        if (t < FIRE || t >= spent + 8) return 0;
        return Mth.clamp((t - FIRE) / 2, 0, 1) * (1 - Mth.clamp((t - spent) / 8, 0, 1)) * (.94F + .06F * Mth.sin(t * 1.9F));
    }

    /** Turns {@code from} toward {@code to}, no more than {@code most} degrees. */
    public static float toward(float from, float to, float most) { return from + Mth.clamp(Mth.wrapDegrees(to - from), -most, most); }
}
