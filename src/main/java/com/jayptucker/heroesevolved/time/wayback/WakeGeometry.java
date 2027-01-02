package com.jayptucker.heroesevolved.time.wayback;

import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.story.prologue.LastDayFinale;
import com.jayptucker.heroesevolved.time.intro.VisionGeometry;
import com.jayptucker.heroesevolved.time.intro.city.CityGrid;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Sylar steps into the stopped second (the user, December 21, 2026; docs/volume-one/way-back-plan.md, "Sylar wakes"): run through
 * and held, the frame is as still as everything else in it, and then something in it moves. He has had Space-Time for
 * years. A clock face stands up behind him, its hand sticks, sticks, and goes, and the stillness breaks off him like
 * glass. He draws Hiro's sword back out of Peter, flicks the blood off it (the drops stop in the air), and comes round to
 * whoever is standing there. His second fight begins where he stops.
 * <p>
 * Its beats, where he and everyone stand, the line of the blade and the film's nine shots, shared by the server
 * ({@link WayBackWake}), the bodies ({@code story/actor/ActorMotion}: {@code WAKES}, {@code RELEASED}, one track each on
 * this clock) and the film ({@code client/effects/intro/WakeFilm}). It plays on the stab's own spot, at Peter's breach.
 * Ticks count from the film's start; nothing before it moves for {@link #STILL_FOR} ticks after the stab.
 */
public final class WakeGeometry {
    /** How long the stab is held before the film begins: the holder has caught the moment, and nothing moves. */
    public static final int STILL_FOR = 44;
    /** The clock face shows; its hand tries four times, sooner each time; and the stillness breaks off him. */
    public static final int STIRS = 16, BREAKS = STIRS + 26;
    /** The tick of each try. The last one is the break. */
    public static final int[] TRIES = {STIRS + 9, STIRS + 16, STIRS + 21, STIRS + 24};
    /** A hand on Peter's shoulder; the pull; the blade is out of him; and Peter is down. */
    public static final int GRIP = 90, PULL = 100, FREE = 112, DOWN = FREE + 22;
    /** The sword across his eyes; and the flick. */
    public static final int RAISE = 138, FLICK = 164, FLICKED = FLICK + 2;
    /** What he says: "this is new"; nobody stops it on him; there are two of you; one of you is holding it. */
    public static final int NEW = 182, STOPPED = 224, TWO = 274, HOLDING = 378;
    /** He walks round Peter and the breach, and stops in front of them. */
    public static final int SETS_OFF = 206, STANDS = 282;
    /** He turns to the breach on "one in there", and back on "one out here". */
    public static final int LOOKS_IN = TWO + 18, LOOKS_BACK = TWO + 58;
    /** The sword comes up: his fight's music comes in under it. */
    public static final int GUARD = 420;
    /** The film ends and the fight begins ({@code FrozenCityFight.begin}). */
    public static final int END = 464;
    /**
     * Where each shot starts: low past Peter at him, both still; close on him as he breaks loose; wide on the stopped
     * street and the one thing moving in it; side on as the blade comes out; low as he flicks it; close through the
     * hanging drops; ahead of him as he walks; past him at everyone; low on him as the sword comes up.
     */
    public static final int[] SHOTS = {0, BREAKS - 6, 66, GRIP - 2, RAISE - 2, NEW - 4, SETS_OFF + 8, TWO - 2, HOLDING - 4};

    /** From his palm to the sword's point, in blocks (its model at a held sword's size, LastDayCinematic). */
    public static final double BLADE = 1.19;

    private WakeGeometry() {}

    private static final double ROAD = CityGrid.STREET_Y;

    /** Peter's breach, on the road. */
    private static Vec3 breach() {
        Vec3 e = VisionGeometry.finale().entry();
        return new Vec3(e.x, ROAD, e.z);
    }

    /** Where he stood when he ran Peter through, on the road. */
    public static Vec3 stab() {
        Vec3 s = VisionGeometry.sylar();
        return new Vec3(s.x, ROAD, s.z);
    }

    /** Where Peter stood, and drops. */
    public static Vec3 peter() {
        Vec3 p = VisionGeometry.finale().peter(LastDayFinale.Finale.THRUST);
        return new Vec3(p.x, ROAD, p.z);
    }

    /** One step back, with the blade. */
    static Vec3 back() { return stab().add(0, 0, -0.55); }

    /** Where he stops: in front of the breach, facing everyone. His fight starts here. */
    public static Vec3 stands() { return breach().add(-1.1, 0, 3.1); }

    /** His way there: wide of Peter, wide of the breach's mouth (it is under two blocks across), and in. */
    private static Vec3[] way() { return new Vec3[] {back(), breach().add(-2.3, 0, -1.4), breach().add(-2.4, 0, 1.0), stands()}; }

    /** How far along his walk he is at {@code t}, 0 to 1. */
    private static float walked(float t) { return Beats.move(t, SETS_OFF, STANDS, Ease.SMOOTH); }

    /** Where he is at {@code t} (his feet, on the road). */
    public static Vec3 sylar(float t) {
        if (t < SETS_OFF) return stab().lerp(back(), Beats.move(t, PULL + 3, FREE + 2, Ease.SMOOTH));
        return along(walked(t));
    }

    /** A point on his way, {@code k} of it done: a smooth line through each of its corners. */
    private static Vec3 along(float k) {
        Vec3[] w = way();
        float at = Mth.clamp(k, 0, 1) * (w.length - 1);
        int i = Math.min((int) at, w.length - 2);
        float u = at - i;
        Vec3 a = w[Math.max(0, i - 1)], b = w[i], c = w[i + 1], d = w[Math.min(w.length - 1, i + 2)];
        return new Vec3(Mth.catmullrom(u, (float) a.x, (float) b.x, (float) c.x, (float) d.x), ROAD,
                Mth.catmullrom(u, (float) a.z, (float) b.z, (float) c.z, (float) d.z));
    }

    /** How far he has walked by {@code t}, in blocks (his feet step over the ground he covers). */
    public static double covered(float t) {
        if (t <= SETS_OFF) return 0;
        double sum = 0;
        float to = walked(t);
        Vec3 last = along(0);
        for (int i = 1; i <= 24; i++) { Vec3 p = along(to * i / 24); sum += p.distanceTo(last); last = p; }
        return sum;
    }

    /** Blocks of ground a turn of his walk takes: one step and the other. */
    public static final double STRIDE = 2.36;

    /** The swing of his walk at {@code t}, -1 to 1: his right leg is forward at 1 (the arm across from it follows). */
    public static float stride(float t) { return Mth.sin((float) (covered(t) / STRIDE * Mth.TWO_PI)); }

    /** How fast he walks at {@code t}, 0 standing to about 0.5 (the swing of his legs). */
    public static float pace(float t) { return (float) Math.min(0.55, sylar(t + 0.5F).distanceTo(sylar(t - 0.5F)) * 4.2); }

    /** Which way he faces at {@code t}, in degrees (0 is south, down the avenue at everyone). */
    public static float yaw(float t) {
        float facing = yaw(stands(), watching(0, 1));
        if (t < SETS_OFF) return 0;
        if (t < STANDS) {
            float k = walked(t);
            Vec3 step = along(Math.min(1, k + 0.03F)).subtract(along(Math.max(0, k - 0.03F)));
            float ahead = (float) (Mth.atan2(-step.x, step.z) * Mth.RAD_TO_DEG);
            ahead = Mth.rotLerp(Beats.move(t, SETS_OFF, SETS_OFF + 16, Ease.SMOOTH), 0, ahead);
            return Mth.rotLerp(Beats.move(t, STANDS - 18, STANDS, Ease.SMOOTH), ahead, facing);
        }
        // Half round to the breach (his head goes the rest of the way), and back.
        float in = Beats.move(t, LOOKS_IN - 4, LOOKS_IN + 10, Ease.SMOOTH) * (1 - Beats.move(t, LOOKS_BACK - 2, LOOKS_BACK + 12, Ease.SMOOTH));
        return facing - 105 * in;
    }

    private static float yaw(Vec3 from, Vec3 to) { return (float) (Mth.atan2(-(to.x - from.x), to.z - from.z) * Mth.RAD_TO_DEG); }

    /**
     * Where traveller {@code i} of {@code n} stands for it, whoever holds the moment first: a loose half ring down the
     * avenue from where he stops, near enough to be looked in the eye and out of his sword's reach.
     */
    public static Vec3 watching(int i, int n) {
        double angle = Math.toRadians(-6 + (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * 19 + (n % 2 == 0 ? 9 : 0)), r = 6.6 + (i % 3) * 0.6;
        Vec3 from = stands();
        return new Vec3(from.x + Math.sin(-angle) * r, ROAD, from.z + Math.cos(angle) * r);
    }

    // ------------------------------------------------------------------
    // The blade
    // ------------------------------------------------------------------

    /** The blade's line once it is out of Peter: a tick, how far up from level and how far round to his right (degrees). */
    private record Line(float t, float up, float right, Ease ease) {}
    private static final Line[] LINES = {
            new Line(FREE, 12, 0, Ease.SMOOTH),
            // The point sinks beside him while he watches Peter fall.
            new Line(FREE + 9, -28, 24, Ease.SMOOTH), new Line(RAISE, -32, 20, Ease.SMOOTH),
            // Laid across in front of his eyes, and drawn back over the far shoulder.
            new Line(RAISE + 11, 8, -80, Ease.SMOOTH), new Line(FLICK - 6, 10, -84, Ease.SMOOTH), new Line(FLICK, 26, -104, Ease.SMOOTH),
            // Down and out to his right in two ticks, and stopped dead.
            new Line(FLICKED, -30, 66, Ease.DRIVE), new Line(FLICK + 5, -38, 92, Ease.SNAP), new Line(FLICK + 15, -36, 74, Ease.SMOOTH),
            new Line(NEW + 8, -54, 32, Ease.SMOOTH), new Line(HOLDING + 10, -56, 26, Ease.SMOOTH), new Line(GUARD - 8, -34, 30, Ease.SMOOTH),
            // Up between him and them.
            new Line(GUARD + 3, 56, -8, Ease.SNAP), new Line(GUARD + 9, 50, -4, Ease.SMOOTH)};

    /** The way the blade points from his palm at {@code t}, from {@link #FREE} on (before that it lies through Peter). */
    public static Vec3 blade(float t) {
        Line last = LINES[LINES.length - 1];
        float up = last.up, right = last.right;
        for (int i = 1; i < LINES.length; i++) {
            Line to = LINES[i], from = LINES[i - 1];
            if (t >= to.t) continue;
            float k = Beats.move(t, from.t, to.t, to.ease);
            up = Mth.lerp(k, from.up, to.up);
            right = Mth.lerp(k, from.right, to.right);
            break;
        }
        double round = Math.toRadians(yaw(t) + right), rise = Math.toRadians(up);
        return new Vec3(-Math.sin(round) * Math.cos(rise), Math.sin(rise), Math.cos(round) * Math.cos(rise));
    }

    /** About where his palm is at {@code t}, for when nobody has drawn him yet. */
    public static Vec3 palm(float t) {
        double y = Math.toRadians(yaw(t));
        return sylar(t).add(-Math.cos(y) * 0.38 - Math.sin(y) * 0.35, 1.05, -Math.sin(y) * 0.38 + Math.cos(y) * 0.35);
    }

    // ------------------------------------------------------------------
    // The film
    // ------------------------------------------------------------------

    /** Which shot is on at {@code t}. */
    public static int shot(float t) {
        int shot = 0;
        while (shot + 1 < SHOTS.length && t >= SHOTS[shot + 1]) shot++;
        return shot;
    }

    /** The shot at {@code t}: where the camera is and what it looks at, or null once the film is over. */
    public static Vec3[] camera(float t) {
        if (t < 0 || t >= END) return null;
        int shot = shot(t);
        float k = Beats.move(t, SHOTS[shot], shot + 1 < SHOTS.length ? SHOTS[shot + 1] : END, Ease.SMOOTH);
        Vec3 b = breach(), s = stab(), end = stands();
        return switch (shot) {
            // Low in the road beside the breach, up past the point of the blade and Peter's face, at him.
            case 0 -> new Vec3[] {b.add(-1.8, 0.55, 0.5).lerp(b.add(-1.6, 0.7, 0.15), k), s.add(0, 1.3, 0.75)};
            // Over Peter's shoulder, close on him.
            case 1 -> new Vec3[] {s.add(-1.75, 1.95, 1.75).lerp(s.add(-1.5, 1.8, 1.4), k), s.add(0, 1.38, 0)};
            // From over the far side of the road, clear of its lamps: everything stopped, and only he turns his head.
            case 2 -> new Vec3[] {b.add(-3.9, 4.3, 2.1).lerp(b.add(-3.7, 3.5, 1.6), k), s.add(0.2, 1.05, 0.7)};
            // Side on: the blade comes back out of Peter.
            case 3 -> new Vec3[] {s.add(-3.0, 1.35, 0.2).lerp(s.add(-2.7, 1.15, 0.45), k), s.add(0, 1.0, 0.4)};
            // Low in front of him, on the side the blood goes.
            case 4 -> new Vec3[] {s.add(-2.4, 0.75, 1.9).lerp(s.add(-2.15, 0.85, 1.6), k), s.add(-0.25, 1.2, -0.5)};
            // Close, through the drops hanging where they stopped.
            case 5 -> new Vec3[] {s.add(-1.95, 1.4, 1.3).lerp(s.add(-1.75, 1.45, 1.05), k), s.add(-0.05, 1.42, -0.55)};
            // Ahead of him down the avenue as he comes round.
            case 6 -> new Vec3[] {end.add(1.3, 0.9, 2.6).lerp(end.add(1.9, 1.15, 3.2), k), sylar(t).add(0, 1.2, 0)};
            // Between him and the breach: his face as he looks into it, and past him, everyone.
            case 7 -> new Vec3[] {end.add(1.25, 1.75, -2.0).lerp(end.add(1.05, 1.7, -1.75), k), end.add(0.35, 1.2, 2.2)};
            // Low on him as it comes up.
            default -> new Vec3[] {end.add(-1.15, 0.75, 2.7).lerp(end.add(-0.85, 0.7, 2.1), k), end.add(0, 1.3, 0)};
        };
    }
}
