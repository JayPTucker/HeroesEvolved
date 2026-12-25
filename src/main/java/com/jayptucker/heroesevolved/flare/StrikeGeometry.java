package com.jayptucker.heroesevolved.flare;

import net.minecraft.util.Mth;

/**
 * The day the new world's sun is struck, in ticks from the bang (the user, December 24, 2026: "we hear a very loud explosion. Everyone
 * looks to the sky and sees the sun getting hit by that energy wave", and then "the earth shakes"). The hole put everyone down a
 * little before it happened, so until this the sun is whole. Read by the server that keeps when it was ({@link SunStrike}), by every
 * screen in the new world ({@code client/StrikeClient}, {@code render/StrikeSky}) and by the scene in the first town that it is part of
 * ({@code reborn/GirdersGeometry}).
 *
 * <p>It is the beam of the crossing's film seen from the ground ({@code client/effects/setpiece/DriftSunArt}): it comes over from
 * behind, so near overhead that it fills the sky, and narrows away to the sun. It is drawn as a straight line past the eye, one
 * height off at its nearest, so every length along it here is in heights.</p>
 */
public final class StrikeGeometry {
    /** It is in sight, coming over; it is in the sun; the last of it has gone in; and the sun looks as it will from now on. */
    public static final int OVER = 6, HIT = 56, SPENT = 92, SETTLED = 124;
    /** The ground shakes, and for how long. */
    public static final int QUAKE = 142, SHAKES = 52;
    /** There is nothing more of it to draw or hear. */
    public static final int LENGTH = QUAKE + SHAKES;

    /** How far behind the eye it is drawn from, and how far off the sun is taken to be. */
    public static final float BEHIND = -3, FAR = 48;

    private StrikeGeometry() {}

    private static float k(float t, float from, float to) { return Mth.clamp((t - from) / (to - from), 0, 1); }
    private static float soft(float x) { return x * x * (3 - 2 * x); }

    /** How far along it its front has got at {@code t}: over in a moment, and then a long way still to go. */
    public static float front(float t) { return BEHIND + (FAR - BEHIND) * (float) Math.pow(k(t, OVER, HIT), 2.3); }
    /** And its end: it goes on pouring in for a while after the front has struck. */
    public static float tail(float t) { return BEHIND + (FAR - BEHIND) * (float) Math.pow(k(t, HIT + 4, SPENT), 1.7); }
    /** Whether any of it is in the sky. */
    public static boolean flies(float t) { return t > OVER && t < SPENT; }

    /** How far the sun is torn open at {@code t}, 0 to 1. */
    public static float open(float t) { return t < HIT ? 0 : t >= SETTLED ? 1 : Math.min(1, 1.02F * (1 - (float) Math.exp(-(t - HIT) / 7))); }
    /** How far the cracks have run and its glow has turned to the flare's, 0 to 1. */
    public static float turned(float t) { return soft(k(t, HIT, SETTLED)); }
    /** How big the wave out of both its sides is, 1 for as big as it stays: thrown out past that, and drawn back to it. */
    public static float wave(float t) {
        if (t < HIT) return 0;
        float out = 1 - (float) Math.exp(-(t - HIT) / 9);
        return out * (1 + .9F * (float) Math.sin(Math.PI * k(t, HIT + 6, SETTLED)) * (1 - .4F * k(t, HIT, SETTLED)));
    }
    /** The blow's own light over the sun, 1 at once and gone in three seconds. */
    public static float flash(float t) { return t < HIT ? 0 : (float) Math.exp(-(t - HIT) / 13); }
    /** How much of the day's own light is left beside it: the sky goes dark round anything as bright as that. */
    public static float day(float t) { return 1 - .62F * soft(k(t, OVER, OVER + 22)) * (1 - soft(k(t, SPENT - 12, SETTLED + 14))); }

    /** How hard the ground shakes at {@code t}, 0 to 1. */
    public static float shakes(float t) { return t < QUAKE || t > LENGTH ? 0 : soft(k(t, QUAKE, QUAKE + 6)) * (1 - soft(k(t, QUAKE + 22, LENGTH))); }
}
