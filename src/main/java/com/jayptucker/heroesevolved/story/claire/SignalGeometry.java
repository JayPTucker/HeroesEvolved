package com.jayptucker.heroesevolved.story.claire;

import net.minecraft.world.phys.Vec3;

import static net.minecraft.util.Mth.*;

/**
 * The breach Claire's call breaks open ({@link SignalCrack}, drawn by {@code client/effects/setpiece/SignalArt}): when each
 * part of it happens, how big it is and where its pieces go, read by the server and the drawing alike.
 *
 * <p>What it is: Sylar cut his way out of the Last Day through a second the Space-Time holder was holding still. A stopped
 * second can't finish, so the cut never closed: one end is by her cage, the other came home with whoever held it. She jams
 * her father's radio into her end, and the scream of it breaks yours. So it is drawn as a pane of stopped time with a
 * clock round it: cracked first, then broken, its glass hanging where the second left it.</p>
 */
public final class SignalGeometry {
    private SignalGeometry() {}

    // ---- Where it opens ----
    /** How far from whoever it is for: far enough to be found, near enough to walk to. */
    public static final double NEAR = 16, FAR = 28;
    /** Nobody else stands this close to it as it opens. */
    public static final double CLEAR = 12;
    /** Where no such place can be walked to (a small island, a cave): no nearer than this. */
    public static final double CLOSE = 7;
    /** Where nowhere can (a sealed room): in front of them, no further than this. */
    public static final double INDOORS = 6;

    // ---- When, in ticks of the call ----
    /** She says the cut never closed: its near end shows itself. */
    public static final int CRACK = ClaireStory.BEATS[3];
    /** The hand of its clock reaches twelve, and it breaks, so that it stands open on the call's last beat. */
    public static final int BREAK = ClaireStory.CALL_TICKS - 50;
    /** The hand steps once a second, from this mark of the twelve to the last. */
    public static final int FIRST_MARK = 12 - (BREAK - CRACK) / 20;

    // ---- The break, in ticks after BREAK ----
    /** The pane whitens and bulges; it bursts; its glass stops dead in the air; it is drawn back; it stands open. */
    public static final int BURST = 12, STOPS = 20, DRAWN = 34, OPEN = ClaireStory.CALL_TICKS - BREAK;
    /** Whoever stands this near as it bursts is pushed back, unhurt. */
    public static final double PUSH = 6;

    // ---- Its size ----
    /** Half its width and half its height, and how high its middle hangs over the ground. */
    public static final float W = 1.7F, H = 2.65F, LIFT = 2.8F;
    /** How close to its plane, and how far from its middle, walking into it counts. */
    public static final double DEEP = .75, REACH_SIDE = W * .9, REACH_UP = H;

    // ---- Shutting ----
    /** The glass flies home, the pane is whole for a moment, and the second ends. */
    public static final int HOME = 14, WHOLE = 22, GONE = 30;

    /** Which of the clock's twelve marks its hand stands on, {@code t} ticks after the crack opened (12: twelve o'clock). */
    public static int mark(float t) { return clamp(FIRST_MARK + floor(t / 20), FIRST_MARK, 12); }

    /** How much of the pane has cracked, 0 to 1, {@code t} ticks after it opened: a step with every tick of the hand. */
    public static float cracked(float t) {
        int steps = 12 - FIRST_MARK;
        float into = clamp(t / 20 - floor(t / 20), 0, 1), sharp = 1 - (1 - min(1, into * 4)) * (1 - min(1, into * 4));
        return clamp((floor(t / 20) + sharp) / (steps + 1), 0, 1);
    }

    /** How far open the hole is, 0 to 1, {@code t} ticks into the break: a third at the burst, held while time holds, then all. */
    public static float open(float t) {
        float burst = .36F * smooth(BURST, BURST + 4, t), rest = smooth(DRAWN, OPEN - 2, t);
        float over = .08F * sin(PI * clamp((t - (OPEN - 6)) / 8F, 0, 1));
        return burst + (1 - burst) * rest + over;
    }

    /** How far its glass has flown from the pane, 0 to 1: out in a rush, and stopped dead at {@link #STOPS}. */
    public static float flung(float t) {
        float k = clamp((t - BURST) / (STOPS - BURST), 0, 1);
        return 1 - (1 - k) * (1 - k) * (1 - k);
    }

    /** How far it has been drawn back from there to where it hangs round the hole, 0 to 1. */
    public static float drawn(float t) { return smooth(DRAWN, OPEN, t); }

    /** The middle of the breach over {@code ground}. */
    public static Vec3 middle(Vec3 ground) { return ground.add(0, LIFT, 0); }

    private static float min(float a, float b) { return Math.min(a, b); }
    private static float smooth(float a, float b, float x) { float k = clamp((x - a) / (b - a), 0, 1); return k * k * (3 - 2 * k); }

    /** The way something turned {@code yaw} degrees faces, along the ground. */
    static Vec3 forward(float yaw) {
        double r = Math.toRadians(yaw);
        return new Vec3(-Math.sin(r), 0, Math.cos(r));
    }

    /** Which way {@code to} lies from {@code from}, as a person would say it: "north-east". */
    static String direction(Vec3 from, Vec3 to) {
        double a = Math.toDegrees(Math.atan2(to.x - from.x, -(to.z - from.z)));
        String[] names = {"north", "north-east", "east", "south-east", "south", "south-west", "west", "north-west"};
        return names[Math.floorMod(Math.round((float) (a / 45)), 8)];
    }
}
