package com.jayptucker.heroesevolved.absorption;

import net.minecraft.util.Mth;

/**
 * Power Absorption's numbers, read by the server (which keeps the schedule) and by {@code AbsorbArt} (which draws it),
 * so a hand closes, a bead arrives and a thrown power lands on the tick the blow does. Bodies are found with
 * {@code MimicGeometry.heart} and {@code chest}, as the draw already does.
 */
public final class AbsorbGeometry {
    private AbsorbGeometry() {}

    // The draw (Absorb held on someone).

    /** How long the draw takes; Steady Hand's is shorter. */
    public static final int DRAW_TICKS = 60, STEADY_DRAW_TICKS = 40;
    /** Firm Hold: the draw breaks only this far out, and the one drawn is slowed this hard (amplifier). */
    public static final double FIRM_BREAK_REACH = 9;
    public static final int FIRM_SLOW = 3;

    // Heart Grip.

    /** How far Heart Grip reaches. */
    public static final double GRIP_RANGE = 16;
    /** The hand is drawn as a thin outline until {@code GRIP_SHAPED}, then closes; the blow lands at {@code GRIP_LAND}. */
    public static final int GRIP_SHAPED = 3, GRIP_LAND = 7, GRIP_TICKS = 18;
    /** How long its slow holds, and how long Lingering Grip quiets a power. */
    public static final int GRIP_SLOW_TICKS = 40, LINGER_QUIET_TICKS = 100;

    // Siphon.

    /** How far Siphon reaches (Deep Siphon's further), how long it runs (Iron Will's longer), and how often it bites. */
    public static final double SIPHON_RANGE = 10, DEEP_SIPHON_RANGE = 14;
    public static final int SIPHON_TICKS = 60, IRON_SIPHON_TICKS = 120, SIPHON_EVERY = 10;
    /** A bite leaves the foe here and reaches the heart this many ticks later, when it heals. */
    public static final int BEAD_TRAVEL = 8;

    // Unleash and Cast Off.

    /** How far Unleash reaches, and how far Ricochet leaps on. */
    public static final double UNLEASH_RANGE = 24, RICOCHET_REACH = 6;
    /** How fast a thrown power flies, in blocks a tick. */
    public static final double UNLEASH_SPEED = 2.6;
    /** Cast Off's reach, and the tick it lets go (its ring fills until then). */
    public static final double CAST_OFF_RADIUS = 5;
    public static final int CAST_OFF_LAND = 8, CAST_OFF_TICKS = 22;

    // Stolen Breath and Nullify.

    /** How far Stolen Breath reaches, how long its weakness holds, and when the breath reaches the heart. */
    public static final double BREATH_RADIUS = 8;
    public static final int BREATH_TICKS = 80, BREATH_ARRIVE = 12;
    /** How near Nullify's palm must be, and how long it quiets. */
    public static final double NULLIFY_RANGE = 5;
    public static final int NULLIFY_TICKS = 120, NULLIFY_LAND = 4;
    /** Dread's reach: foes this close strike you lighter while you hold a power. */
    public static final double DREAD_RADIUS = 6;

    /** The ticks a thrown power takes to fly {@code distance} blocks: the hit lands then, as the drawing arrives. */
    public static int unleashArrives(double distance) {
        return Math.max(2, Mth.ceil(distance / UNLEASH_SPEED));
    }

    /** How far along its flight a thrown power is, {@code age} ticks after it left the hand (0 to 1). */
    public static float flown(float age, int arrives) {
        return Mth.clamp(age / Math.max(1, arrives), 0, 1);
    }
}
