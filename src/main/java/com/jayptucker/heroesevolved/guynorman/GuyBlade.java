package com.jayptucker.heroesevolved.guynorman;

import org.joml.Matrix3d;

/**
 * The five big blades in his arm (docs/guynorman.md). Each holds something Sylar stole, and lights in its own colour before he uses it.
 * Lengths and places are in the arm's own pixels, sixteen to a block, at the size it is in the second part.
 */
public enum GuyBlade {
    /** Space-Time: what he breaks, he breaks twice. */
    TIME(0xB072FF, 32, 7, -9, -13, -3, -0.1, 0.3, 0.95),
    /** Cryokinesis: the stairs freeze. */
    COLD(0xD8FBFF, 26, 6, -11, -23, 1, 0.15, -0.2, 1.3),
    /** Electrokinesis: blades in the ground. */
    VOLT(0x7FD4FF, 23, 5, -1, -8, 7, 0.95, 0.1, 0.12),
    /** Telekinesis: the yard over your head, and the masts' light. */
    LIFT(0xFFB347, 19, 5, 1, -20, 8, 1.25, -0.1, -0.12),
    /** Regeneration: it heals bigger. */
    HEAL(0xFF5A6E, 27, 6, -8, -2, -6, -0.55, 0.1, 0.55);

    /** The tip stands this much further out than the blade's own length. */
    public static final double TIP = 1.2;

    public final int color;
    public final double length, width;
    final double x, y, z;
    final Matrix3d turn;

    GuyBlade(int color, double length, double width, double x, double y, double z, double turnX, double turnY, double turnZ) {
        this.color = color;
        this.length = length;
        this.width = width;
        this.x = x;
        this.y = y;
        this.z = z;
        turn = GuyRig.turned(turnX, turnY, turnZ);
    }

    /** Its bit in a mask of blades. */
    public int bit() {
        return 1 << ordinal();
    }

    public boolean in(int mask) {
        return (mask & bit()) != 0;
    }

    public float red() {
        return (color >> 16 & 255) / 255F;
    }

    public float green() {
        return (color >> 8 & 255) / 255F;
    }

    public float blue() {
        return (color & 255) / 255F;
    }
}
