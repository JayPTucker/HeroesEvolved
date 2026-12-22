package com.jayptucker.heroesevolved.endgame.hole;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Adrift: what everyone the black hole took sees in their own eyes once the End is gone (the user, December 21, 2026). They
 * float in space; they look over to the sun, and the beam of every power he held tears past their shoulder from where the
 * hole was and strikes it, and the sun erupts toward an Earth; and before they can do anything a rift bursts open behind
 * them with a blinding light and drags them in backward. It ends in white, and they open their eyes falling
 * ({@code newworld/NewWorldGeometry.EYES}). It is also how anyone else sees the sun struck ({@code flare/SolarFlare}: the
 * console's countdown and replay); it replaced a film that watched the same from outside.
 * <p>
 * Its clock, where they float and look, the sun and the rift, on a stage of its own drawn round the eye
 * ({@code client/hole/DriftFilm}, {@code client/effects/setpiece/DriftArt} and {@code DriftSunArt}). The server counts its
 * length ({@link HoleGeometry#CROSS_AFTER}) and keeps whoever watches it safe.
 */
public final class DriftGeometry {
    private DriftGeometry() {}

    /** Up out of the black over this long. */
    public static final int FADE = 18;
    /** They look over to the sun, from here to here. */
    public static final int TURN = 50, TURNED = 88;
    /** The beam passes them, its head strikes the sun, and the last of it goes by. */
    public static final int PASS = 110, HIT = 140, LAST = PASS + 26;
    /** Space cracks behind them (three blows, one on another: they only hear it), and bursts open. */
    public static final int CRACK = 164, CRACK_2 = 167, CRACK_3 = 169, OPEN = 172;
    /** It has hold of them from here; they are swung round to face it; and there is nothing but its light by the last. */
    public static final int PULL = 175, SWING = 183, SWUNG = 199, WHITE = 214;
    public static final int LENGTH = 222;
    /** Someone who logs in while it plays for everyone sees the rest only if at least this much is left. */
    public static final int LATE_MIN = 150;
    /** Sneak held this long skips it (the protection still runs to its end). */
    public static final int SKIP_HOLD = 20;

    /** The rift's middle, and half how wide and tall it stands: a long split, never a round hole. */
    public static final Vec3 RIFT = new Vec3(0, 0, 30);
    public static final float WIDE = 2.6F, HIGH = 11.5F;

    /** The sun: which way it lies (nearly opposite the rift), how far, and half how wide; and Earth, small, off to its right. */
    public static final float SUN_YAW = 163, SUN_PITCH = -5;
    public static final Vec3 SUN = way(SUN_YAW, SUN_PITCH), EARTH = way(SUN_YAW + 41, -4);
    public static final double SUN_FAR = 2400, EARTH_FAR = 2100;
    public static final float SUN_SIZE = 440, EARTH_SIZE = 66;
    /** Right and up as they look at it. */
    public static final Vec3 RIGHT = SUN.cross(new Vec3(0, 1, 0)).normalize(), UP = RIGHT.cross(SUN).normalize();

    /** The way someone at {@code yaw} and {@code pitch} looks. */
    private static Vec3 way(float yaw, float pitch) { return Vec3.directionFromRotation(pitch, yaw); }

    // ------------------------------------------------------------------
    // The beam
    // ------------------------------------------------------------------

    /** How far along its way the beam's head is, 0 as it passes them and 1 at the sun; its last of it follows as far behind as {@link #LAST}. */
    public static float beam(float t) {
        float k = (t - PASS) / (HIT - PASS);
        // As it looks from beside it: the same part of its way across their sight in every tick, though it is mostly far off.
        return k >= 1 ? 1 : k == 0 ? 0 : (float) (Math.sinh(k * AWAY) / Math.sinh(AWAY));
    }

    /** How far off the sun is on the scale the beam is drawn and timed by ({@link #NEAR} blocks: what is close to them). */
    public static final double NEAR = 9, AWAY = Math.log(2 * SUN_FAR / NEAR);

    public static float beamEnd(float t) { return beam(t - (LAST - PASS)); }

    /** How much of the beam is still arriving at the sun: how hard it burns there, 0 to 1. */
    public static float struck(float t) { return t < HIT ? 0 : t < HIT + LAST - PASS ? 1 : (float) Math.exp(-(t - HIT - LAST + PASS) / 18F); }

    // ------------------------------------------------------------------
    // The rift
    // ------------------------------------------------------------------

    /** How far the cracks have run, 0 to 1: three sudden steps. */
    public static float cracked(float t) {
        return .3F * snap(t - CRACK) + .32F * snap(t - CRACK_2) + .38F * snap(t - CRACK_3);
    }

    /** How far it stands open across: a gap at once, then wider and wider as they near it; and up and down: at once. */
    public static float open(float t) { return t < OPEN ? 0 : .55F * snap((t - OPEN) / 2) + .45F * pulled(t) + 2.4F * Mth.square(pulled(t)); }
    public static float tall(float t) { return t < OPEN ? 0 : Mth.lerp(snap(t - OPEN), .85F, 1); }

    /** How far it has pulled them in, 0 to 1. */
    public static float pulled(float t) { return Mth.clamp((t - PULL) / (LENGTH - PULL), 0, 1); }

    // ------------------------------------------------------------------
    // Their eyes
    // ------------------------------------------------------------------

    /** Where they are. */
    public static Vec3 eye(float t) {
        double in = Math.pow(pulled(t), 2.3) * (RIFT.z - 1.5);
        double still = 1 - pulled(t);
        return new Vec3((-1.1 + t * .008) * still, .35 * Math.sin(t * .035) * still, in);
    }

    /** Where they look: {yaw, pitch, roll} in degrees; turning over slowly, over to the sun, then swung round to the rift. */
    public static float[] look(float t) {
        float turn = smooth(TURN, TURNED, t), swing = smooth(SWING, SWUNG, t), pull = pulled(t);
        float yaw = Mth.lerp(turn, 62 - t * .28F, SUN_YAW + 3 + 2.5F * Mth.sin(t * .04F));
        float pitch = Mth.lerp(turn, -9 + 9 * Mth.sin(t * .031F), 1 + 1.5F * Mth.sin(t * .05F));
        float roll = Mth.lerp(turn, -17 + t * .2F + 5 * Mth.sin(t * .05F), 5 + 3 * Mth.sin(t * .045F));
        // The rift lies along yaw 0. Dragged off their guard, head thrown forward before it whips round.
        float jerk = smooth(PULL, PULL + 5, t) * (1 - swing);
        return new float[]{Mth.lerp(swing, yaw, 0), Mth.lerp(swing, pitch + 9 * jerk, 1.5F * Mth.sin(t * .06F)),
                Mth.lerp(swing, roll - 12 * jerk, 0) + 24 * Mth.sin(swing * Mth.PI) - 30 * pull * pull * swing};
    }

    /** Degrees from the top of what they see to the bottom: their own eyes, not a film's lens; stretched as they are dragged in. */
    public static float lens(float t) { return 70 + 18 * smooth(0, .7F, pulled(t)); }

    private static float snap(float x) { return x <= 0 ? 0 : 1 - (float) Math.exp(-x * 1.1F); }

    public static float smooth(float from, float to, float v) {
        float k = Mth.clamp((v - from) / (to - from), 0, 1);
        return k * k * (3 - 2 * k);
    }
}
