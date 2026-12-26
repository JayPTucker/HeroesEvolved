package com.jayptucker.heroesevolved.guynorman;

import java.util.Arrays;

/**
 * How Guynorman holds himself: where his hand and feet are, in his own pixels (x to his left, y up, z the way he faces, sixteen to a
 * block), how his back, neck and scarf are turned, and what shows on him. {@link GuyRig} works out every joint between. Every number of
 * it is a channel in one row, so one pose turns into another by moving each channel, and a key of {@link GuyKeys} only names what it
 * changes.
 */
public final class GuyPose {
    static final int SIZE = 0, LIFT = 1, SIDE = 2, FORWARD = 3, TWIST = 4, ROLL = 5, WAIST = 6, CHEST = 9, HEAD = 12, ARM_L = 15, HAND_L = 18,
        FOOT_L = 21, FOOT_R = 24, HEEL_L = 27, HEEL_R = 28, HAND = 29, GRIP = 32, CURL = 35, POLE = 36, FACE = 39, SPLIT = 42, GLOW = 43, HURT = 44, STILL = 45,
        SCARF = 46, LIT = 48, CHANNELS = LIT + GuyBlade.values().length;

    final double[] is;

    private GuyPose(double[] is) {
        this.is = is;
    }

    /** Standing, the arm on its knuckles in front of him. */
    public static GuyPose rest() {
        return new GuyPose(new double[CHANNELS]).size(1).waist(.32, 0, 0).chest(.42, 0, 0).head(-.62, -.12, .16).armL(-1.05, -.05, .1).handL(-1, 0, -.62)
            .footL(9, 0, -5).footR(-10, 0, 7).hand(-34, 23, 34).pole(-.75, .55, -.5).face(-.15, .25, 1).glow(1);
    }

    public GuyPose copy() {
        return new GuyPose(is.clone());
    }

    /** Between a and b, k of the way. */
    public static GuyPose mix(GuyPose a, GuyPose b, double k) {
        double[] is = new double[CHANNELS];
        Arrays.setAll(is, i -> a.is[i] + (b.is[i] - a.is[i]) * k);
        return new GuyPose(is);
    }

    private GuyPose set(int from, double... values) {
        System.arraycopy(values, 0, is, from, values.length);
        return this;
    }

    /** The arm: how big it is. {@link GuyGeometry#size}. */
    public GuyPose size(double size) {
        return set(SIZE, size);
    }

    /** All of him, up, in pixels. */
    public GuyPose lift(double up) {
        return set(LIFT, up);
    }

    public GuyPose side(double left) {
        return set(SIDE, left);
    }

    public GuyPose forward(double on) {
        return set(FORWARD, on);
    }

    /** All of him, turned to his left. */
    public GuyPose twist(double turn) {
        return set(TWIST, turn);
    }

    public GuyPose roll(double roll) {
        return set(ROLL, roll);
    }

    public GuyPose waist(double x, double y, double z) {
        return set(WAIST, x, y, z);
    }

    public GuyPose chest(double x, double y, double z) {
        return set(CHEST, x, y, z);
    }

    public GuyPose head(double x, double y, double z) {
        return set(HEAD, x, y, z);
    }

    /** The arm he was born with, from the shoulder. */
    public GuyPose armL(double x, double y, double z) {
        return set(ARM_L, x, y, z);
    }

    /** That arm from the elbow down. */
    public GuyPose handL(double x, double y, double z) {
        return set(HAND_L, x, y, z);
    }

    /** Where his left foot stands. */
    public GuyPose footL(double x, double y, double z) {
        return set(FOOT_L, x, y, z);
    }

    public GuyPose footR(double x, double y, double z) {
        return set(FOOT_R, x, y, z);
    }

    public GuyPose heels(double left, double right) {
        return set(HEEL_L, left, right);
    }

    /** Where the wrist of the arm is. */
    public GuyPose hand(double x, double y, double z) {
        return set(HAND, x, y, z);
    }

    public GuyPose hand(net.minecraft.world.phys.Vec3 own) {
        return hand(own.x, own.y, own.z);
    }

    public net.minecraft.world.phys.Vec3 hand() {
        return new net.minecraft.world.phys.Vec3(is[HAND], is[HAND + 1], is[HAND + 2]);
    }

    /** How the hand is turned on the wrist. */
    public GuyPose grip(double x, double y, double z) {
        return set(GRIP, x, y, z);
    }

    /** 1 is a fist. */
    public GuyPose curl(double curl) {
        return set(CURL, curl);
    }

    /** Which way the elbow points. */
    public GuyPose pole(double x, double y, double z) {
        return set(POLE, x, y, z);
    }

    /** Which way the blades' side of the forearm looks. */
    public GuyPose face(double x, double y, double z) {
        return set(FACE, x, y, z);
    }

    /** The forearm, come apart. */
    public GuyPose split(double split) {
        return set(SPLIT, split);
    }

    /** How bright the light in the arm is: 0 is dead. */
    public GuyPose glow(double glow) {
        return set(GLOW, glow);
    }

    public GuyPose hurt(double hurt) {
        return set(HURT, hurt);
    }

    /** All of him in stopped time. */
    public GuyPose still(double still) {
        return set(STILL, still);
    }

    public GuyPose scarf(double x, double z) {
        return set(SCARF, x, z);
    }

    public GuyPose lit(GuyBlade blade, double lit) {
        return set(LIT + blade.ordinal(), lit);
    }

    public GuyPose add(int channel, double more) {
        is[channel] += more;
        return this;
    }

    public double size() {
        return is[SIZE];
    }

    public double twist() {
        return is[TWIST];
    }

    public double split() {
        return is[SPLIT];
    }

    public double glow() {
        return is[GLOW];
    }

    public double hurt() {
        return is[HURT];
    }

    public double still() {
        return is[STILL];
    }

    public double lit(GuyBlade blade) {
        return is[LIT + blade.ordinal()];
    }
}
