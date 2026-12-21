package com.jayptucker.heroesevolved.sunborn;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Sunborn's shared numbers. Light is gathered, then given: each move's lens forms and brightens to a tick named here, and
 * that is the tick the server gives the light. The art ({@code client/effects/setpiece/SunbornArt}) reads the same ones.
 */
public final class SunbornGeometry {
    private SunbornGeometry() {}

    // Sunshot: drawn from the hip, a heavy one gathered through a lens, a careful one aimed.
    public static final int DRAW = 2, HEAVY_FULL = 24, AIM_FULL = 18, AIR_HANG = 12;
    public static final double SHOT_SPEED = 4.5, SHOT_RANGE = 40, LONG_RANGE = 80;
    /** The ticks of a held Six-Gun's six shots, each sooner than the last. */
    public static final int[] SIX = {2, 9, 15, 20, 24, 27};
    public static final int SIX_RELOAD = 24;
    // Burning Glass.
    public static final int GLASS_FORMS = 4, CUT_TICKS = 6, WIDEST = 60;
    public static final double GLASS_RANGE = 22, SCYTHE_REACH = 8.5;
    // Flash.
    public static final int FLASH_AT = 4, FLASH_FULL = 28, FLARE_TICKS = 1200;
    public static final double FLASH_REACH = 9, FLASH_MOST = 18;
    // Sunspot: the ring tightens, the column comes down.
    public static final int FOCUS = 18, LANCE_FOCUS = 30, COLUMN_TICKS = 12;
    public static final double SPOT = 2.6, LANCE = 4.6, SPOT_RANGE = 28;
    // Prism.
    public static final int PRISM_FORMS = 4, PRISM_TICKS = 200, PRISM_SET = 600;
    public static final double PRISM_RADIUS = 1.1;
    // The tree.
    public static final int SEAR_CLOSES = 50, DOGS_TICKS = 200, SHIELD_TICKS = 100, LAMP_TICKS = 3600, POOL_TICKS = 160, DAWN_TICKS = 300, PROMINENCE_FLIGHT = 14;
    public static final double LAMP_RADIUS = 14, DAWN_RADIUS = 7, STEP_REACH = 6, LIGHT_STEP = 12;
    // The signatures and the Supers.
    public static final int DRINK_MOST = 100, BURST_CLOSES = 40, SPEAR_CLOSES = 40, SPEAR_SWEEPS = 90, AUREOLE_TICKS = 240, DAY_TICKS = 400;
    public static final double DRINK_RADIUS = 14, BURST_REACH = 32, SPEAR_RADIUS = 3.6, SPEAR_LENGTH = 24, AUREOLE = 7, DAY_RADIUS = 40;

    public static int shotTicks(Vec3 from, Vec3 to) { return Math.max(1, (int) Math.ceil(from.distanceTo(to) / SHOT_SPEED)); }

    /** The held beam's half width after {@code held} ticks. */
    public static double beam(int held) { return Mth.lerp(Math.clamp(held / (double) WIDEST, 0, 1), .22, .5); }

    /** How wide the focal ring still is ({@code k} 0 to 1 of the way closed), easing onto its point. */
    public static double ring(double radius, double k) {
        k = Math.clamp(k, 0, 1);
        return radius * (1 - k * k * (3 - 2 * k)) * 1.6 + radius * .12;
    }

    public static double flash(int held) { return Mth.lerp(Math.clamp(held / (double) FLASH_FULL, 0, 1), FLASH_REACH, FLASH_MOST); }

    /** The arch a Prominence travels: up from the hand in a loop and down on the foe. */
    public static Vec3 arch(Vec3 from, Vec3 to, double k) {
        double high = 3 + from.distanceTo(to) * .32;
        return from.lerp(to, k).add(0, 4 * high * k * (1 - k), 0);
    }
}
