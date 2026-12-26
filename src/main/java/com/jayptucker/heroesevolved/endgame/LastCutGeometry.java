package com.jayptucker.heroesevolved.endgame;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The last cut (docs/the-living-seal.md, "His death and the black hole"): the moment Sylar falls, the Space-Time owner
 * (or, with none here, whoever struck last) blinks in front of him and runs him through, face to face. He takes hold of
 * the blade; it glows red and bursts off the hilt, throwing them back with its shards in them; and he cracks. Then his
 * last words ({@link EndGeometry#WORDS_TICKS}) and his hole, as before.
 *
 * <p>Its beats and places, read by the server ({@link LastCut}, {@link EndBattle}) and by the drawing (the film's shots,
 * the blade's heat and burst, the wounds, the gestures in {@link LastCutMotion}), so the body, the light and the server
 * land on the same tick. Ticks count from the killing blow.</p>
 *
 * <p>With anyone else here, a scene of its own is let in at {@link #TEND_AT} for {@link #TEND} ticks: they run to the one
 * the burst threw, see to them, and look round to Peter and Claire. Every beat from there on is on the cut's own clock,
 * {@link #cut}, which stands still through that scene, so they are the same numbers with or without it.</p>
 */
public final class LastCutGeometry {
    private LastCutGeometry() {}

    /** The stabber folds out of where they stand, and into the spot before him. */
    public static final int BLINK_OUT = 14, BLINK_IN = 18;
    /** The thrust lands: three ticks after they appear, coiled. */
    public static final int THRUST = 21;
    /** He looks down at the blade, takes hold of it, and it begins to heat. */
    public static final int LOOK_DOWN = 38, GRAB = 50, HEAT = 56;
    /** It bursts off the hilt. */
    public static final int BLAST = 96;
    /**
     * The burst is in slow motion ("the sword exploding and the space-time user being blown back ... in slow-mo too just
     * for a few seconds"): from the flash itself everything goes at {@link ReckoningGeometry#SLOWEST} of its pace for
     * {@link #SLOW_HOLD} ticks, and is back to its own over {@link #SLOW_OUT} more, as they come down. It holds
     * everything back by {@link #HELD_BACK} ticks in all, a whole number.
     */
    public static final int SLOW_HOLD = 45, SLOW_OUT = 15, HELD_BACK = 42;
    /** At their own pace, after the burst: how long the throw is in the air, and when they have slid to a stop. */
    public static final int AIRBORNE = 13, SLID = 27;
    /** On the film's clock: the stabber's shoulders hit the ground, and they lie still. */
    public static final int LANDED = BLAST + 54, STOPPED = BLAST + SLID + HELD_BACK;

    /**
     * Whoever else is here: they start toward them as they land, and from {@link #TEND_AT}, for {@link #TEND} ticks, the
     * film is theirs. Into it: {@link #RAISE}, they get them up; {@link #TURN}, everyone looks round.
     */
    public static final int RUN = LANDED, TEND_AT = STOPPED + 7, TEND = 118, RAISE = 60, TURN = 90;
    /** How long getting up takes, off their back and onto one knee. */
    public static final int RISEN = 26;

    // From here on the cut's own clock (cut).

    /** He cracks: from {@link #CRACK}, light all through him by {@link #CRACKED}, down on one knee by {@link #KNELT}. */
    public static final int CRACK = TEND_AT + 4, CRACKED = CRACK + 40, KNELT = CRACK + 52;
    /** With nobody to help them, they push themselves up from here, while the lens is on him, and are on one knee by the second. */
    public static final int GETS_UP = CRACK + 22, WOUNDED = GETS_UP + RISEN;
    /** Then Peter and Claire speak, or his last words begin: time for Peter to have caught him and them to have walked up ({@link GripGeometry}). */
    public static final int CUT_TICKS = KNELT + 28;

    /**
     * The cut's own clock at {@code t} on the film's: the same until {@link #TEND_AT}, held there for {@code held} ticks (the others seeing to the one it threw,
     * and then the parting: {@link PartingGeometry}), and that far behind ever after.
     */
    public static float cut(float t, int held) { return t < TEND_AT ? t : Math.max(TEND_AT, t - held); }
    public static int cut(int t, int held) { return t < TEND_AT ? t : Math.max(TEND_AT, t - held); }
    /** How far Peter and Claire have turned from him to the one he threw at {@code t} on the film's clock, 0 to 1: they mind them as long as the others see to them. */
    public static float minding(float t, int tend) {
        if (tend <= 0) return 0;
        float to = Mth.clamp((t - LANDED) / 12, 0, 1), back = Mth.clamp((t - TEND_AT - tend - 7) / 11, 0, 1);
        return to * to * (3 - 2 * to) * (1 - back * back * (3 - 2 * back));
    }
    /** When the one the burst threw starts to get up, on the film's clock: helped, if anyone is here to; else by themselves, with whoever they will be looking on ({@link PartingGeometry}: {@code parting}, how long that is). */
    public static int rises(int tend, int parting) { return tend > 0 ? TEND_AT + RAISE : parting > 0 ? TEND_AT + 10 : GETS_UP; }

    /** How many ticks the burst's slow motion has held everything back by at {@code t}: 0 before it, all of it ever after. */
    public static float lost(float t) {
        float x = t - BLAST;
        if (x <= 0) return 0;
        float out = Mth.clamp(x - SLOW_HOLD, 0, SLOW_OUT);
        return (1 - ReckoningGeometry.SLOWEST) * (Math.min(x, SLOW_HOLD) + out - out * out / (2 * SLOW_OUT));
    }

    /** How long since the burst everything has moved through at {@code t}, below 0 before it. */
    public static float burst(float t) { return t - lost(t) - BLAST; }

    /**
     * With his last strength he pulls everyone here to the island's heart as the film begins: he comes out of the air
     * {@link #DROP} blocks over his mark and is on his feet by {@link #DOWN}, and what brought them there is drawn until
     * {@link #GATHERED}.
     */
    public static final int DOWN = 12, GATHERED = 18;
    public static final double DROP = 2;
    /** Where he is {@code t} ticks in, coming down onto his mark at {@code ground}. The film moves him by it too. */
    public static Vec3 arriving(Vec3 ground, float t) {
        float k = Mth.clamp(t / DOWN, 0, 1);
        return ground.add(0, DROP * (1 - k * k), 0);
    }
    /** How far from the exact middle he may stand (the exit portal's pillar fills that), and the rough size of the stage. */
    public static final double[] HEART = {9, 10, 11, 12, 8};
    /**
     * Where the watching are set down: rows out from him, between the stabber's way and Peter's and Claire's, far enough
     * from where the burst throws the stabber to have to run to them.
     */
    private static final double ROW = 6.3, ROWS = 1.8, APART = 1.7, FROM = Math.toRadians(40), TO = Math.toRadians(57);

    /**
     * The {@code slot}th mark for the watching, before him along {@code facing} and off to the side {@code to}: clear of
     * the way the stabber is thrown, of Peter's and Claire's marks, and of the lens (which keeps to the other side).
     */
    public static Vec3 gathered(int slot, Vec3 sylar, Vec3 facing, Vec3 to) {
        double radius = ROW;
        for (int n = row(radius); slot >= n; n = row(radius)) { slot -= n; radius += ROWS; }
        double angle = FROM + slot * APART / radius;
        return sylar.add(facing.scale(Math.cos(angle) * radius)).add(to.scale(Math.sin(angle) * radius));
    }

    /** How many stand in the row {@code radius} out. */
    private static int row(double radius) { return (int) ((TO - FROM) * radius / APART) + 1; }

    /** Centre to centre, how far before him the stabber stands: far enough that steel shows between his chest and the guard. */
    public static final double FRONT = 1.35;
    /** How far the middle of the grip is ahead of the stabber's middle in the thrust, and how long the blade is from there. */
    public static final double REACH = .62, BLADE = 1.2;
    /** The grip's height above the feet, and how steeply the blade rises from it into his chest, in degrees. */
    public static final double HILT_Y = 1.0, RISE = 12;
    /** How far back along its own line the blade starts the thrust from. */
    public static final double DRAWN_BACK = .45;
    /**
     * How far the burst throws the stabber, at most (less where the island ends), how much of that they slide on their
     * back (less where the ground isn't level), how high the throw carries them, and how high they bounce as they hit.
     */
    public static final double THROWN = 8, SKID = 2.5, THROWN_UP = 1.25, BOUNCE = .16;

    /** Where the stabber stands: before him along {@code facing} (flat, from him toward them). */
    public static Vec3 front(Vec3 sylar, Vec3 facing) { return sylar.add(facing.scale(FRONT)); }

    /** The middle of the grip in the thrust, for him standing at {@code sylar}. */
    public static Vec3 hilt(Vec3 sylar, Vec3 facing) { return sylar.add(facing.scale(FRONT - REACH)).add(0, HILT_Y, 0); }

    /** The way the blade runs from the fists: at him, rising a little. */
    public static Vec3 along(Vec3 facing) {
        double up = Math.toRadians(RISE);
        return facing.scale(-Math.cos(up)).add(0, Math.sin(up), 0);
    }

    /** The middle of the grip at {@code t}: until the thrust it is drawn back along the blade. */
    public static Vec3 grip(Vec3 sylar, Vec3 facing, float t) { return hilt(sylar, facing).subtract(along(facing).scale(DRAWN_BACK * (1 - driven(t)))); }

    /** The middle of a fist on that grip: the leading hand just behind the guard (which shows ahead of it), the other behind that, over the pommel. */
    public static Vec3 fist(Vec3 grip, Vec3 facing, boolean leading) { return grip.add(along(facing).scale(leading ? .045 : -.165)); }

    /** The point, out through his back. */
    public static Vec3 tip(Vec3 sylar, Vec3 facing) { return hilt(sylar, facing).add(along(facing).scale(BLADE)); }

    /** Where the blade breaks: just off the guard. */
    public static Vec3 snap(Vec3 sylar, Vec3 facing) { return hilt(sylar, facing).add(along(facing).scale(.16)); }

    /** How far the blade has gone in at {@code t}: drawn back until the thrust, through him by it. */
    public static float driven(float t) {
        if (t < THRUST - 2) return 0;
        float k = Mth.clamp((t - (THRUST - 2)) / 2F, 0, 1);
        return 1 - (1 - k) * (1 - k) * (1 - k);
    }

    /** How hot the blade is at {@code t}: dull until he grips it, then red, then white as it bursts. */
    public static float heat(float t) {
        float k = Mth.clamp((t - HEAT) / (float) (BLAST - HEAT), 0, 1);
        return k * k * (1.6F - .6F * k);
    }

    /** How far through him the cracks have run at {@code t}, 0 to 1. */
    public static float cracked(float t) {
        float k = Mth.clamp((t - CRACK) / (float) (CRACKED - CRACK), 0, 1);
        return k * k * (3 - 2 * k);
    }

    /** How much of its pace the throw keeps, a tick: so it comes down about as fast as the slide begins. */
    private static final double DRAG = .97;

    /**
     * Where the throw has the stabber's feet at {@code t}: off the blade at {@code front}, up and over, down at
     * {@code down}, and sliding from there to a stop at {@code land}. Their game moves them by it, not by a push:
     * nobody's own fall can be slowed down.
     */
    public static Vec3 thrown(Vec3 front, Vec3 down, Vec3 land, float t) {
        float age = burst(t);
        return age > AIRBORNE ? slid(down, land, age - AIRBORNE) : flown(front, down, age);
    }

    /** Sliding from where they hit to where they stop, {@code age} ticks after they hit, with one small bounce. */
    public static Vec3 slid(Vec3 down, Vec3 land, float age) {
        double k = Math.min(1, age / (SLID - AIRBORNE)), hop = Math.min(1, age / 5);
        return down.lerp(land, 1 - (1 - k) * (1 - k)).add(0, BOUNCE * 4 * hop * (1 - hop), 0);
    }

    /** In the air from the blade to where they hit, {@code age} ticks of their own after the burst. */
    public static Vec3 flown(Vec3 front, Vec3 down, float age) {
        double k = Math.max(0, age) / AIRBORNE, across = (1 - Math.pow(DRAG, k * AIRBORNE)) / (1 - Math.pow(DRAG, AIRBORNE));
        return new Vec3(Mth.lerp(across, front.x, down.x), Mth.lerp(k, front.y, down.y) + 4 * THROWN_UP * k * (1 - k), Mth.lerp(across, front.z, down.z));
    }

    // ------------------------------------------------------------------
    // Whoever runs to them
    // ------------------------------------------------------------------

    /**
     * Somebody's run to the one the burst threw: who (an entity's id), which place of {@link #beside} is theirs, from
     * where, to where, and when they are there (the film's clock).
     */
    public record Run(int who, int slot, Vec3 from, Vec3 to, int arrive) {}

    /**
     * The places round them as they lie, out past their head and toward Peter's and Claire's side: kneeling at their
     * shoulder, kneeling at their head, then standing over them. Nobody on the side the lens keeps to, or toward him.
     */
    private static final double[][] BESIDE = {{.4, .98}, {1.5, -.05}, {.95, 1.95}, {2.3, 1.1}, {2.25, 2.35}, {2.6, -.6}};
    /** The one at their head comes in to hold them up from behind once they are on their knee. */
    private static final double[] BEHIND = {.92, -.3};
    /** How far a run goes in a tick, about a sprint; and the least and most ticks it takes. */
    private static final double PACE = .27;
    private static final int SHORTEST = 14, LONGEST = 36;

    /** Whether the {@code slot}th to reach them kneels by them, rather than stands over them. */
    public static boolean kneels(int slot) { return slot < 2; }

    /** When the {@code slot}th of them looks round at Peter and Claire (the film's clock): one after another. */
    public static int looks(int slot) { return TEND_AT + TURN + 4 + 4 * (slot % 5); }

    /** And when they look from those two to him, as he starts to crack (the one they came for is slot 0, the first to). */
    public static int looksBack(int slot, int tend) { return CRACK + tend + 5 + 3 * (slot % 5); }

    /** The {@code slot}th place round the one lying at {@code land}. */
    public static Vec3 beside(int slot, Vec3 land, Vec3 facing, Vec3 to) {
        if (slot < BESIDE.length) return land.add(facing.scale(BESIDE[slot][0])).add(to.scale(BESIDE[slot][1]));
        int n = slot - BESIDE.length;
        double angle = Math.toRadians(-8 + 22 * (n % 6)), out = 3.6 + 1.3 * (n / 6);
        return land.add(facing.scale(Math.cos(angle) * out)).add(to.scale(Math.sin(angle) * out));
    }

    /** The run from {@code from} to {@code mark}, the {@code slot}th place. */
    public static Run run(int who, int slot, Vec3 from, Vec3 mark, Vec3 facing, Vec3 to) {
        Vec3 by = by(slot, from, mark, facing, to), at = from;
        double far = 0;
        for (int i = 1; i <= 12; i++) { Vec3 next = curve(from, by, mark, i / 12.0); far += next.distanceTo(at); at = next; }
        return new Run(who, slot, from, mark, RUN + Mth.clamp(Mth.ceil(far / PACE) + 3, SHORTEST, LONGEST));
    }

    /** What the run bends by: straight in, or round past whoever is at their shoulder, for a place on the far side of them. */
    private static Vec3 by(int slot, Vec3 from, Vec3 mark, Vec3 facing, Vec3 to) {
        return slot % 2 == 0 ? from.lerp(mark, .5) : mark.add(to.scale(2.3)).add(facing.scale(.5));
    }

    private static Vec3 curve(Vec3 a, Vec3 b, Vec3 c, double k) { return a.lerp(b, k).lerp(b.lerp(c, k), k); }

    /** Where {@code run} has them at {@code t} on the film's clock (at its ends' heights: whoever draws it keeps them on the ground). */
    public static Vec3 running(Run run, Vec3 land, Vec3 facing, Vec3 to, float t) {
        double x = Mth.clamp((t - RUN) / (double) (run.arrive - RUN), 0, 1), edge = .2, k;
        // Up to a sprint, along at it, and down out of it.
        if (x < edge) k = x * x / (2 * edge * (1 - edge));
        else if (x > 1 - edge) k = 1 - (1 - x) * (1 - x) / (2 * edge * (1 - edge));
        else k = (x - edge / 2) / (1 - edge);
        Vec3 at = curve(run.from, by(run.slot, run.from, run.to, facing, to), run.to, k);
        if (run.slot != 1 || t <= TEND_AT + RAISE) return at;
        float up = Mth.clamp((t - TEND_AT - RAISE) / RISEN, 0, 1);
        Vec3 behind = land.add(facing.scale(BEHIND[0])).add(to.scale(BEHIND[1]));
        return at.lerp(new Vec3(behind.x, at.y, behind.z), up * up * (3 - 2 * up));
    }

    /** A flat unit vector from {@code from} to {@code to}, or {@code fallback} when they stand on each other. */
    public static Vec3 facing(Vec3 from, Vec3 to, Vec3 fallback) {
        Vec3 d = new Vec3(to.x - from.x, 0, to.z - from.z);
        if (d.lengthSqr() < 1e-4) d = new Vec3(fallback.x, 0, fallback.z);
        if (d.lengthSqr() < 1e-4) d = new Vec3(0, 0, 1);
        return d.normalize();
    }

    /** The yaw (degrees, Minecraft's) that looks along {@code dir}. */
    public static float yaw(Vec3 dir) { return (float) (Mth.atan2(-dir.x, dir.z) * Mth.RAD_TO_DEG); }
}
