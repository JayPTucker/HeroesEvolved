package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;
import com.jayptucker.heroesevolved.sword.KatanaMotion;
import com.jayptucker.heroesevolved.sword.KatanaMotion.Eye;
import com.jayptucker.heroesevolved.sword.KatanaMotion.Shape;
import com.jayptucker.heroesevolved.sword.KatanaMotion.Strokes;
import com.jayptucker.heroesevolved.sword.KatanaMotion.Views;

import static com.jayptucker.heroesevolved.sword.KatanaMotion.*;

/**
 * How Worldwalking's body moves: a duelist whose blade is part of them. The sword hand cuts and the other hand opens the
 * world. Four families. <b>The blade</b> (cuts, dash, throw, counter, the blade on its hilt): drawn from low at the hip, the hips
 * first, then the shoulders, then the arm, then the edge; the three cuts run on into each other, rising to the far shoulder,
 * falling from the near one, back across. They are written in the same angles as Hiro's sword ({@link KatanaMotion}), so
 * the shards sit in the hand exactly as the sword does and the cutting edge always leads. <b>The open hand</b> (exile,
 * borrowed ground, carry, catch): the empty hand reaches, closes and turns something heavy that isn't there, while the
 * blade waits behind. <b>In pieces</b> (step, sheathe, leap, broken): thrown apart, drawn in, one body again. <b>The heart</b>
 * (skip, shatterpoint, drawing the sword out, the awakening): folded round the steel in the chest, then thrown open by it.
 * Arms: {@code client/WorldwalkingPoses}.
 */
public final class WorldwalkingMotion {
    /** The awakening's charge: the shards tear loose here. */
    public static final int AWAKENED = WorldwalkingGeometry.WAKE_CUT;
    /** Ticks a cut lasts; the edge is straight ahead on {@link WorldwalkingGeometry#CUT_AT}. */
    public static final int CUT = 13;
    /** The open hand: there by here, turned over by here. */
    public static final float REACHED = 2, TURNED = WorldwalkingGeometry.SHOVE_AT + 1;

    private WorldwalkingMotion() {}

    /** Whether this gesture carries the blade itself (its arms and wrist are a {@link Shape}); the rest leave it hanging low. */
    public static boolean sword(ArmPose pose) {
        return switch (pose) {
            case WW_CUT_DOWN, WW_CUT_UP, WW_CUT_ACROSS, WW_CUT_UNDER, WW_CUT_LOW, WW_DASH, WW_ONE_CUT, WW_THROW, WW_COUNTER,
                    WW_HEAVY, WW_REND, WW_WORLDCUT, WW_CHOOSE, WW_GUARD, WW_PLANT, WW_SWORD_OUT, WW_SWORD_BACK, WW_KEY, WW_KEY_HELD, WW_KEY_PULL -> true;
            default -> false;
        };
    }

    /** Whether it is the bare hilt this gesture carries, as the key it is to one door ({@link ShopDoor}): no piece comes to it. */
    public static boolean key(ArmPose pose) { return pose == ArmPose.WW_KEY || pose == ArmPose.WW_KEY_HELD || pose == ArmPose.WW_KEY_PULL; }

    /** Whether the sword hand itself is what the gesture opens, so the blade goes back under the skin for it. */
    public static boolean handOpen(ArmPose pose) {
        return switch (pose) {
            case WW_SHEATHE, WW_SHEATHE_ON, WW_SHEATHE_ONE, WW_SHEATHE_HANG, WW_HEAVE, WW_CLAP, WW_WALK_IN, WW_WALK_OUT, WW_LEAP, WW_BROKEN, WW_SKIP,
                    WW_SHATTERPOINT, WW_CAGE, WW_DOORS, WW_CIRCLE, WW_CROSSROADS, WW_AWAKEN -> true;
            default -> false;
        };
    }

    /** Whether the blade's edge leaves its path in the air. */
    public static boolean cut(ArmPose pose) {
        return switch (pose) {
            case WW_CUT_DOWN, WW_CUT_UP, WW_CUT_ACROSS, WW_CUT_UNDER, WW_CUT_LOW, WW_DASH, WW_ONE_CUT, WW_COUNTER, WW_HEAVY, WW_REND, WW_WORLDCUT -> true;
            default -> false;
        };
    }
    /** When a cut's edge begins to move and when it has passed, in ticks. */
    public static float begins(ArmPose pose) {
        return switch (pose) { case WW_ONE_CUT -> WorldwalkingGeometry.ONE_CUT_AT - .6F; case WW_HEAVY -> WorldwalkingGeometry.HEAVY_AT - 2.2F;
            case WW_REND -> 3; case WW_WORLDCUT -> WorldwalkingGeometry.WORLDCUT_AT - 2.6F; case WW_DASH -> .6F; default -> SWING; };
    }
    public static float ends(ArmPose pose) {
        return switch (pose) { case WW_ONE_CUT -> WorldwalkingGeometry.ONE_CUT_AT + 1.6F; case WW_HEAVY -> WorldwalkingGeometry.HEAVY_AT + 1.2F;
            case WW_REND -> WorldwalkingGeometry.REND_AT + 3; case WW_WORLDCUT -> WorldwalkingGeometry.WORLDCUT_AT + 1; case WW_DASH -> 4.4F; default -> THROUGH; };
    }

    /**
     * How far apart the pieces on the hilt are, of how far they hang apart at rest: a stroke flings them out along the
     * blade, which is what gives it its reach, and they drift in again after it. They never come closer than at rest.
     */
    public static float spread(ArmPose pose, float age) {
        float most = switch (pose) { case WW_HEAVY, WW_REND, WW_WORLDCUT -> 3.1F; case WW_GUARD -> 1.25F; default -> 1.7F; };
        if (pose == ArmPose.WW_GUARD) return most;
        if (!cut(pose)) return 1;
        float from = begins(pose) - 1.5F, to = ends(pose);
        return 1 + (most - 1) * Beats.ease(Ease.SMOOTH, Beats.between(age, from, from + 2.5F)) * (1 - Beats.ease(Ease.SMOOTH, Beats.between(age, to + 1, to + 7)));
    }

    // ---- The arms and the blade. The angles are KatanaMotion's: 0 ahead, 90 up, -90 down; the plane leans to the main side.

    /** The other arm: hanging low; back for balance; at the ribs; held out ahead; on the grip's own side, raised. */
    private static final double[] BACK = {48, 0, -34}, RIBS = {-46, 48, 0}, AHEAD = {-56, 6, -10}, RAISED = {-164, 0, 6}, WIDE = {-70, -54, -8};
    /** Swept back from a body folded over: further round and lower, or the hand floats up behind the shoulder. */
    private static final double[] BACK_LOW = {20, 0, -46};

    /** Low behind the hand, its edge down: where the first cut rises from. */
    public static final Shape REST = off(blade(-98, -152, -8, 0, 0, 180), HANG);

    private static final Strokes RISE = Strokes.from(off(blade(-92, -140, -24, 0, 0, 180), RIBS))
            .to(SWING, off(blade(-84, -156, -34, 0, 0, 180), RIBS), Ease.SNAP)
            .to(1.5, off(blade(-46, -94, -36, 8, 0, 180), RIBS), Ease.DRIVE)
            .to(2.2, off(blade(6, -2, -38, 16, 0, 180), RIBS), null)
            .to(THROUGH, off(blade(54, 76, -40, 20, 0, 180), BACK), null)
            .to(4.2, off(blade(74, 114, -41, 22, 0, 180), BACK), Ease.SNAP)
            .to(7, off(blade(68, 106, -40, 21, 0, 180), BACK), Ease.SMOOTH);
    /** From over the head, where the rise left it, round to the near shoulder and down. */
    private static final Strokes FALL = Strokes.from(off(blade(102, 176, 22, 4, 0, 40), AHEAD))
            .to(SWING, off(blade(112, 206, 36, 0, 0, 0), AHEAD), Ease.SNAP)
            .to(1.5, off(blade(58, 150, 38, 4, 0, 0), RIBS), Ease.DRIVE)
            .to(2.2, off(blade(2, 40, 40, 12, 0, 0), RIBS), null)
            .to(THROUGH, off(blade(-38, -46, 46, 18, 0, 0), BACK), null)
            .to(4.2, off(blade(-50, -66, 50, 20, 0, 0), BACK), Ease.SNAP)
            .to(7, off(blade(-46, -58, 48, 19, 0, 0), BACK), Ease.SMOOTH);
    /** Back across, from the far hip out to the near side. */
    private static final Strokes ACROSS = Strokes.from(off(blade(-34, -70, 78, 12, 12, 130), RIBS))
            .to(SWING, off(blade(-46, -104, 88, 8, 16, 180), RIBS), Ease.SNAP)
            .to(1.5, off(blade(-20, -66, 90, 4, 18, 180), RIBS), Ease.DRIVE)
            .to(2.2, off(blade(26, 8, 90, 0, 18, 180), RIBS), null)
            .to(THROUGH, off(blade(66, 78, 90, 0, 16, 180), BACK), null)
            .to(4.2, off(blade(82, 114, 90, 0, 14, 180), BACK), Ease.SNAP)
            .to(7, off(blade(76, 106, 90, 0, 14, 180), BACK), Ease.SMOOTH);
    /** Under the feet, in the air: the plane tipped right down, near side to far. */
    private static final Strokes UNDER = Strokes.from(off(blade(76, 120, 82, 0, 46, 0), AHEAD))
            .to(SWING, off(blade(92, 168, 88, 0, 58, 0), AHEAD), Ease.SNAP)
            .to(1.5, off(blade(52, 122, 90, 0, 64, 0), WIDE), Ease.DRIVE)
            .to(2.2, off(blade(10, 40, 90, 0, 66, 0), WIDE), null)
            .to(THROUGH, off(blade(-26, -44, 90, 0, 64, 0), BACK_LOW), null)
            .to(4.2, off(blade(-36, -64, 90, 0, 60, 0), BACK_LOW), Ease.SNAP)
            .to(7, off(blade(-32, -56, 88, 0, 50, 0), BACK_LOW), Ease.SMOOTH);
    /** Along the ground out of a long low lunge. */
    private static final Strokes LOW = Strokes.from(off(blade(84, 140, 82, 0, 10, 0), AHEAD))
            .to(SWING, off(blade(98, 184, 88, 0, 14, 0), AHEAD), Ease.SNAP)
            .to(1.5, off(blade(56, 140, 90, 0, 18, 0), RIBS), Ease.DRIVE)
            .to(2.2, off(blade(12, 46, 90, 0, 20, 0), RIBS), null)
            .to(THROUGH, off(blade(-22, -38, 90, 0, 18, 0), BACK_LOW), null)
            .to(4.2, off(blade(-34, -62, 90, 0, 14, 0), BACK_LOW), Ease.SNAP)
            .to(8, off(blade(-30, -54, 88, 0, 10, 0), BACK_LOW), Ease.SMOOTH);
    /** Held out to the near side as they run past, and drawn through behind them. */
    private static final Strokes DASHED = Strokes.from(off(blade(58, 66, 86, 0, 10, 0), RIBS))
            .to(1, off(blade(66, 92, 90, 0, 12, 0), RIBS), Ease.SNAP)
            .to(3, off(blade(34, 36, 90, 0, 14, 0), BACK), Ease.DRIVE)
            .to(4.4, off(blade(-26, -52, 90, 0, 12, 0), BACK), null)
            .to(6, off(blade(-40, -76, 88, 0, 8, 0), BACK), Ease.SNAP)
            .to(10, off(blade(-36, -68, 86, 0, 6, 0), BACK), Ease.SMOOTH);
    /** Low at the far hip, wound tighter and tighter; then one line across the whole world. */
    private static final Strokes ONE = Strokes.from(off(blade(-40, -96, 76, 20, 22, 170), RIBS))
            .to(5, off(blade(-58, -142, 82, 14, 26, 180), RIBS), Ease.SMOOTH)
            .to(WorldwalkingGeometry.ONE_CUT_AT - .8, off(blade(-64, -156, 84, 10, 28, 180), RIBS), Ease.SMOOTH)
            .to(WorldwalkingGeometry.ONE_CUT_AT - .1, off(blade(6, -30, 88, 0, 18, 180), RIBS), Ease.DRIVE)
            .to(WorldwalkingGeometry.ONE_CUT_AT + .8, off(blade(76, 92, 90, 0, 10, 180), BACK), null)
            .to(WorldwalkingGeometry.ONE_CUT_AT + 3, off(blade(96, 128, 90, 0, 6, 180), BACK), Ease.SNAP)
            .to(WorldwalkingGeometry.ONE_CUT_AT + 16, off(blade(90, 118, 88, 0, 6, 180), BACK), Ease.SMOOTH);
    /** Over the shoulder and out along the look, the point following what has left it. */
    private static final Strokes HURLED = Strokes.from(off(blade(106, 176, 14, 0, 0, 0), AHEAD))
            .to(.8, off(blade(116, 196, 12, 0, 0, 0), AHEAD), Ease.SNAP)
            .to(2.2, off(blade(10, 2, 6, 10, 0, 0), BACK), Ease.DRIVE)
            .to(4, off(blade(-6, -14, 4, 12, 0, 0), BACK), Ease.SNAP)
            .to(9, off(blade(-14, -20, 4, 10, 0, 0), BACK), Ease.SMOOTH);
    /** Turning out of the way of what went through them, the cut coming round after. */
    private static final Strokes ANSWER = Strokes.from(off(blade(88, 164, 60, 0, 10, 0), RIBS))
            .to(1, off(blade(108, 204, 66, 0, 12, 0), AHEAD), Ease.SNAP)
            .to(2, off(blade(50, 132, 68, 2, 14, 0), RIBS), Ease.DRIVE)
            .to(3, off(blade(-14, -8, 70, 8, 14, 0), BACK), null)
            .to(4.4, off(blade(-42, -76, 72, 10, 12, 0), BACK), Ease.SNAP)
            .to(9, off(blade(-38, -66, 70, 10, 10, 0), BACK), Ease.SMOOTH);

    // The broken blade on its hilt: both hands, and time taken.
    private static final int H = WorldwalkingGeometry.HEAVY_AT, R = WorldwalkingGeometry.REND_AT, W = WorldwalkingGeometry.WORLDCUT_AT, P = WorldwalkingGeometry.PLANT_AT;
    private static final Strokes HEAVY = Strokes.from(both(off(blade(64, 120, 12, 10, 0, 0), RAISED), 0))
            .to(4, off(blade(120, 232, 14, 0, 0, 0), RAISED), Ease.SMOOTH)
            .to(H - 1.4, off(blade(112, 220, 18, 0, 0, 0), RAISED), Ease.SMOOTH)
            .to(H - .6, both(off(blade(70, 150, 22, 14, 0, 0), RAISED), .3), Ease.DRIVE)
            .to(H + .1, both(off(blade(6, 34, 24, 30, 0, 0), -90, 26, 0), 1), null)
            .to(H + 1, both(off(blade(-34, -40, 26, 34, 0, 0), -60, 30, 0), 1), null)
            .to(H + 3, both(off(blade(-44, -58, 28, 34, 0, 0), -56, 30, 0), 1), Ease.SNAP)
            .to(H + 12, both(off(blade(-38, -48, 26, 33, 0, 0), -58, 30, 0), 1), Ease.SMOOTH);
    /** Out at arm's length while the whole body goes round under it ({@code render/FightingStylePoseRenderer} turns it). */
    private static final Strokes ROUND = Strokes.from(off(blade(20, 60, 80, 0, 6, 0), RIBS))
            .to(3, off(blade(78, 140, 88, 0, 8, 0), AHEAD), Ease.SMOOTH)
            .to(4.5, off(blade(60, 64, 90, 0, 8, 0), WIDE), Ease.SNAP)
            .to(R + 3, off(blade(52, 50, 90, 0, 6, 0), WIDE), Ease.SMOOTH)
            .to(R + 6, off(blade(-20, -50, 86, 6, 4, 0), BACK), Ease.SNAP)
            .to(R + 12, off(blade(-24, -56, 80, 8, 2, 0), BACK), Ease.SMOOTH);
    /** The point raised to the sky in both hands, and drawn straight down from as high as they can reach. */
    private static final Strokes DOOR = Strokes.from(both(off(blade(40, 84, 2, 30, 0, 0), -110, 24, 0), 1))
            .to(8, both(off(blade(96, 104, 2, 16, 0, 0), -168, 10, 0), .8), Ease.SMOOTH)
            .to(W - 2.4, both(off(blade(108, 128, 2, 12, 0, 0), -170, 8, 0), .7), Ease.SMOOTH)
            .to(W - 1, both(off(blade(66, 104, 0, 24, 0, 0), -130, 20, 0), 1), Ease.DRIVE)
            .to(W, both(off(blade(-14, 0, 0, 33, 0, 0), -66, 30, 0), 1), null)
            .to(W + 2, both(off(blade(-44, -52, 0, 34, 0, 0), -54, 30, 0), 1), Ease.SNAP)
            .to(W + 14, both(off(blade(-40, -44, 0, 34, 0, 0), -56, 30, 0), 1), Ease.SMOOTH);
    /** Held upright before the face while they choose. */
    private static final Shape CHOOSING = both(off(blade(4, 86, 4, 32, 0, 0), -88, 28, 0), 1);
    /** The blade laid across them, edge out, the other palm behind it. */
    private static final Strokes TURNED_ASIDE = Strokes.from(off(blade(10, -20, 70, 10, -8, 0), AHEAD))
            .to(3, off(blade(30, -58, 82, 26, -14, 0), -92, 26, -6), Ease.SNAP);
    /** Point down in both hands, up, and into the ground. */
    private static final Strokes PLANTED = Strokes.from(both(off(blade(0, -82, 0, 30, 0, 0), -90, 28, 0), 1))
            .to(5, both(off(blade(62, -92, 0, 26, 0, 0), -146, 20, 0), 1), Ease.SMOOTH)
            .to(P - 2, both(off(blade(70, -92, 0, 26, 0, 0), -150, 20, 0), 1), Ease.SMOOTH)
            .to(P, both(off(blade(-34, -90, 0, 34, 0, 0), -58, 30, 0), 1), Ease.DRIVE)
            .to(P + 10, both(off(blade(-32, -90, 0, 34, 0, 0), -60, 30, 0), 1), Ease.SMOOTH);
    private static final int O = WorldwalkingGeometry.DRAW_OUT, B = WorldwalkingGeometry.PUT_BACK;
    /** The hilt held to the heart, point inward; then it is pulled out and away until the tip is clear, and swept low. */
    private static final Strokes DRAWN_OUT = Strokes.from(off(blade(-56, 40, 30, 40, 0, 0), HANG))
            .to(5, off(blade(-34, 150, 60, 62, 0, 0), -70, 40, 0), Ease.SMOOTH)
            .to(8, off(blade(-32, 152, 60, 62, 0, 0), -74, 44, 0), Ease.SMOOTH)
            .to(O - 6, off(blade(14, 164, 76, 6, -4, 0), -40, 30, 0), Ease.DRIVE)
            .to(O - 3, off(blade(52, 96, 70, 0, 0, 0), BACK), Ease.SNAP)
            .to(O, off(blade(-30, -44, 40, 8, 0, 0), BACK), Ease.DRIVE)
            .to(O + 8, off(blade(-52, -34, 14, 6, 0, 0), HANG), Ease.SMOOTH);
    private static final Strokes DRAWN_IN = Strokes.from(off(blade(-40, 30, 20, 6, 0, 0), HANG))
            .to(4, off(blade(40, 158, 74, 0, 0, 0), RIBS), Ease.SNAP)
            .to(B - 5, off(blade(-32, 152, 60, 60, 0, 0), -74, 44, 0), Ease.DRIVE)
            .to(B, off(blade(-34, 150, 60, 60, 0, 0), -74, 44, 0), Ease.SMOOTH);

    private static final int IN = WorldwalkingGeometry.KEY_IN, TURNS = WorldwalkingGeometry.KEY_TURNS, DONE = WorldwalkingGeometry.KEY_TURNED;
    /** The hilt as a key: up and drawn back while the shards draw the lock, put home from behind the shoulder, and turned from the elbow. */
    private static final Strokes KEYED = Strokes.from(off(blade(-60, 22, 0, 0, 0, 0), HANG))
            .to(4, off(blade(10, 34, -10, 4, 0, 0), BACK_LOW), Ease.SNAP)
            .to(IN - 2.5, off(blade(17, 30, -20, 6, 0, 0), BACK_LOW), Ease.SMOOTH)
            .to(IN, off(blade(3, 2, -12, 8, 0, 0), BACK), Ease.DRIVE)
            .to(TURNS, off(blade(1, -1, -15, 8, 0, 0), BACK), Ease.SMOOTH)
            .to(DONE, off(blade(-1, -3, 86, 6, 0, 0), BACK_LOW), Ease.DRIVE);
    private static final Shape KEY_TURNED = KEYED.at(DONE);
    /** The door comes to them: the arm follows it back, and lets it go. */
    private static final Strokes PULLED = Strokes.from(KEY_TURNED)
            .to(4, off(blade(-20, 6, 96, -20, 0, 0), WIDE), Ease.SNAP)
            .to(6, off(blade(-24, 10, 92, -22, 0, 0), WIDE), Ease.SMOOTH)
            .to(WorldwalkingGeometry.KEY_PULLS, off(blade(-60, 22, 0, 0, 0, 0), HANG), Ease.SMOOTH);

    /** The arms and the blade of a gesture that carries it ({@link #sword}). */
    public static Shape shape(ArmPose pose, float age) {
        return switch (pose) {
            case WW_CUT_UP -> RISE.at(age);
            case WW_CUT_DOWN -> FALL.at(age);
            case WW_CUT_ACROSS -> ACROSS.at(age);
            case WW_CUT_UNDER -> UNDER.at(age);
            case WW_CUT_LOW -> LOW.at(age);
            case WW_DASH -> DASHED.at(age);
            case WW_ONE_CUT -> ONE.at(age);
            case WW_THROW -> HURLED.at(age);
            case WW_COUNTER -> ANSWER.at(age);
            case WW_HEAVY -> HEAVY.at(age);
            case WW_REND -> ROUND.at(age);
            case WW_WORLDCUT -> DOOR.at(age);
            case WW_KEY -> KEYED.at(age);
            case WW_KEY_HELD -> new Shape(KEY_TURNED.arm(), KEY_TURNED.blade(), KEY_TURNED.tilt() + (float) Beats.wave(age, 9, 5), KEY_TURNED.in(), 0, 0, KEY_TURNED.offX(), KEY_TURNED.offY(), KEY_TURNED.offZ(), 0);
            case WW_KEY_PULL -> PULLED.at(age);
            case WW_CHOOSE -> CHOOSING;
            case WW_GUARD -> TURNED_ASIDE.at(age);
            case WW_PLANT -> PLANTED.at(age);
            case WW_SWORD_OUT -> DRAWN_OUT.at(age);
            case WW_SWORD_BACK -> DRAWN_IN.at(age);
            default -> REST;
        };
    }

    // ---- The same, seen from the eyes

    private static final Views RISE_EYE = Views.from(see(.50, -.40, .70, -56, -26, 160))
            .to(SWING, see(.54, -.44, .68, -80, -32, 180), Ease.SNAP)
            .to(1.5, see(.38, -.32, .82, -40, -36, 180), Ease.DRIVE)
            .to(2.2, see(.10, -.14, .92, 22, -40, 180), null)
            .to(THROUGH, see(-.18, .06, .84, 78, -42, 180), null)
            .to(4.2, see(-.28, .13, .78, 100, -42, 180), Ease.SNAP)
            .to(7, see(-.24, .10, .78, 94, -42, 180), Ease.SMOOTH);
    private static final Views ACROSS_EYE = Views.from(see(-.24, -.20, .80, -56, 90, 150))
            .to(SWING, see(-.34, -.24, .76, -78, 94, 180), Ease.SNAP)
            .to(1.5, see(-.18, -.20, .86, -38, 92, 180), Ease.DRIVE)
            .to(2.2, see(.10, -.17, .94, 26, 90, 180), null)
            .to(THROUGH, see(.38, -.13, .84, 84, 86, 180), null)
            .to(4.2, see(.50, -.12, .74, 108, 84, 180), Ease.SNAP)
            .to(7, see(.47, -.13, .74, 102, 84, 180), Ease.SMOOTH);
    private static final Views LOW_EYE = Views.from(see(.48, -.26, .72, 92, 84, 0))
            .to(SWING, see(.54, -.30, .70, 116, 92, 0), Ease.SNAP)
            .to(1.5, see(.36, -.34, .82, 74, 96, 0), Ease.DRIVE)
            .to(2.2, see(.04, -.38, .90, 6, 98, 0), null)
            .to(THROUGH, see(-.26, -.40, .82, -54, 98, 0), null)
            .to(4.2, see(-.36, -.42, .78, -74, 98, 0), Ease.SNAP)
            .to(8, see(-.32, -.42, .78, -68, 98, 0), Ease.SMOOTH);
    private static final Views DASH_EYE = Views.from(see(.50, -.24, .70, 60, 82, 0))
            .to(1, see(.56, -.24, .66, 76, 88, 0), Ease.SNAP)
            .to(3, see(.34, -.26, .82, 40, 92, 0), Ease.DRIVE)
            .to(4.4, see(-.22, -.30, .80, -56, 94, 0), null)
            .to(6, see(-.34, -.34, .76, -80, 94, 0), Ease.SNAP)
            .to(10, see(-.32, -.36, .76, -76, 94, 0), Ease.SMOOTH);
    private static final Views ONE_EYE = Views.from(see(-.10, -.40, .72, -70, 84, 170))
            .to(5, see(-.24, -.42, .66, -98, 88, 180), Ease.SMOOTH)
            .to(WorldwalkingGeometry.ONE_CUT_AT - .8, see(-.28, -.44, .62, -108, 88, 180), Ease.SMOOTH)
            .to(WorldwalkingGeometry.ONE_CUT_AT - .1, see(.04, -.18, .94, 6, 90, 180), Ease.DRIVE)
            .to(WorldwalkingGeometry.ONE_CUT_AT + .8, see(.46, -.10, .80, 92, 88, 180), null)
            .to(WorldwalkingGeometry.ONE_CUT_AT + 3, see(.56, -.10, .72, 114, 86, 180), Ease.SNAP)
            .to(WorldwalkingGeometry.ONE_CUT_AT + 16, see(.52, -.14, .74, 106, 86, 180), Ease.SMOOTH);
    private static final Views HURL_EYE = Views.from(see(.48, .06, .70, 104, 16, 0))
            .to(.8, see(.52, .14, .64, 124, 14, 0), Ease.SNAP)
            .to(2.2, see(.20, -.20, .98, 10, 10, 0), Ease.DRIVE)
            .to(4, see(.18, -.28, 1.0, -4, 8, 0), Ease.SNAP)
            .to(9, see(.26, -.32, .92, 14, 8, 0), Ease.SMOOTH);
    private static final Views HEAVY_EYE = Views.from(two(see(.26, -.14, .76, 84, 10, 0)))
            .to(4, two(see(.12, .24, .68, 138, 12, 0)), Ease.SMOOTH)
            .to(H - 1.4, two(see(.14, .26, .68, 134, 16, 0)), Ease.SMOOTH)
            .to(H - .6, two(see(.12, .12, .82, 88, 20, 0)), Ease.DRIVE)
            .to(H + .1, two(see(.04, -.14, .94, 20, 24, 0)), null)
            .to(H + 1, two(see(-.06, -.34, .88, -40, 26, 0)), null)
            .to(H + 3, two(see(-.10, -.40, .84, -56, 28, 0)), Ease.SNAP)
            .to(H + 12, two(see(-.08, -.38, .84, -48, 26, 0)), Ease.SMOOTH);
    private static final Views ROUND_EYE = Views.from(see(.40, -.22, .76, 60, 80, 0))
            .to(3, see(.52, -.20, .70, 106, 88, 0), Ease.SMOOTH)
            .to(4.5, see(.30, -.18, .86, 50, 90, 0), Ease.SNAP)
            .to(R + 3, see(.26, -.20, .88, 40, 90, 0), Ease.SMOOTH)
            .to(R + 6, see(-.26, -.28, .82, -56, 92, 0), Ease.SNAP)
            .to(R + 12, see(-.28, -.32, .80, -60, 92, 0), Ease.SMOOTH);
    private static final Views DOOR_EYE = Views.from(two(see(.08, -.24, .84, 78, 0, 0)))
            .to(8, two(see(.04, .04, .80, 92, 0, 0)), Ease.SMOOTH)
            .to(W - 2.4, two(see(.04, .14, .74, 116, 0, 0)), Ease.SMOOTH)
            .to(W - 1, two(see(.04, .08, .84, 80, 0, 0)), Ease.DRIVE)
            .to(W, two(see(.03, -.26, .92, 0, 0, 0)), null)
            .to(W + 2, two(see(.03, -.42, .86, -46, 0, 0)), Ease.SNAP)
            .to(W + 14, two(see(.03, -.40, .86, -40, 0, 0)), Ease.SMOOTH);
    private static final Views KEY_EYE = Views.from(see(.42, -.44, .76, 46, -6, 0))
            .to(4, see(.33, -.2, .76, 30, -6, 0), Ease.SNAP)
            .to(IN - 2.5, see(.36, -.17, .64, 24, -16, 0), Ease.SMOOTH)
            .to(IN, see(.11, -.2, 1.02, 4, -10, 0), Ease.DRIVE)
            .to(TURNS, see(.1, -.2, 1.03, 3, -13, 0), Ease.SMOOTH)
            .to(DONE, see(.1, -.21, 1.03, 3, 86, 0), Ease.DRIVE);
    private static final Views PULL_EYE = Views.from(see(.1, -.21, 1.03, 3, 86, 0))
            .to(4, see(.4, -.28, .68, 16, 94, 0), Ease.SNAP)
            .to(6, see(.42, -.3, .66, 20, 88, 0), Ease.SMOOTH)
            .to(WorldwalkingGeometry.KEY_PULLS, see(.42, -.44, .76, 46, -6, 0), Ease.SMOOTH);
    private static final Eye CHOOSE_EYE = two(see(.20, -.34, .84, 84, 4, 0));
    private static final Views GUARD_EYE = Views.from(see(.40, -.30, .78, 20, 60, 0))
            .to(3, see(.40, -.22, .80, -70, 82, 0), Ease.SNAP);
    private static final Views PLANT_EYE = Views.from(two(see(.10, -.20, .84, -76, 0, 0)))
            .to(5, two(see(.08, .12, .80, -88, 0, 0)), Ease.SMOOTH)
            .to(P - 2, two(see(.08, .16, .80, -88, 0, 0)), Ease.SMOOTH)
            .to(P, two(see(.06, -.34, .92, -86, 0, 0)), Ease.DRIVE)
            .to(P + 10, two(see(.06, -.32, .92, -86, 0, 0)), Ease.SMOOTH);
    private static final Views OUT_EYE = Views.from(see(.34, -.46, .70, 96, 30, 0))
            .to(5, see(.10, -.40, .58, 150, 66, 0), Ease.SMOOTH)
            .to(8, see(.08, -.38, .56, 152, 66, 0), Ease.SMOOTH)
            .to(O - 6, see(.42, -.20, .92, 158, 78, 0), Ease.DRIVE)
            .to(O - 3, see(.50, .02, .82, 96, 60, 0), Ease.SNAP)
            .to(O, see(-.10, -.28, .86, -40, 44, 0), Ease.DRIVE)
            .to(O + 8, see(.36, -.34, .80, 54, 18, 0), Ease.SMOOTH);
    private static final Views IN_EYE = Views.from(see(.40, -.32, .80, 60, 14, 0))
            .to(4, see(.46, -.18, .88, 156, 76, 0), Ease.SNAP)
            .to(B - 5, see(.08, -.38, .56, 152, 66, 0), Ease.DRIVE)
            .to(B, see(.08, -.42, .56, 150, 66, 0), Ease.SMOOTH);

    /** What the player sees of a gesture that carries the blade. */
    public static Eye eye(ArmPose pose, float age) {
        return switch (pose) {
            case WW_CUT_UP -> RISE_EYE.at(age);
            case WW_CUT_ACROSS -> ACROSS_EYE.at(age);
            case WW_CUT_UNDER, WW_CUT_LOW, WW_COUNTER -> LOW_EYE.at(age);
            case WW_DASH -> DASH_EYE.at(age);
            case WW_ONE_CUT -> ONE_EYE.at(age);
            case WW_THROW -> HURL_EYE.at(age);
            case WW_HEAVY -> HEAVY_EYE.at(age);
            case WW_REND -> ROUND_EYE.at(age);
            case WW_WORLDCUT -> DOOR_EYE.at(age);
            case WW_KEY -> KEY_EYE.at(age);
            case WW_KEY_HELD -> see(.1, -.21 + Beats.wave(age, 9, .006), 1.03, 3, 86 + Beats.wave(age, 9, 5), 0);
            case WW_KEY_PULL -> PULL_EYE.at(age);
            case WW_CHOOSE -> CHOOSE_EYE;
            case WW_GUARD -> GUARD_EYE.at(age);
            case WW_PLANT -> PLANT_EYE.at(age);
            case WW_SWORD_OUT -> OUT_EYE.at(age);
            case WW_SWORD_BACK -> IN_EYE.at(age);
            default -> KatanaMotion.eye(ArmPose.KATANA_KESA, age);
        };
    }

    // ---- The body under them

    private static final Beats RISE_BODY = Beats.from(BodyPose.torso(18, -24, 9).hips(.8, -.6).stand(1.4, 1.6, 1.4, -2).head(4, .15))
            .to(SWING, BodyPose.torso(24, -34, 11).hips(1.1, -1).stand(1.8, 2, 1.6, -2.4).head(6, .15), Ease.SNAP)
            .to(2.2F, BodyPose.torso(2, 20, -6).hips(-.4, 1.6).stand(1.2, -3.6, 1, 3.2).head(0, .15), Ease.DRIVE)
            .to(3.8F, BodyPose.torso(-10, 38, -11).hips(-.9, 1.4).stand(1.2, -4.2, 1, 3.8).head(-4, .15), Ease.SNAP)
            .to(7, BodyPose.torso(-7, 34, -9).hips(-.8, 1.2).stand(1.2, -4, 1, 3.6).head(-2, .15), Ease.SMOOTH);
    private static final Beats FALL_BODY = Beats.from(BodyPose.torso(-8, -8, 6).hips(.2, -.6).stand(1, -2, .8, 2.4).head(0, .2))
            .to(SWING, BodyPose.torso(-8, -30, 8).hips(.8, -1).stand(1, -2, .8, 2.6).head(3, .2), Ease.SNAP)
            .to(2.2F, BodyPose.torso(18, 30, -9).hips(-.6, 2).stand(1.2, 4.4, 1, -4).head(4, .15), Ease.DRIVE)
            .to(3.8F, BodyPose.torso(26, 42, -11).hips(-.9, 2.4).stand(1.4, 5, 1.2, -4.6).head(3, .15), Ease.SNAP)
            .to(7, BodyPose.torso(22, 38, -10).hips(-.8, 2.2).stand(1.4, 4.8, 1.2, -4.4).head(2, .15), Ease.SMOOTH);
    private static final Beats ACROSS_BODY = Beats.from(BodyPose.torso(14, 34, -8).hips(-.8, 1).stand(2, 2.4, 1.6, -2.4).head(2, .12))
            .to(SWING, BodyPose.torso(16, 48, -9).hips(-1.1, .8).stand(2.6, 2.8, 2, -3).head(4, .12), Ease.SNAP)
            .to(2.2F, BodyPose.torso(8, -10, 2).hips(.2, 1.4).stand(2.8, -2.6, 2.2, 2.4).head(2, .12), Ease.DRIVE)
            .to(3.8F, BodyPose.torso(4, -40, 7).hips(1, .8).stand(3, -4, 2.4, 3.6).head(0, .12), Ease.SNAP)
            .to(7, BodyPose.torso(5, -35, 6).hips(.9, .8).stand(3, -3.8, 2.4, 3.4).head(0, .12), Ease.SMOOTH);
    private static final Beats UNDER_BODY = Beats.from(BodyPose.torso(26, -20, 6).head(12, .2))
            .to(SWING, BodyPose.torso(38, -34, 8).head(20, .2), Ease.SNAP)
            .to(2.2F, BodyPose.torso(52, 22, -8).head(26, .2), Ease.DRIVE)
            .to(4, BodyPose.torso(44, 38, -10).head(18, .2), Ease.SNAP)
            .to(8, BodyPose.torso(14, 14, -4).head(0, .2), Ease.SMOOTH);
    private static final Beats LOW_BODY = Beats.from(BodyPose.torso(30, -26, 8).hips(.6, 0).stand(3.4, 2, 3, -3).head(-8, .1))
            .to(SWING, BodyPose.torso(40, -40, 9).hips(.8, -.4).stand(4.4, 3, 4, -4).head(-14, .1), Ease.SNAP)
            .to(2.2F, BodyPose.torso(48, 24, -6).hips(-.2, 1.8).stand(4.4, 7, 3.6, -6.6).head(-20, .1), Ease.DRIVE)
            .to(4, BodyPose.torso(50, 40, -8).hips(-.4, 2.2).stand(4.4, 7.6, 3.6, -7).head(-20, .1), Ease.SNAP)
            .to(8, BodyPose.torso(42, 34, -7).hips(-.4, 2).stand(4, 7, 3.4, -6.6).head(-14, .1), Ease.SMOOTH);
    private static final Beats DASH_BODY = Beats.from(BodyPose.torso(30, -30, 5).hips(0, 1.2).stand(.6, -5, .6, 4).head(-10, .05))
            .to(1, BodyPose.torso(36, -38, 7).hips(0, 2).stand(.6, -6, .6, 5).head(-14, .05), Ease.SNAP)
            .to(4.4F, BodyPose.torso(28, 40, -9).hips(-.4, 2.4).stand(1.6, 6.4, 1.4, -6).head(-6, .1), Ease.DRIVE)
            .to(6, BodyPose.torso(30, 50, -11).hips(-.6, 2.4).stand(2.4, 7.4, 2, -7).head(-6, .1), Ease.SNAP)
            .to(10, BodyPose.torso(22, 42, -9).hips(-.5, 2).stand(2.2, 6.8, 1.8, -6.4).head(-2, .1), Ease.SMOOTH);
    private static final Beats ONE_BODY = Beats.from(BodyPose.torso(22, 34, -6).hips(-.6, -.2).stand(2, -4.6, 1.8, 4).head(0, .05))
            .to(5, BodyPose.torso(38, 52, -9).hips(-.9, -.6).stand(3.4, -6.8, 3, 6).head(-12, .02), Ease.SMOOTH)
            .to(WorldwalkingGeometry.ONE_CUT_AT - .8F, BodyPose.torso(42, 58, -10).hips(-1, -.8).stand(3.8, -7.2, 3.4, 6.6).head(-14, .02), Ease.SMOOTH)
            .to(WorldwalkingGeometry.ONE_CUT_AT + .8F, BodyPose.torso(12, -34, 8).hips(.6, 2.2).stand(2.6, -7.6, 2.6, 6.8).head(0, .05), Ease.DRIVE)
            .to(WorldwalkingGeometry.ONE_CUT_AT + 3, BodyPose.torso(4, -52, 11).hips(1, 2.2).stand(2.8, -8, 2.8, 7).head(0, .05), Ease.SNAP)
            .to(WorldwalkingGeometry.ONE_CUT_AT + 16, BodyPose.torso(6, -46, 9).hips(.9, 2).stand(2.8, -7.6, 2.8, 6.6).head(2, .05), Ease.SMOOTH);
    private static final Beats THROW_BODY = Beats.from(BodyPose.torso(-6, -30, -6).hips(0, -.6).stand(1, -5, 1, 4).aim(1, 0))
            .to(.8F, BodyPose.torso(-10, -36, -7).hips(0, -1).stand(1, -5.4, 1, 4.4).aim(1, 0), Ease.SNAP)
            .to(2.2F, BodyPose.torso(18, 32, 6).hips(0, 1.8).stand(.8, -6.6, 1, 5.6).aim(1, 0), Ease.DRIVE)
            .to(4, BodyPose.torso(22, 38, 7).hips(0, 2.2).stand(.8, -7, 1, 6).aim(1, 0), Ease.SNAP)
            .to(9, BodyPose.torso(12, 26, 4).hips(0, 1.4).stand(.8, -6, 1, 5).aim(1, 0), Ease.SMOOTH);
    private static final Beats ANSWER_BODY = Beats.from(BodyPose.torso(-6, -44, 12).hips(1.4, -1).stand(2, -3, 2, 3).head(0, 0))
            .to(1, BodyPose.torso(-8, -54, 14).hips(1.8, -1.2).stand(2.4, -3.4, 2.4, 3.4).head(0, 0), Ease.SNAP)
            .to(3, BodyPose.torso(20, 36, -8).hips(-.6, 1.8).stand(2, 4.4, 1.8, -4).head(4, .1), Ease.DRIVE)
            .to(4.4F, BodyPose.torso(26, 48, -10).hips(-.8, 2).stand(2, 5, 1.8, -4.6).head(4, .1), Ease.SNAP)
            .to(9, BodyPose.torso(20, 40, -8).hips(-.7, 1.8).stand(2, 4.6, 1.8, -4.2).head(2, .1), Ease.SMOOTH);

    private static final Beats HEAVY_BODY = Beats.from(BodyPose.torso(-4, -10, 2).hips(0, -.6).stand(1.4, -3, 1.4, 3).head(0, .2))
            .to(4, BodyPose.torso(-22, -16, 4).hips(.2, -1.8).lift(.6).stand(1, -3, 1, 3).head(-8, .3), Ease.SMOOTH)
            .to(H - 1.4F, BodyPose.torso(-25, -20, 5).hips(.3, -2).lift(.8).stand(1, -3, 1, 3).head(-9, .3), Ease.SMOOTH)
            .to(H + .2F, BodyPose.torso(34, 16, -5).hips(-.2, 3).stand(2.4, 7, 2.2, -6.4).head(6, .2), Ease.DRIVE)
            .to(H + 2, BodyPose.torso(46, 22, -7).hips(-.3, 3.6).stand(2.8, 8, 2.6, -7.2).head(0, .2), Ease.SNAP)
            .to(H + 12, BodyPose.torso(36, 18, -6).hips(-.2, 3).stand(2.6, 7.4, 2.4, -6.8).head(-4, .2), Ease.SMOOTH);
    private static final Beats ROUND_BODY = Beats.from(BodyPose.torso(8, -20, 4).stand(2.4, -2, 2.4, 2).head(4, .4))
            .to(3, BodyPose.torso(16, -46, 7).hips(.6, -.4).stand(3.6, -3, 3.6, 3).head(8, .6), Ease.SMOOTH)
            .to(5, BodyPose.torso(12, 12, 10).stand(4, -2, 4, 2).head(2, .8), Ease.SNAP)
            .to(R + 3, BodyPose.torso(10, 16, 9).stand(4, -1, 4, 1).head(2, .8), Ease.SMOOTH)
            .to(R + 6, BodyPose.torso(22, 38, -7).hips(-.4, 1).stand(4.2, 3, 3.8, -3).head(4, .3), Ease.SNAP)
            .to(R + 12, BodyPose.torso(16, 28, -5).hips(-.3, .8).stand(3.8, 2.6, 3.4, -2.6).head(2, .3), Ease.SMOOTH);
    private static final Beats DOOR_BODY = Beats.from(BodyPose.torso(2, 6, 0).stand(1.2, -2, 1.2, 2).head(-4, .2))
            .to(8, BodyPose.torso(-14, 0, 0).hips(0, -.6).lift(1.2).stand(1.2, -2, 1.2, 2).head(-14, .2), Ease.SMOOTH)
            .to(W - 2.4F, BodyPose.torso(-22, 0, 0).hips(0, -1.4).lift(1.4).stand(1.2, -2, 1.2, 2).head(-12, .2), Ease.SMOOTH)
            .to(W, BodyPose.torso(30, 4, 0).hips(0, 2.6).stand(2, 6, 2, -5.6).head(4, .2), Ease.DRIVE)
            .to(W + 2, BodyPose.torso(48, 5, 0).hips(0, 3).stand(2.6, 7, 2.6, -6.6).head(-8, .2), Ease.SNAP)
            .to(W + 14, BodyPose.torso(38, 4, 0).hips(0, 2.6).stand(2.4, 6.6, 2.4, -6.2).head(-10, .2), Ease.SMOOTH);
    // The blade hand's hip leads, as for a thrust; the wrist's turn runs down into it; and the weight goes to the back foot to pull.
    private static final Beats KEY_BODY = Beats.from(BodyPose.torso(3, 6, 0).stand(1.2, 2, 1.2, -2).head(2, .2).aim(1, 0))
            .to(4, BodyPose.torso(-6, -26, 3).hips(.2, -1).stand(1.4, 2.8, 1.4, -3).head(-2, .1).aim(1, 0), Ease.SNAP)
            .to(IN - 2.5F, BodyPose.torso(-9, -34, 5).hips(.4, -1.6).stand(1.4, 3.2, 1.4, -3.6).head(-3, .1).aim(1, 0), Ease.SMOOTH)
            .to(IN, BodyPose.torso(14, 36, -5).hips(-.2, 2.2).stand(1.2, 6.4, 1.2, -5.4).head(3, .1).aim(1, 0), Ease.DRIVE)
            .to(TURNS, BodyPose.torso(15, 38, -6).hips(-.2, 2.4).stand(1.2, 6.4, 1.2, -5.4).head(4, .1).aim(1, 0), Ease.SMOOTH)
            .to(DONE, BodyPose.torso(9, 30, 14).hips(.8, 1.8).stand(1.4, 6.2, 1.2, -5.2).head(1, .1).aim(1, 0), Ease.DRIVE);
    private static final BodyPose KEY_LEANS = BodyPose.torso(13, 32, 14).hips(.8, 2.2).stand(1.4, 6.4, 1.2, -5.4).head(4, .1).aim(1, 0);
    private static final Beats PULL_BODY = Beats.from(KEY_BODY.at(DONE))
            .to(4, BodyPose.torso(-14, -24, 8).hips(.6, -2).stand(1.8, 3.4, 1.8, -5).head(-4, .1).aim(1, 0), Ease.SNAP)
            .to(6, BodyPose.torso(-12, -22, 7).hips(.6, -1.8).stand(1.8, 3.2, 1.8, -4.8).head(-3, .1).aim(1, 0), Ease.SMOOTH)
            .to(WorldwalkingGeometry.KEY_PULLS, BodyPose.torso(2, 4, 0).stand(1.2, 2, 1.2, -2).head(0, .2).aim(1, 0), Ease.SMOOTH);
    private static final BodyPose CHOOSE_HELD = BodyPose.torso(-3, 16, 1).hips(0, -.2).stand(1.2, -4, 1.4, 3).head(2, .1);
    private static final Beats GUARD_BODY = Beats.from(BodyPose.torso(8, 20, 2).stand(1.6, -3, 1.6, 3).head(4, .1))
            .to(3, BodyPose.torso(14, 34, 4).hips(0, -.6).stand(2.4, -5.6, 2.4, 5).head(8, .05), Ease.SNAP);
    private static final Beats PLANT_BODY = Beats.from(BodyPose.torso(0, 0, 0).stand(1.6, -1, 1.6, 1).head(6, .2))
            .to(P - 2, BodyPose.torso(-16, 0, 0).hips(0, -.6).lift(1).stand(1.6, -1, 1.6, 1).head(-2, .2), Ease.SMOOTH)
            .to(P, BodyPose.torso(42, 0, 0).hips(0, 1).stand(4.4, -3, 4.4, 4).head(14, .3), Ease.DRIVE)
            .to(P + 2, BodyPose.torso(50, 0, 0).hips(0, 1).stand(5, -3.4, 5, 4.4).head(18, .3), Ease.SNAP)
            .to(P + 12, BodyPose.torso(44, 0, 0).hips(0, .8).stand(4.8, -3.2, 4.8, 4.2).head(10, .3), Ease.SMOOTH);
    private static final Beats OUT_BODY = Beats.from(BodyPose.torso(6, 4, 0).stand(1, -1.6, 1, 1.6).head(10, .3))
            .to(5, BodyPose.torso(28, 22, 2).hips(0, -.6).stand(2, -2.4, 2, 2.4).head(24, .4), Ease.SMOOTH)
            .to(8, BodyPose.torso(33, 24, 2).hips(0, -.8).stand(2.2, -2.6, 2.2, 2.6).head(26, .4), Ease.SMOOTH)
            .to(O - 6, BodyPose.torso(-18, -34, 5).hips(.3, .4).stand(2.6, -3.4, 2.6, 3.4).head(-16, .2), Ease.DRIVE)
            .to(O - 3, BodyPose.torso(-22, -38, 6).hips(.4, .4).lift(1).stand(2.6, -3.4, 2.6, 3.4).head(-18, .2), Ease.SNAP)
            .to(O, BodyPose.torso(16, 30, -7).hips(-.3, 1.8).stand(2.4, 4.6, 2, -4.4).head(2, .1), Ease.DRIVE)
            .to(O + 8, BodyPose.torso(4, 12, -2).hips(0, .8).stand(1.4, 2.4, 1.2, -2.4).head(0, .2), Ease.SMOOTH);
    private static final Beats IN_BODY = Beats.from(BodyPose.torso(0, -6, 2).stand(1, -1.6, 1, 1.6).head(0, .2))
            .to(4, BodyPose.torso(-10, -26, 4).stand(1.8, -2.4, 1.8, 2.4).head(6, .2), Ease.SNAP)
            .to(B - 5, BodyPose.torso(26, 20, 2).hips(0, -.6).stand(2, -2.4, 2, 2.4).head(22, .4), Ease.DRIVE)
            .to(B, BodyPose.torso(30, 20, 2).hips(0, -.8).stand(2.2, -2.4, 2.2, 2.4).head(24, .4), Ease.SMOOTH);

    // The open hand. Its shoulder leads: the off side comes forward, the blade waits behind.

    private static final Beats SHOVE = Beats.from(BodyPose.torso(-4, 22, -4).hips(0, -.8).stand(1, 3.6, 1, -4).aim(0, 1))
            .to(1, BodyPose.torso(-6, 28, -5).hips(0, -1).stand(1, 3.8, 1, -4.2).aim(0, 1), Ease.SNAP)
            .to(WorldwalkingGeometry.SHOVE_AT, BodyPose.torso(18, -34, -6).hips(0, 2.2).stand(1.2, 6, 1, -7).head(-4, .05).aim(0, 1), Ease.DRIVE)
            .to(5, BodyPose.torso(23, -40, -7).hips(0, 2.6).stand(1.4, 6.6, 1.2, -7.4).head(-4, .05).aim(0, 1), Ease.SNAP)
            .to(12, BodyPose.torso(12, -28, -4).hips(0, 1.8).stand(1.2, 5.4, 1, -6).aim(0, 1), Ease.SMOOTH);
    /** Something heavy held shut at arm's length. */
    private static BodyPose holding(float age) {
        double k = Beats.settled(age, 4);
        return Beats.from(BodyPose.torso(14, -28, -4).hips(0, 1).stand(2, 5.4, 1.8, -5.4).head(4, .05).aim(0, 1))
                .to(4, BodyPose.torso(-8, -18, -3).hips(0, -1.4).stand(2.6, 6.4, 2.4, -6).head(4, .05).aim(0, 1), Ease.SMOOTH).at(age)
                .sway(Beats.wave(age - 4, 22, 1.6) * k, Beats.wave(age, 31, 1.4) * k, 0, 0, Beats.wave(age - 4, 22, -.3) * k);
    }
    /** Hauled round from behind them and thrown. */
    private static final Beats HURL = Beats.from(BodyPose.torso(-6, 32, 6).hips(.4, -1).stand(1.6, 3, 1.6, -3).aim(0, 1))
            .to(1.2F, BodyPose.torso(-8, 42, 8).hips(.6, -1.2).stand(1.8, 3.4, 1.8, -3.4).aim(0, 1), Ease.SNAP)
            .to(3, BodyPose.torso(22, -36, -7).hips(-.2, 2).stand(1.6, 5.6, 1.4, -6).aim(0, 1), Ease.DRIVE)
            .to(5, BodyPose.torso(28, -44, -8).hips(-.3, 2.4).stand(1.8, 6.2, 1.6, -6.6).aim(0, 1), Ease.SNAP)
            .to(12, BodyPose.torso(14, -28, -5).hips(0, 1.6).stand(1.4, 5, 1.2, -5.4).aim(0, 1), Ease.SMOOTH);
    private static final Beats PRESS_DOWN = Beats.from(BodyPose.torso(-8, 10, 0).lift(.8).stand(1.4, 2, 1.4, -2).head(-6, .1))
            .to(1, BodyPose.torso(-12, 12, 0).lift(1).stand(1.4, 2, 1.4, -2).head(-8, .1), Ease.SNAP)
            .to(3, BodyPose.torso(42, -24, -6).hips(0, 1.6).stand(3.4, 5, 3.2, -5.4).head(-6, .1), Ease.DRIVE)
            .to(12, BodyPose.torso(30, -18, -4).hips(0, 1.2).stand(3, 4.6, 2.8, -5).head(-4, .1), Ease.SMOOTH);
    private static final Beats CARRY = Beats.from(BodyPose.torso(18, -44, -8).hips(0, 1).stand(1, 5, 1, -5).head(-6, .05))
            .to(4, BodyPose.torso(32, -56, -10).hips(0, 2.4).stand(1.4, 7, 1.2, -7).head(-14, .05), Ease.SNAP)
            .to(6.5F, BodyPose.torso(20, 10, 2).hips(0, 1.6).stand(1.8, 5.4, 1.6, -5.4).head(-4, .1), Ease.DRIVE)
            .to(14, BodyPose.torso(8, 4, 0).hips(0, .8).stand(1.4, 4, 1.2, -4), Ease.SMOOTH);
    /** Side on behind a flat palm. */
    private static final Beats CATCH = Beats.from(BodyPose.torso(-2, -30, -4).hips(0, -.4).stand(1.4, 3.4, 1.4, -3.4).aim(0, 1))
            .to(2, BodyPose.torso(6, -46, -6).hips(0, .2).stand(2, 5.6, 2, -5.4).head(4, 0).aim(0, 1), Ease.SNAP);
    private static final Beats RAISE = Beats.from(BodyPose.torso(38, -22, -6).hips(0, .6).stand(3.4, 3.4, 3.2, -4).head(-14, .1))
            .to(1.5F, BodyPose.torso(46, -26, -7).hips(0, .6).stand(4, 3.8, 3.8, -4.4).head(-20, .1), Ease.SNAP)
            .to(WorldwalkingGeometry.RISES, BodyPose.torso(-12, -14, 4).hips(0, -.6).lift(1).stand(2, 3, 2, -3.4).head(-8, .1), Ease.DRIVE)
            .to(9, BodyPose.torso(-15, -14, 5).hips(0, -.8).lift(1.2).stand(2, 3, 2, -3.4).head(-8, .1), Ease.SNAP)
            .to(17, BodyPose.torso(-4, -10, 2).stand(1.6, 2.6, 1.6, -3).head(-2, .1), Ease.SMOOTH);
    /** Drawn out of the ground a step at a time, leaning away from it. */
    private static BodyPose drawing(float age) {
        double k = Beats.settled(age, 3), haul = Beats.wave(age, 10, 1) * k;
        return Beats.from(BodyPose.torso(26, -20, -4).hips(0, 1.6).stand(2.2, 5, 2, -5).head(-10, .1))
                .to(4, BodyPose.torso(-8, -16, -2).hips(0, -1.6).stand(2.6, 6.4, 2.4, -5.8).head(-2, .1), Ease.SMOOTH).at(age)
                .sway(5 * haul, -3 * haul, 0, 0, .8 * haul);
    }
    private static final Beats HEAVE = Beats.from(BodyPose.torso(40, 0, 0).hips(0, .4).stand(4, -3, 4, 3).head(-10, .2))
            .to(6, BodyPose.torso(-20, 0, 0).hips(0, -1).lift(1).stand(3, -3, 3, 3).head(-20, .2), Ease.SMOOTH)
            .to(9, BodyPose.torso(-25, 0, 0).hips(0, -1.4).lift(1.2).stand(3, -3, 3, 3).head(-20, .2), Ease.SMOOTH)
            .to(11, BodyPose.torso(34, 0, 0).hips(0, 2.6).stand(2, 6, 1.6, -6).head(-10, .1), Ease.DRIVE)
            .to(13, BodyPose.torso(40, 0, 0).hips(0, 3).stand(2, 6.6, 1.6, -6.6).head(-12, .1), Ease.SNAP)
            .to(23, BodyPose.torso(20, 0, 0).hips(0, 2).stand(1.6, 5, 1.4, -5).head(-2, .1), Ease.SMOOTH);
    private static final Beats CLAP = Beats.from(BodyPose.torso(-14, 0, 0).hips(0, -.6).stand(3, -3, 3, 3).head(-6, 0))
            .to(3.5F, BodyPose.torso(-18, 0, 0).hips(0, -.8).lift(.6).stand(3, -3, 3, 3).head(-8, 0), Ease.SMOOTH)
            .to(6, BodyPose.torso(26, 0, 0).hips(0, 1.6).stand(3.4, -4.6, 3.4, 4).head(8, .1), Ease.DRIVE)
            .to(16, BodyPose.torso(14, 0, 0).hips(0, 1).stand(3, -4, 3, 3.6).head(4, .1), Ease.SMOOTH);

    // In pieces.

    /** They come back together low, already turned, and rise out of it. */
    private static final Beats STEP = Beats.from(BodyPose.torso(26, -34, -8).hips(0, .6).stand(3, -5, 2.6, 5).head(-10, .1))
            .to(5, BodyPose.torso(34, -40, -10).hips(0, .8).stand(4, -6, 3.6, 6).head(-16, .1), Ease.SNAP)
            .to(12, BodyPose.torso(10, -18, -3).hips(0, .4).stand(1.8, -3.6, 1.6, 3.6).head(-2, .1), Ease.SMOOTH);
    /** An open hand held out; the shards strike home into it and it closes, turned over at the hip. */
    private static final Beats SHEATHE = Beats.from(BodyPose.torso(-4, 20, 3).hips(0, -.4).stand(1.2, -4, 1.2, 4).aim(1, 0))
            .to(WorldwalkingGeometry.HOME_TICKS - 1, BodyPose.torso(-6, 28, 4).hips(0, -.6).stand(1.4, -4.6, 1.4, 4.4).aim(1, 0), Ease.SMOOTH)
            .to(WorldwalkingGeometry.HOME_TICKS + 1.5F, BodyPose.torso(16, -26, 5).hips(.6, -.6).stand(2, -5, 1.8, 4.8).head(4, .1), Ease.SNAP)
            .to(16, BodyPose.torso(6, -14, 2).hips(.3, 0).stand(1.4, -3.6, 1.2, 3.4).head(0, .1), Ease.SMOOTH);
    private static final Beats SEND_ON = Beats.from(BodyPose.torso(8, -30, -4).stand(.8, -5, .8, 5).aim(1, 0))
            .to(3, BodyPose.torso(34, 34, 5).hips(0, 2.4).stand(.8, -8, .8, 7).head(-14, .05).aim(1, 0), Ease.DRIVE)
            .to(13, BodyPose.torso(20, 20, 3).hips(0, 1.4).stand(.8, -6, .8, 5).head(-4, .1).aim(1, 0), Ease.SMOOTH);
    private static final Beats BECKON = Beats.from(BodyPose.torso(2, 18, 2).stand(.8, -3, .8, 3).aim(1, 0))
            .to(4, BodyPose.torso(-4, -10, 3).hips(.4, -.4).stand(1, -3, 1, 3), Ease.SNAP)
            .to(12, BodyPose.torso(0, -4, 1).stand(.8, -2.4, .8, 2.4), Ease.SMOOTH);
    /** The hand raised over them all, holding them in the air. */
    private static BodyPose hanging(float age) {
        double k = Beats.settled(age, 5);
        return Beats.from(BodyPose.torso(-2, 14, 2).stand(1.2, -4, 1.2, 4).aim(1, 0))
                .to(5, BodyPose.torso(-10, 30, 5).hips(.4, -.8).stand(1.8, -5.4, 1.8, 5).head(4, .05).aim(1, 0), Ease.SMOOTH).at(age)
                .sway(Beats.wave(age, 26, 1) * k, Beats.wave(age, 34, 1.4) * k, 0, 0, 0);
    }
    private static final Beats LEAP = Beats.from(BodyPose.torso(34, 0, 0).stand(3, -3, 3, 3).head(-10, .1))
            .to(2.5F, BodyPose.torso(-16, 8, 0).lift(1.4).head(-14, .1), Ease.SNAP)
            .to(14, BodyPose.torso(2, 4, 0).head(0, .1), Ease.SMOOTH);
    /** Every joint gives at once, then a hand on the ground until they can stand. */
    private static final Beats BROKEN = Beats.from(BodyPose.torso(-20, -10, 6).hips(0, -.8).stand(2.4, -2, 2.4, 2).head(-16, .1))
            .to(2.5F, BodyPose.torso(-26, -12, 8).hips(0, -1).lift(1).stand(2.4, -2, 2.4, 2).head(-20, .1), Ease.SNAP)
            .to(8, BodyPose.torso(56, 14, 8).hips(0, .6).stand(3.4, -7, 3.4, 7).head(12, .3), Ease.DRIVE)
            .to(18, BodyPose.torso(60, 16, 9).hips(0, .6).stand(3.4, -7.2, 3.4, 7.2).head(8, .3), Ease.SMOOTH)
            .to(26, BodyPose.torso(24, 8, 4).stand(2, -4, 2, 4).head(6, .3), Ease.SMOOTH);

    private static final Beats WALK_IN = Beats.from(BodyPose.torso(16, 0, 0).stand(1.6, -2, 1.6, 2).head(8, .2))
            .to(2, BodyPose.torso(20, 0, 0).hips(0, -.4).stand(1.8, -2.4, 1.8, 2.4).head(10, .2), Ease.SMOOTH)
            .to(WorldwalkingGeometry.WALK_OPENS, BodyPose.torso(-14, 0, 0).hips(0, 1).stand(2, -4.4, 2, 4).head(-10, 0), Ease.DRIVE)
            .to(14, BodyPose.torso(-4, 0, 0).hips(0, .6).stand(1.4, -3, 1.4, 3).head(-2, .1), Ease.SMOOTH);
    private static final Beats WALK_OUT = Beats.from(BodyPose.torso(24, -20, -4).hips(0, 1.6).stand(1, 5.6, 1, -5.6).head(-6, .1))
            .to(4, BodyPose.torso(14, 16, 3).hips(0, 1).stand(1, -4.6, 1, 4.6).head(0, .1), Ease.SMOOTH)
            .to(12, BodyPose.torso(0, 2, 0).stand(.8, -1.6, .8, 1.6), Ease.SMOOTH);
    private static final Beats GIVE_HAND = Beats.from(BodyPose.torso(4, -18, -3).stand(1.2, 3, 1.2, -3).aim(0, 1))
            .to(4, BodyPose.torso(16, -34, -6).hips(-.4, 1.4).stand(1.4, 5, 1.4, -5).head(-2, .05).aim(0, 1), Ease.SNAP)
            .to(11, BodyPose.torso(-4, -14, -3).hips(-.2, -.6).stand(1.4, 4.4, 1.4, -4.4).aim(0, 1), Ease.SMOOTH)
            .to(20, BodyPose.torso(0, -6, 0).stand(1, 2.4, 1, -2.4), Ease.SMOOTH);

    // The heart.

    /** A fist on the steel over the heart; everything stops; it is let go. */
    private static final Beats SKIP = Beats.from(BodyPose.torso(22, 10, -4).hips(0, -.4).stand(2, -3, 2, 3).head(18, .4))
            .to(2, BodyPose.torso(28, 12, -5).hips(0, -.6).stand(2.4, -3.4, 2.4, 3.4).head(22, .4), Ease.SNAP)
            .hold(5)
            .to(7.5F, BodyPose.torso(-14, -6, 2).hips(0, .4).stand(2.6, -3.6, 2.6, 3.6).head(-10, 0), Ease.SNAP)
            .to(16, BodyPose.torso(-3, -2, 0).stand(1.6, -2.6, 1.6, 2.6), Ease.SMOOTH);
    private static final Beats SHATTERPOINT = Beats.from(BodyPose.torso(34, -8, -4).hips(0, -.6).stand(3, -3, 3, 3).head(24, .5))
            .to(3, BodyPose.torso(40, -10, -5).hips(0, -.8).stand(3.4, -3.4, 3.4, 3.4).head(28, .5), Ease.SNAP)
            .to(5.5F, BodyPose.torso(-24, 0, 0).hips(0, .4).lift(1.6).stand(3, -3, 3, 3).head(-20, 0), Ease.SNAP)
            .to(14, BodyPose.torso(-18, 0, 0).hips(0, .4).lift(1).stand(3, -3, 3, 3).head(-14, 0), Ease.SMOOTH)
            .to(24, BodyPose.torso(6, 14, 3).stand(2, -4.4, 2, 4.4).head(0, .1), Ease.SMOOTH);

    private static final int CC = WorldwalkingGeometry.CAGE_CUTS, CS = WorldwalkingGeometry.CAGE_SLAMS;
    /** Closing Seams: the arms fly open as the shards leave, circle while they cut, and are crossed shut as it all slams. */
    private static final Beats CAGE = Beats.from(BodyPose.torso(24, -10, -3).stand(2, -3.4, 2, 3.4).head(12, .2))
            .to(4, BodyPose.torso(-18, 6, 2).hips(0, -.6).lift(1).stand(2.6, -3.6, 2.6, 3.6).head(-10, 0), Ease.SNAP)
            .to(CC, BodyPose.torso(-10, 26, 5).hips(0, -.8).stand(3, -4.6, 3, 4.6).head(-4, 0), Ease.SMOOTH)
            .to(CS - 3, BodyPose.torso(-20, 30, 6).hips(0, -1.4).stand(3.2, -5, 3.2, 5).head(-4, 0), Ease.SMOOTH)
            .to(CS, BodyPose.torso(36, -14, -4).hips(0, 1.6).stand(4, -6, 4, 6).head(6, .1), Ease.DRIVE)
            .to(CS + 14, BodyPose.torso(18, -8, -2).hips(0, 1).stand(3, -4.6, 3, 4.6).head(2, .1), Ease.SMOOTH);
    private static final Beats SELF = Beats.from(BodyPose.torso(6, -30, -4).stand(1.4, 3, 1.4, -3).aim(0, 1))
            .to(5, BodyPose.torso(-6, -48, -7).hips(-.4, -.4).stand(1.8, 4.4, 1.8, -4.4).head(-2, .4).aim(0, 1), Ease.SMOOTH)
            .hold(14)
            .to(24, BodyPose.torso(0, -12, -2).stand(1.2, 2.6, 1.2, -2.6), Ease.SMOOTH);
    private static final Beats DOORS = Beats.from(BodyPose.torso(20, -24, -4).stand(2, -4, 2, 4).head(4, .1))
            .to(6, BodyPose.torso(-14, 22, 5).hips(0, -.6).stand(2, -5, 2, 5).head(-4, .05), Ease.SNAP)
            .to(WorldwalkingGeometry.DOORS_OPEN, BodyPose.torso(-10, 28, 6).hips(0, -.8).stand(2.2, -5.2, 2.2, 5.2).head(-4, .05), Ease.SMOOTH)
            .to(WorldwalkingGeometry.DOORS_END - 4, BodyPose.torso(4, 34, 6).hips(0, 0).stand(2.4, -5.6, 2.4, 5.6).head(0, .05), Ease.SMOOTH)
            .to(WorldwalkingGeometry.DOORS_END, BodyPose.torso(28, -20, 4).hips(0, 1.4).stand(3, -6, 3, 6).head(4, .1), Ease.DRIVE)
            .to(WorldwalkingGeometry.DOORS_END + 16, BodyPose.torso(10, -8, 1).stand(2, -4, 2, 4), Ease.SMOOTH);
    private static final Beats CIRCLE = Beats.from(BodyPose.torso(16, 0, 0).stand(2.4, -2.4, 2.4, 2.4).head(10, .3))
            .to(8, BodyPose.torso(-12, 22, 4).lift(.8).stand(3, -2.6, 3, 2.6).head(-8, .1), Ease.SMOOTH)
            .to(16, BodyPose.torso(-10, -22, -4).stand(3.4, -2.6, 3.4, 2.6).head(-6, .1), Ease.SMOOTH)
            .to(24, BodyPose.torso(-6, 0, 0).stand(3, -2.4, 3, 2.4).head(-2, .1), Ease.SMOOTH);
    /** Two hands in the air's own grain, pulling a door as wide as they are tall. */
    private static final Beats CROSSROADS = Beats.from(BodyPose.torso(22, 0, 0).hips(0, 1).stand(2, -4.6, 2, 4).head(-6, 0).aim(1, 1))
            .to(8, BodyPose.torso(28, 0, 0).hips(0, 1.4).stand(2.4, -5.2, 2.4, 4.8).head(-8, 0).aim(1, 1), Ease.SMOOTH)
            .to(16, BodyPose.torso(-16, 0, 0).hips(0, -1.4).stand(3.4, -5.4, 3.4, 5).head(-4, 0), Ease.DRIVE)
            .to(30, BodyPose.torso(-6, 0, 0).hips(0, -.6).stand(2.6, -4, 2.6, 4).head(0, .1), Ease.SMOOTH);
    private static final Beats POCKET = Beats.from(BodyPose.torso(4, -16, -4).stand(1, 2, 1, -2).aim(0, 1))
            .to(4, BodyPose.torso(16, -30, -8).hips(-.4, .8).stand(1.2, 3, 1.2, -3).head(6, .2).aim(0, 1), Ease.SMOOTH)
            .to(14, BodyPose.torso(4, -12, -3).stand(1, 1.8, 1, -1.8), Ease.SMOOTH);

    /**
     * The heart stops ({@link Waking}): one beat folds them over the hand on it, and they stay as it left them. Then the steel
     * leaves, and each piece of it pulls them up by the chest till only their toes touch; the cut throws them open and sets
     * them down in front of it. They straighten, and see; they go to it, further over their own feet at every step, till
     * they are all one arm. It shuts, and throws them back off it. They hang there reeling, and when the heart goes on the
     * hand that was out comes back to it.
     */
    private static final float ON = AWAKENED + WorldwalkingGeometry.WAKE_ON, OUT = WorldwalkingGeometry.WAKE_OUT, GOES = AWAKENED + WorldwalkingGeometry.WAKE_GOES, SHUTS = AWAKENED + WorldwalkingGeometry.WAKE_SHUTS;
    private static final Beats AWAKEN = Beats.from(BodyPose.torso(8, 6, -3).stand(1.4, -2, 1.4, 2).head(10, .3))
            .to(3, BodyPose.torso(42, 14, -7).hips(0, -.8).stand(3, -3.6, 3, 3.6).head(30, .4), Ease.SNAP)
            .to(5, BodyPose.torso(39, 13, -7).hips(0, -.8).stand(3, -3.6, 3, 3.6).head(28, .4), Ease.SMOOTH)
            .hold(OUT)
            .to(OUT + 2.5F, BodyPose.torso(-10, 4, -3).hips(0, .5).stand(2, -2.4, 2, 2.6).head(-14, 0), Ease.SNAP)
            .to(AWAKENED - 8, BodyPose.torso(-26, 0, 4).hips(0, 1).lift(2.2).stand(.7, -.6, .7, 1.8).head(-32, 0), Ease.SMOOTH)
            .to(AWAKENED - 1.5F, BodyPose.torso(-12, -14, 3).hips(0, .6).lift(1.8).stand(1, -.8, 1, 1.8).head(-16, 0), Ease.SMOOTH)
            .to(AWAKENED + 1.5F, BodyPose.torso(-30, 8, -3).hips(0, 1.2).lift(2.6).stand(2.4, -2.6, 2.4, 3).head(-24, 0), Ease.SNAP)
            .to(AWAKENED + 7, BodyPose.torso(22, 0, 0).hips(0, -.6).stand(3.2, -3, 3.2, 3).head(4, .2), Ease.DRIVE)
            .to(GOES - 2, BodyPose.torso(-6, 4, -1).hips(0, -.4).stand(1.2, -1.2, 1.2, 1.4).head(-6, 0), Ease.SMOOTH)
            .to(GOES + 9, BodyPose.torso(8, -12, 2).hips(0, .8).stand(1.4, -2.6, 1.4, 3).head(-4, 0).aim(0, 1), Ease.SMOOTH)
            .to(SHUTS - 1, BodyPose.torso(24, -32, 5).hips(0, 2.2).stand(1.6, -4, 1.6, 5).head(-10, 0).aim(0, 1), Ease.SMOOTH)
            .to(SHUTS + 1.5F, BodyPose.torso(-30, 26, -8).hips(0, -1.8).stand(2.6, 4.4, 2.6, -3.6).head(-14, .2), Ease.SNAP)
            .to(SHUTS + 6, BodyPose.torso(-18, 18, -6).hips(0, -1.2).stand(2.6, 4, 2.6, -3.4).head(-6, .1), Ease.SMOOTH)
            .hold(ON)
            .to(ON + 1.5F, BodyPose.torso(30, 10, -5).hips(0, -.8).stand(2.6, -3.2, 2.6, 3.4).head(18, .3), Ease.SNAP)
            .to(ON + 8, BodyPose.torso(20, 8, -3).hips(0, -.4).stand(2.4, -3, 2.4, 3).head(8, .2), Ease.SMOOTH)
            .to(ON + WorldwalkingGeometry.WAKE_SETTLES, BodyPose.torso(6, 12, -2).hips(-.2, .6).stand(1.6, 2.8, 1.4, -2.8).head(0, .1), Ease.SMOOTH);
    private static BodyPose waking(float age) {
        float tug = 0;
        for (int i = 0; i < 9; i++) tug += Beats.jolt(age, OUT + i * WorldwalkingGeometry.WAKE_EACH, 3);
        double reach = Beats.settled(age, GOES) * (1 - Beats.move(age, SHUTS - 4, SHUTS, Ease.SMOOTH));
        return AWAKEN.at(age).sway(-5 * tug + Beats.wave(age, 30, .8) * reach, 0, Beats.wave(age, 44, .8) * reach, 0, .5 * tug);
    }

    /** The body under one of Worldwalking's gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case WW_CUT_UP -> RISE_BODY.at(age);
            case WW_CUT_DOWN -> FALL_BODY.at(age);
            case WW_CUT_ACROSS -> ACROSS_BODY.at(age);
            case WW_CUT_UNDER -> UNDER_BODY.at(age);
            case WW_CUT_LOW -> LOW_BODY.at(age);
            case WW_DASH -> DASH_BODY.at(age);
            case WW_ONE_CUT -> ONE_BODY.at(age);
            case WW_THROW -> THROW_BODY.at(age);
            case WW_COUNTER -> ANSWER_BODY.at(age);
            case WW_HEAVY -> HEAVY_BODY.at(age);
            case WW_REND -> ROUND_BODY.at(age);
            case WW_WORLDCUT -> DOOR_BODY.at(age);
            case WW_KEY -> KEY_BODY.at(age);
            case WW_KEY_HELD -> KEY_LEANS.sway(Beats.wave(age, 9, 1.4), Beats.wave(age, 13, 1.6), Beats.wave(age, 11, 1), 0, 0);
            case WW_KEY_PULL -> PULL_BODY.at(age);
            case WW_CHOOSE -> CHOOSE_HELD.sway(Beats.wave(age, 30, 1), Beats.wave(age, 44, 1.2), 0, 0, 0);
            case WW_GUARD -> GUARD_BODY.at(age).sway(Beats.wave(age, 26, 1) * Beats.settled(age, 3), 0, 0, 0, 0);
            case WW_PLANT -> PLANT_BODY.at(age);
            case WW_SWORD_OUT -> OUT_BODY.at(age);
            case WW_SWORD_BACK -> IN_BODY.at(age);
            case WW_STEP -> STEP.at(age);
            case WW_SHEATHE -> SHEATHE.at(age);
            case WW_SHEATHE_ON -> SEND_ON.at(age);
            case WW_SHEATHE_ONE -> BECKON.at(age);
            case WW_SHEATHE_HANG -> hanging(age);
            case WW_LEAP -> LEAP.at(age);
            case WW_SHOVE -> SHOVE.at(age);
            case WW_EXILE_HOLD -> holding(age);
            case WW_EXILE_OUT -> HURL.at(age);
            case WW_EXILE_DOWN -> PRESS_DOWN.at(age);
            case WW_CARRY -> CARRY.at(age);
            case WW_CATCH -> CATCH.at(age).sway(Beats.wave(age, 24, 1) * Beats.settled(age, 2), 0, 0, 0, 0);
            case WW_RAISE -> RAISE.at(age);
            case WW_DRAW_OUT -> drawing(age);
            case WW_HEAVE -> HEAVE.at(age);
            case WW_CLAP -> CLAP.at(age);
            case WW_WALK_IN -> WALK_IN.at(age);
            case WW_WALK_OUT -> WALK_OUT.at(age);
            case WW_HAND -> GIVE_HAND.at(age);
            case WW_SKIP -> SKIP.at(age);
            case WW_SHATTERPOINT -> SHATTERPOINT.at(age);
            case WW_BROKEN -> BROKEN.at(age);
            case WW_CAGE -> CAGE.at(age);
            case WW_SELF -> SELF.at(age);
            case WW_DOORS -> DOORS.at(age);
            case WW_CIRCLE -> CIRCLE.at(age);
            case WW_CROSSROADS -> CROSSROADS.at(age);
            case WW_POCKET -> POCKET.at(age);
            case WW_AWAKEN -> waking(age);
            default -> BodyPose.NONE;
        };
    }
}
