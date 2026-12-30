package com.jayptucker.heroesevolved.regeneration;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Every reach, place and tick of Regeneration, read by the server and {@code RegenArt} alike. */
public final class RegenGeometry {
    private RegenGeometry() {}

    // ---- Open, closing, grown
    /** What counts as a wound in one go, how long it's open, how long a growth stays (Callus: longer), and for how long it's fresh. */
    public static final float REAL = 3;
    public static final int CLOSES = 40, SHEDS = 200, CALLUS = 600, FRESH = 80;
    /** How many parts there's room for at Levels 1, 10 and 20. */
    public static int room(int level) { return level >= 20 ? 5 : level >= 10 ? 4 : 2; }
    /** What's left of a blow, by how many of that kind they've got. */
    public static float guard(int same) { return same <= 0 ? 1 : same == 1 ? 2 / 3F : same == 2 ? .5F : 1 / 3F; }

    // ---- Every Scar
    public static final int SCARS = 160, PINK = 80, GLOWS = 8;
    public static final float PINK_HURTS = 1.5F;

    // ---- The keys
    public static final int MEND_MOST = 80, MEND_EVERY = 10, SNAP_AGAIN = 30, BRACED_AGO = 40;
    public static final double SNAP_REACH = 16, SNAP_SPEED = 1.6;
    public static final double GIFT_REACH = 12, RAIN_WIDE = 5, RAIN_DEEP = 14, SLAP = 2.4, EYES = 5, RUNS_ON = 8, BESIDE = 4;
    public static final int GIFT_RUN = 6, LENT = 200, LENT_STRONG = 600, SLAP_TICKS = 24, FAST = 60, BLIND = 40;
    public static final double HIT_REACH = 4.5, RUN = 8, RUN_FAR = 20, RUN_SPEED = 1.15, RUN_WIDE = 1.3, PLANT = 2.6;
    public static final int HIT = 3, EACH = 6, PLANTED = 80, SPLINTER = 20;
    public static double slam(double fell) { return Math.min(7, 3 + fell / 4); }
    public static final double BOND_REACH = 16, BOND = 8, CATCH = 12, PAY_REACH = 12;
    public static final int BONDED = 200, SHOULDER = 80;
    public static final double LIFE_REACH = 12, ROUND = 8, ANKLE = 3;
    public static final int WARD = 1200, LEFT_ARM = 80, HUSK = 120, TURNED = 40, FEIGN = 80, AMBUSH = 60;

    // ---- The tree
    public static final double LET = 6.5, PALM = 5, JUMPS = 8, LIKENESS = 4, NEAR_FRIEND = 16, MARTYR = 8, THROW = 16, REVIVE = 5, THUMP = 5;
    public static final int MARTYR_AGAIN = 2400, MARTYR_DOWN = 60, SECOND_WIND = 40, AGAIN_IN_PVP = 6000, SHARED = 120, ARM_FLIES = 8, JUMPS_TICKS = 6, ARM_BACK = 8, PUSHES = 20;

    /** Where a hit lands on somebody for the drawing: their middle, a little nearer {@code from}. */
    public static Vec3 on(LivingEntity t, Vec3 from) {
        Vec3 mid = t.getBoundingBox().getCenter(), way = from.subtract(mid).multiply(1, 0, 1);
        return way.lengthSqr() < 1e-4 ? mid : mid.add(way.normalize().scale(t.getBbWidth() * .5));
    }
    /** A thrown thing's hop: how high it is, {@code k} of the way. */
    public static double hop(float k, double high) { return high * 4 * k * (1 - k); }
    public static Vec3 along(Vec3 a, Vec3 b, float k, double high) { return a.lerp(b, Mth.clamp(k, 0, 1)).add(0, hop(Mth.clamp(k, 0, 1), high), 0); }
}
