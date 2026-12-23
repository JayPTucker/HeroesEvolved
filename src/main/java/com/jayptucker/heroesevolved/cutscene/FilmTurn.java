package com.jayptucker.heroesevolved.cutscene;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Which way somebody in a film is turned, from what they look at and which way they go ({@code client/effects/FilmBodies} turns
 * them): yaws in degrees, as the game has them. A body follows a head as the game's own does: a pose leans the way the body
 * faces, and the films' lenses were set with that.
 */
public final class FilmTurn {
    /** How far a head turns before the body has to come round with it. */
    public static final float NECK = 50;
    /** How far a head goes up or down. */
    public static final float NOD = 70;
    /** A step shorter than this in a tick (squared, blocks) is nobody walking. */
    private static final double WALKS = .0025;

    private FilmTurn() {}

    /** The yaw that looks along {@code way}. */
    public static float yaw(Vec3 way) { return (float) (Mth.atan2(-way.x, way.z) * Mth.RAD_TO_DEG); }
    /** The pitch that looks along {@code way}. */
    public static float pitch(Vec3 way) { return Mth.clamp((float) (-Mth.atan2(way.y, way.horizontalDistance()) * Mth.RAD_TO_DEG), -NOD, NOD); }

    public static boolean walks(Vec3 step) { return step.horizontalDistanceSqr() > WALKS; }

    /**
     * Where the body belongs under a head turned to {@code head}: on somebody walking {@code step}, the way they go (or backs
     * away from), as far as their neck lets it; on somebody standing, as {@code body} is now, until the head is further round
     * than that.
     */
    public static float body(float body, float head, Vec3 step) {
        if (!walks(step)) return head + Mth.clamp(Mth.wrapDegrees(body - head), -NECK, NECK);
        float off = Mth.wrapDegrees(yaw(step) - head);
        // (Going backwards, it is their back that goes first.)
        if (Math.abs(off) > 95) off = Mth.wrapDegrees(off + 180);
        return head + Mth.clamp(off, -NECK, NECK);
    }

    /** {@code from} a tick's worth of the way ({@code quick}, 0 to 1, and at most {@code most} degrees) round to {@code to}. */
    public static float round(float from, float to, float quick, float most) { return from + Mth.clamp(Mth.wrapDegrees(to - from) * quick, -most, most); }
}
