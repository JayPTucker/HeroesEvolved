package com.jayptucker.heroesevolved.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.util.Mth;

/**
 * One first-person hand as six numbers, in {@code tools/first-person-aim.py}'s terms: spread, height, depth, pitch, yaw
 * and roll, all for the hand on its own side. The named spots are the animation skill's proven ones (references/shapes.md);
 * a gesture is a hand moving between two of them ({@link #to}).
 *
 * <p>Pitch and yaw alone say where the arm points; {@code roll} only turns the hand about the arm's own length, so it can
 * never swing the arm. Two things make an arm read as held out: it points ahead and a little inward, and its shoulder end
 * is below the view (pitch it up from a low, near shoulder; a level arm floats there as a loose block).
 */
record FirstHand(float spread, float height, float depth, float pitch, float yaw, float roll) {
    /** A palm or fist out ahead, just off the crosshair. */
    static final FirstHand AHEAD = new FirstHand(.37F, -.44F, -.44F, -79, 13, 0);
    /** The same, drawn back and kicked up by its own shot. */
    static final FirstHand KICKED = new FirstHand(.38F, -.43F, -.33F, -68, 13, 0);
    /** Both palms or fists out ahead and touching: a clap, a press, a grip with two hands. */
    static final FirstHand TOGETHER = new FirstHand(.33F, -.42F, -.46F, -79, 12, 0);
    /** Levelled beside the hip. */
    static final FirstHand HIP = new FirstHand(.46F, -.58F, -.3F, -78, 8, 0);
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
    static final FirstHand OPEN = new FirstHand(.47F, -.42F, -.42F, -81, 9, 0);
    /** Drawn in to the chest. */
    static final FirstHand CHEST = new FirstHand(.3F, -.52F, -.3F, -81, 3, 0);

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
        // About the arm's own length. About Z it would swing the whole arm sideways: every power's beams once lay across the view.
        if (roll != 0) stack.mulPose(Axis.YP.rotationDegrees(side * roll));
    }

    /**
     * The roll of a hand posed by yaw, then {@code pitch}, then roll. Turned about the hand's own Z, a roll leans an arm that
     * stands up in the view, but swings one that points ahead right across it (there it is a second yaw). So as much of it
     * as the arm stands up leans, and the rest turns the hand about the arm's length: no roll can aim an arm sideways.
     */
    static void roll(PoseStack stack, float roll, float pitch) {
        if (roll == 0) return;
        float up = Mth.cos(pitch * Mth.DEG_TO_RAD);
        stack.mulPose(Axis.ZP.rotationDegrees(roll * up * up));
        stack.mulPose(Axis.YP.rotationDegrees(roll * (1 - up * up)));
    }

    private static float mix(float a, float b, float k) { return a + (b - a) * k; }
}
