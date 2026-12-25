package com.jayptucker.heroesevolved.newworld;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.newworld.ThroneGeometry.*;

/**
 * The second scene in the First's throne room (docs/volume-two-chapter-one.md, "Endborn at night"; the user, December 25, 2026:
 * "Find out that they have powers and awaken them. The endborn are very wise"): the first time a new power wakes in anybody, the
 * Endborn feel it, and the First has them go that same night. Its beats, where everyone in it stands, and the lens, in
 * the same hall as {@link ThroneGeometry}'s and in the ship's cells. The server's clock ({@code nights/Felt}), the film
 * ({@code client/newworld/FeltFilm}) and the bodies in it ({@code entity/client/EndbornModel}) all read it.
 */
public final class FeltGeometry {
    private FeltGeometry() {}

    // ------------------------------------------------------------------ the beats, in ticks from the film's first black

    /** Before it their own eyes go dark, wherever they stand, and after it they come back: how long each takes. */
    public static final int CLOSES = 12, OPENS = 16;
    /** Black while the hall is put up; then up from it over {@link #IN}: nobody in there moves, and the First might be asleep. */
    public static final int BLACK = 14, IN = 14;
    /** Every head in the hall comes round at once, to where it came from. All but one. */
    public static final int FEELS = 62;
    /** Cut: beside the First, which hasn't looked up. It says the first of it to nobody, looks up, and says the rest to the lens. Then black, at once. */
    public static final int SHOT_B = 88, SAYS = 100, LOOKS = 128, KNOWS = 136, CUT = 180;
    public static final int END = 188;
    /** All of it, as the server waits for it. */
    public static final int LENGTH = CLOSES + END;

    /** What the First says (the user's words), in two breaths. */
    public static final String LATE = "Too late.", KNOWS_LINE = "One of them knows.";

    // ------------------------------------------------------------------ who is where

    /** Those who stand along the way: {x, z}, facing across it. The first {@link ThroneGeometry#HAULERS} are Haulers. */
    public static final double[][] STAND = {{62.4, 7.9}, {62.4, 15.1}, {54.4, 8.5}, {54.4, 14.5}, {58.6, 8.5}, {58.6, 14.5}};
    /** How far round a neck goes ({@code entity/client/EndbornModel}). */
    private static final float ROUND = 70;

    /** Which way whoever stands at {@code i} faces. */
    public static float faces(int i) { return STAND[i][1] < MIDDLE ? 0 : 180; }
    /** How far {@code i}'s head is turned from that at {@code t}: across the hall, and then at the lens. */
    public static float turned(int i, int t) {
        if (t < FEELS) return 0;
        double[] eye = lens(Math.min(t, SHOT_B - 1));
        return Mth.clamp(Mth.wrapDegrees(yaw(eye[0] - STAND[i][0], eye[2] - STAND[i][1]) - faces(i)), -ROUND, ROUND);
    }
    /** How far the First's head is turned from the way down the hall at {@code t}, and how far down it looks. */
    public static float[] looks(int t) {
        if (t < LOOKS) return new float[] {0, t < SAYS ? 30 : 24};
        double[] eye = lens(Math.max(t, SHOT_B));
        double x = eye[0] - KING.x + .1, y = eye[1] - KING.y - 2.35, z = eye[2] - KING.z;
        return new float[] {Mth.wrapDegrees(yaw(x, z) - 90), (float) -Math.toDegrees(Math.atan2(y, Math.hypot(x, z)))};
    }
    private static float yaw(double x, double z) { return (float) (Mth.atan2(-x, z) * Mth.RAD_TO_DEG); }

    // ------------------------------------------------------------------ the lens

    /** Where it is, what it looks at and how wide, at {@code t}: {x, y, z, x, y, z, degrees}. */
    public static double[] lens(float t) {
        if (t < SHOT_B) {
            // Just inside the doors, square down the middle of it all and hardly moving; and where it is when they turn, it stops.
            float in = ease(t, BLACK - 20, FEELS);
            double jolt = t < FEELS ? 0 : .035 * Math.sin((t - FEELS) * 2.4) * Math.exp(-(t - FEELS) / 3.5);
            return new double[] {48.2 + .8 * in, 10.75 + jolt, MIDDLE, 69, 11.9 + jolt, MIDDLE, 50 - 2.5 * in};
        }
        // Beside its seat, a little under its eyes, and nearer all the while.
        float in = ease(t, SHOT_B - 24, CUT + 30);
        return new double[] {66.7 + .75 * in, 12.75 + .15 * in, 14.35 - .55 * in, 69.45, 13.25, 11.55, 42 - 6 * in};
    }
}
