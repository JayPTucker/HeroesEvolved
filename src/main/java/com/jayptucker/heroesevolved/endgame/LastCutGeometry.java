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
 * land on the same tick. Ticks count from the killing blow; the victory's clock starts at {@code -(CUT_TICKS +
 * WORDS_TICKS)}.</p>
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
    /** At their own pace: how long the throw is in the air, and when they are up on one knee, after the burst. */
    public static final int AIRBORNE = 13, KNEELING = 28;
    /** On the film's clock: the stabber comes down on their back, and is up on one knee. */
    public static final int LANDED = BLAST + 54, WOUNDED = BLAST + KNEELING + HELD_BACK;
    /** He cracks: from {@link #CRACK}, light all through him by {@link #CRACKED}, down on one knee by {@link #KNELT}. */
    public static final int CRACK = BLAST + 20 + HELD_BACK, CRACKED = CRACK + 40, KNELT = CRACK + 52;
    /** Then his last words begin. */
    public static final int CUT_TICKS = KNELT + 8;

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
    /** Where the watching are set down: rows out from him, between the stabber's way and Peter's and Claire's. */
    private static final double ROW = 8.6, ROWS = 1.8, APART = 1.7, FROM = Math.toRadians(22), TO = Math.toRadians(50);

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

    /** Centre to centre, how far before him the stabber stands. */
    public static final double FRONT = 1.2;
    /** How far the fists on the grip are ahead of the stabber's middle in the thrust, and how long the blade is. */
    public static final double REACH = .62, BLADE = 1.2;
    /** The fists' height above the feet, and how steeply the blade rises from them into his chest, in degrees. */
    public static final double HILT_Y = 1.0, RISE = 12;
    /** How far the burst throws the stabber, at most (less where the island ends), and how high the throw carries them. */
    public static final double THROWN = 7, THROWN_UP = 1.25;

    /** Where the stabber stands: before him along {@code facing} (flat, from him toward them). */
    public static Vec3 front(Vec3 sylar, Vec3 facing) { return sylar.add(facing.scale(FRONT)); }

    /** The fists on the grip in the thrust, for him standing at {@code sylar}. */
    public static Vec3 hilt(Vec3 sylar, Vec3 facing) { return sylar.add(facing.scale(FRONT - REACH)).add(0, HILT_Y, 0); }

    /** The way the blade runs from the fists: at him, rising a little. */
    public static Vec3 along(Vec3 facing) {
        double up = Math.toRadians(RISE);
        return facing.scale(-Math.cos(up)).add(0, Math.sin(up), 0);
    }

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

    /**
     * Where the throw has the stabber's feet at {@code t}, from {@code front} to {@code land}: hard off the blade and
     * slowing (a player's own drag, .91 a tick), up and over. Their game moves them by it, not by a push: nobody's own
     * fall can be slowed down.
     */
    public static Vec3 thrown(Vec3 front, Vec3 land, float t) {
        double age = Mth.clamp(burst(t), 0, AIRBORNE), k = age / AIRBORNE;
        double across = (1 - Math.pow(.91, age)) / (1 - Math.pow(.91, AIRBORNE));
        return new Vec3(Mth.lerp(across, front.x, land.x), Mth.lerp(k, front.y, land.y) + 4 * THROWN_UP * k * (1 - k), Mth.lerp(across, front.z, land.z));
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
