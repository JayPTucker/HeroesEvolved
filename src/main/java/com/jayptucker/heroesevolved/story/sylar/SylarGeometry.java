package com.jayptucker.heroesevolved.story.sylar;

import com.jayptucker.heroesevolved.styles.Piece;

/**
 * The numbers his moves share between the server and the drawing ({@code client/effects/setpiece/SylarArt}): reaches, speeds
 * and the clock his sweeps are measured on. Angles are a clock's: twelve toward -z (north), the hours clockwise seen from
 * above, so three o'clock is +x. Where he fights and how far each move goes is {@link FrozenCityGeometry}'s.
 */
public final class SylarGeometry {
    /** How far his widest drawings reach: the light's rays, a phase's ring. */
    public static final double FLOOR_R = 21;

    /** The x and z offset from the middle of a point at clock angle {@code g} and radius {@code r}. */
    public static double dx(double g, double r) { return Math.sin(g) * r; }
    public static double dz(double g, double r) { return -Math.cos(g) * r; }

    /** The clock angle of an offset from the middle (0 to 2 pi). */
    public static double angleOf(double dx, double dz) {
        double g = Math.atan2(dx, -dz);
        return g < 0 ? g + 2 * Math.PI : g;
    }

    /** Reel In: someone this far above the ground is over his ring of sound; how many ticks the pull takes. */
    public static final double REEL_HEIGHT = 3;
    public static final int REEL_PULL = 6;
    /** Half the width of Arc Lattice's line, and of Fault Line's crack. */
    public static final double LATTICE_REACH = 1.5, FAULT_REACH = 1.5;
    /** The Second Hand: a sheet of fire from this far out, this thick, turning for this long. Jump it or outrun it. */
    public static final double HAND_INNER = 4, HAND_REACH = 0.9;
    public static final int HAND_TICKS = Piece.SYLAR_HAND.ticks;
    /** Feet this far over the floor clear a low wave (a jump does). */
    public static final double JUMP_CLEAR = 0.6;
    /** Resonance: a ring of sound rolling out from his feet. */
    public static final double RING_START = 2, RING_SPEED = 0.45;
    /** Blur: three dashes, each this long in ticks, hitting everyone this close to its line. */
    public static final double BLUR_REACH = 1.3;
    public static final int BLUR_LEG = 4, BLUR_LEGS = 3;

    /** The Second Hand's angle {@code age} ticks into its turn of {@code sweep}, from {@code start}. */
    public static double handAngle(double start, double age, double sweep) {
        return start + sweep * Math.min(1, Math.max(0, age / HAND_TICKS));
    }

    /** Resonance's radius {@code age} ticks after it leaves his feet. */
    public static double ringRadius(double age) { return RING_START + RING_SPEED * age; }

    private SylarGeometry() {}
}
