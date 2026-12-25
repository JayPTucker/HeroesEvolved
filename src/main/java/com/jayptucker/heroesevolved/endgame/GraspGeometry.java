package com.jayptucker.heroesevolved.endgame;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Sylar with all of them in his hand (docs/the-living-seal.md, "Everyone down"): how his death begins when nobody beat
 * him and everyone is out of lives instead ({@link Spent}). He has them on their knees round him at the island's heart; he
 * takes hold of every one of them from where he stands, and lifts them; and before he can do anything with them, the
 * Space-Time owner is gone out of his grip and in front of him ({@link LastCutGeometry#BLINK_OUT}), and he lets the others
 * fall. From there it is the last cut, beat for beat.
 *
 * <p>Read by the server ({@link Grasp}), the film ({@code client/hole/LastCutFilm}), his body
 * ({@code story/actor/GraspMotion}) and the drawing ({@code setpiece/GraspArt}). Its beats count from when he brings them
 * there ({@code u}); the last cut's own clock starts at {@link #GRASP} on it.</p>
 */
public final class GraspGeometry {
    private GraspGeometry() {}

    /** What this adds before the last cut's clock starts. */
    public static final int GRASP = 150;
    /** What he says to them; the lens goes along their faces. */
    public static final int SPEAKS = 14, FACES = 50;
    /** His hand goes back; it is flung out, and there is one shut on each of them; it goes up, and so do they, all the way by the last. */
    public static final int RAISES = 72, SHUT = 82, HOIST = 87, UP = 104;
    /** He asks which of them is first, and points; the lens is on the one who is about to answer him. */
    public static final int ASKS = 100, POINTS = 122, EYES = 134;
    /** How long they take to come down out of it. */
    public static final int FALLS = 7;
    /** Then they are on one knee again, and this long before they run to whoever the blade threw they start to get up. */
    public static final int GETS_UP = 20;

    /** One of them: who (an entity's id), and the ground he has them over. */
    public record Held(int who, Vec3 mark) {}

    /** When he lets go of them, on the last cut's own clock: the blade is in him; or, with nobody to run him through, he bursts. */
    public static int drops(boolean stabbed) { return stabbed ? LastCutGeometry.THRUST + 2 : LastCutGeometry.BLAST; }

    /** How far off the ground he holds {@code who}: no two the same. */
    public static double high(int who) { return 1.45 + .5 * Mth.positiveModulo(who * .618034, 1); }

    /** How far off the ground {@code who} is at {@code t} on the last cut's clock (below 0 through all of this), let go of at {@code drops}. */
    public static double up(int who, float t, int drops) {
        float u = t + GRASP;
        double k = Mth.clamp((u - HOIST) / (UP - HOIST), 0, 1), high = high(who), still = Mth.clamp((u - UP) / 12, 0, 1);
        if (k <= 0) return 0;
        // Snatched up, a little past where they will hang, and back down onto it; then only their own struggling moves them.
        double at = high * (1 - Math.pow(1 - k, 3)) + .2 * Math.sin(Math.PI * k) * k + .05 * still * Math.sin(u * .17 + who);
        float x = t - drops;
        if (x <= 0) return at;
        double fell = Math.min(1, x / FALLS);
        return Math.max(0, at * (1 - fell * fell));
    }

    /** Where {@code held}'s feet are at {@code t}. */
    public static Vec3 at(Held held, float t, int drops) { return held.mark.add(0, up(held.who, t, drops), 0); }

    /** Rows of them before him, off to the side Peter and Claire are on: out from him, and from and to which angle off his front. */
    private static final double[][] ROWS = {{5.4, 33, 72}, {7.3, 29, 70}, {12, 24, 66}, {14, 22, 64}};
    private static final double APART = 1.7;

    /** The {@code slot}th mark, the nearest first: an arc on their knees before him, clear of the way the one who runs him through is thrown. */
    public static Vec3 mark(int slot, Vec3 sylar, Vec3 facing, Vec3 to) {
        int row = 0;
        while (row < ROWS.length - 1 && slot >= in(row)) slot -= in(row++);
        double radius = ROWS[row][0] + (slot / in(row)) * 2, angle = Math.toRadians(ROWS[row][1]) + (slot % in(row)) * APART / radius;
        return sylar.add(facing.scale(Math.cos(angle) * radius)).add(to.scale(Math.sin(angle) * radius));
    }
    private static int in(int row) { return (int) (Math.toRadians(ROWS[row][2] - ROWS[row][1]) * ROWS[row][0] / APART) + 1; }

    /** The way he faces while he has them: the middle of them all; {@code facing} (whoever runs him through) with none. */
    public static Vec3 toward(java.util.List<Held> held, Vec3 sylar, Vec3 facing) {
        Vec3 sum = Vec3.ZERO;
        for (Held h : held) sum = sum.add(LastCutGeometry.facing(sylar, h.mark, facing));
        return LastCutGeometry.facing(Vec3.ZERO, sum, facing);
    }

    /** How far he has turned from them all to whoever is suddenly in front of him, 0 to 1: too late. */
    public static float turned(float t) {
        float k = Mth.clamp((t - LastCutGeometry.BLINK_OUT - 1) / (LastCutGeometry.THRUST - 1 - LastCutGeometry.BLINK_OUT), 0, 1);
        return k * k * (3 - 2 * k);
    }
}
