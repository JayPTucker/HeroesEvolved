package com.jayptucker.heroesevolved.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

/**
 * One first-person hand as six numbers, in {@code tools/first-person-aim.py}'s terms: spread, height, depth, pitch, yaw
 * and roll, all for the hand on its own side. The named spots are the animation skill's proven ones (references/shapes.md);
 * a gesture is a hand moving between two of them ({@link #to}).
 */
record FirstHand(float spread, float height, float depth, float pitch, float yaw, float roll) {
    /** A palm or fist out ahead, just off the crosshair. */
    static final FirstHand AHEAD = new FirstHand(.3F, -.38F, -.52F, -91, 9, -65);
    /** The same, drawn back and kicked up by its own shot. */
    static final FirstHand KICKED = new FirstHand(.31F, -.29F, -.32F, -67, 9, -65);
    /** Levelled beside the hip. */
    static final FirstHand HIP = new FirstHand(.44F, -.56F, -.3F, -84, 4, -40);
    /** Low at the edge, waiting. */
    static final FirstHand LOW = new FirstHand(.6F, -.64F, -.4F, -50, -25, 0);
    /** Out of the view under its bottom edge. */
    static final FirstHand GONE = new FirstHand(.6F, -1.05F, -.4F, -62, 0, 0);
    /** Up past the top corner. */
    static final FirstHand UP = new FirstHand(.8F, .02F, -.4F, -165, 0, 0);
    /** Raised overhead and still seen: the forearm goes up the side of the view, the hand near its top. */
    static final FirstHand RAISED = new FirstHand(.5F, -.3F, -.38F, -38, -4, 0);
    /** Flung wide out of the view. */
    static final FirstHand WIDE = new FirstHand(.84F, -.66F, -.4F, -35, -42, 0);
    /** Both palms up in front, a little apart. */
    static final FirstHand OPEN = new FirstHand(.46F, -.32F, -.46F, -99, -12, 22);
    /** Drawn in to the chest. */
    static final FirstHand CHEST = new FirstHand(.3F, -.52F, -.3F, -80, 32, -30);

    FirstHand to(FirstHand b, float k) {
        return new FirstHand(mix(spread, b.spread, k), mix(height, b.height, k), mix(depth, b.depth, k),
                mix(pitch, b.pitch, k), mix(yaw, b.yaw, k), mix(roll, b.roll, k));
    }
    FirstHand by(double out, double up, double back) {
        return new FirstHand(spread + (float) out, height + (float) up, depth + (float) back, pitch, yaw, roll);
    }
    FirstHand turned(double pitch, double yaw) {
        return new FirstHand(spread, height, depth, this.pitch + (float) pitch, this.yaw + (float) yaw, roll);
    }

    void apply(PoseStack stack, float side) {
        stack.translate(side * spread, height, depth);
        stack.mulPose(Axis.YP.rotationDegrees(side * yaw));
        stack.mulPose(Axis.XP.rotationDegrees(pitch));
        if (roll != 0) stack.mulPose(Axis.ZP.rotationDegrees(side * roll));
    }

    private static float mix(float a, float b, float k) { return a + (b - a) * k; }
}
