package com.jayptucker.heroesevolved.endgame;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * The ending that nearly happened (docs/the-living-seal.md, "The ending that is undone"): how Sylar's death begins, beaten
 * down to his last strength or with everyone out of lives. All of them are on him; he takes hold of every one of them at
 * once and throws them the length of the island, whoever can stop time the furthest, nearly off it. He swears to do what Ted
 * Sprague did, and does it: they watch the whole island burn, and everyone on it, and stop time with the fire a step
 * away. Then Hiro's sword comes out; it isn't the first time ({@link TriesGeometry}: two thousand, four hundred and seventy-three of
 * them end here), and then it is the last: all of it runs backwards to the moment he had them in his hand. This time there is
 * a blade through his back: their own, later self's, who tells them to finish it, and stays until it is ({@link PartingGeometry}).
 * From there it is the last cut, beat for beat.
 *
 * <p>Read by the server ({@link Undone}), the film ({@code client/hole/UndoneFilm}, {@code UndoneLens}), the bodies
 * ({@link UndoneMotion}, {@code story/actor/UndoneActors}) and the drawing ({@code setpiece/UndoneArt}). Its beats count
 * from when he brings them there ({@code u}); the last cut's own clock starts at {@link #LEAD} on it. Everything seen before
 * they go back is a function of the scene's own time ({@link #scene}), which stands still when they stop it and runs
 * backwards when they turn it back, so the way back is the way there.</p>
 */
public final class UndoneGeometry {
    private UndoneGeometry() {}

    /** What this adds before the last cut's clock starts. */
    public static final int LEAD = 1244;

    // ------------------------------------------------------------------ as it happened first (the scene's time)

    /** All of them are on him by here; with everyone out of lives they get up off their knees first, one last time. */
    public static final int UPON = 14, RISES = 6, UPON_LATE = 42;
    /** Each of them lands a blow every this many ticks, this far into it. */
    public static final int BLOW = 13, LANDS = 6;
    /** He takes hold of them all; they are off the ground; and as high as they go. */
    public static final int GRAB = 64, HOIST = 67, HELD = 86;
    /** He throws them. */
    public static final int THROW = 106;
    /** He has it in him to shout; he begins to glow; and the waves of it come off him, one after another. */
    public static final int SHOUT = 184, GLOW = 222, WAVE = 256, EVERY = 13, WAVES = 5;
    /** He goes off. */
    public static final int BLAST = 322;
    /** From there everything goes at this much of its pace, slowed over the first few ticks. */
    public static final float PACE = .15F, SLOWS = 7;
    /** It is near enough to whoever is watching for what they wear to burn on them; and it has had all of that it gets. */
    public static final int SEARS = BLAST + 126, SEARED = BLAST + 166;
    /** They stop time. */
    public static final int STOP = 502;

    // ------------------------------------------------------------------ with time stopped, and back (the film's own clock)

    /**
     * They see what they have done, and what they haven't; they say it; the sword comes out; it all begins to run back. Between those
     * last two is every other time they have tried ({@link TriesGeometry}): time stands still all through it.
     */
    public static final int SAYS = 524, DRAWS = 552, REWIND = 1092;
    /** They are gone out of it: back there; and it has all run back to him having hold of them ({@link #ANEW} in the scene). */
    public static final int LEAVES = 1096, RETURN = 1140, ANEW = 92;
    /** This time somebody is behind him; the blade is through him; and he lets go of them. */
    public static final int ARRIVES = 1152, STABS = 1159, DROPS = 1162;
    /** How long they take to come down out of it. */
    public static final int FALLS = 7;
    /** What the one behind him shouts past him; they pull the blade out of him, stepping back; and it is out. (They stay: {@link PartingGeometry}.) */
    public static final int CALLS = 1186, PULLS = 1216, CLEAR = 1225;
    /** They get up: whoever that was, and the rest of them. */
    public static final int STANDS = 1200, OTHERS = 1212;
    /** And the sword comes out: the same one, for the first time. */
    public static final int TAKES = 1236;

    /** One of them: who (an entity's id); where they strike him from; the ground he has them over; and where they come down and lie, thrown. */
    public record Part(int who, Vec3 spot, Vec3 mark, Vec3 land, Vec3 rest) {}

    /** All of them, whoever stops time first ({@code witness}: they are the one who runs him through); {@code down}: they begin it on their knees. */
    public record Scene(List<Part> parts, boolean down) {
        public static final Scene NONE = new Scene(List.of(), false);
        public boolean plays() { return !parts.isEmpty(); }
        public Part of(int who) { for (Part p : parts) if (p.who == who) return p; return null; }
        public Part witness() { return parts.isEmpty() ? null : parts.getFirst(); }
        /** When they are on him. */
        public int upon() { return down ? UPON_LATE : UPON; }
    }

    /** The scene's own time at {@code u}: with it until they stop it, still, back to {@link #ANEW}, and on from there. */
    public static float scene(float u) {
        if (u <= STOP) return u;
        if (u <= REWIND) return STOP;
        if (u >= RETURN) return ANEW + u - RETURN;
        float k = (u - REWIND) / (RETURN - REWIND), e = k < .5F ? 2 * k * k : 1 - 2 * (1 - k) * (1 - k);
        return Mth.lerp(e, STOP, ANEW);
    }

    /** Whether, at {@code u}, it is the second time round. */
    public static boolean again(float u) { return u >= RETURN; }

    /** How long everything has moved through at {@code s} of the scene's time: slower than it by far, once he goes off. */
    public static float moved(float s) {
        float x = s - BLAST;
        if (x <= 0) return s;
        float in = Math.min(x, SLOWS);
        // Down to its pace over the first ticks, then at it.
        return BLAST + in - (1 - PACE) * in * in / (2 * SLOWS) + PACE * Math.max(0, x - SLOWS);
    }

    // ------------------------------------------------------------------ where they are

    /** How far off the ground he holds {@code who}: no two the same. */
    public static double high(int who) { return 1.45 + .5 * Mth.positiveModulo(who * .618034, 1); }

    /** How far off the ground {@code who} is, {@code s} into the scene, for as long as he has them. */
    public static double up(int who, float s) {
        double k = Mth.clamp((s - HOIST) / (HELD - HOIST), 0, 1), high = high(who), still = Mth.clamp((s - HELD) / 12, 0, 1);
        if (k <= 0) return 0;
        // Snatched up, a little past where they will hang, and back down onto it; then only their own struggling moves them.
        return high * (1 - Math.pow(1 - k, 3)) + .2 * Math.sin(Math.PI * k) * k + .05 * still * Math.sin(s * .17 + who);
    }

    /** How long {@code p} is in the air, thrown; how long they roll or slide; and so when they come down and lie still. */
    public static float air(Part p) { return (float) Mth.clamp(9 + .45 * p.land.subtract(p.mark).horizontalDistance(), 10, 27); }
    public static float roll(Part p) { return (float) Mth.clamp(7 + 2.1 * p.rest.subtract(p.land).horizontalDistance(), 10, 34); }
    public static float touches(Part p) { return THROW + air(p); }
    public static float lies(Part p) { return touches(p) + roll(p); }

    /** Where {@code p}'s feet are at {@code u}, on the flat between the places the server found ground at (the film keeps a roll on it). */
    public static Vec3 at(Scene scene, Part p, Vec3 him, float u) {
        float s = scene(u);
        if (again(u)) {
            double k = Mth.clamp((u - DROPS) / FALLS, 0, 1);
            return p.mark.add(0, up(p.who, s) * (1 - k * k), 0);
        }
        Vec3 out = LastCutGeometry.facing(him, p.spot, new Vec3(0, 0, 1));
        if (s < GRAB) {
            int upon = scene.upon();
            float from = upon - (scene.down ? 15 : 14), k = Mth.clamp((s - from) / (upon - from), 0, 1);
            k = k * k * (3 - 2 * k);
            // In behind each blow, and back off it.
            double lunge = s < upon ? 0 : .34 * blow(p, s) * Mth.clamp((s - upon) / 6, 0, 1);
            return p.spot.add(out.scale(4.6 * (1 - k) + .3 - lunge));
        }
        if (s < THROW) {
            // Off him, and out to where he wants them.
            float k = Mth.clamp((s - GRAB) / (HELD - 6 - GRAB), 0, 1);
            Vec3 way = p.spot.add(out.scale(.3)).lerp(p.mark, 1 - Math.pow(1 - k, 3));
            return way.add(0, up(p.who, s), 0);
        }
        float air = air(p), x = s - THROW;
        Vec3 from = p.mark.add(0, up(p.who, THROW), 0);
        if (x < air) {
            double k = x / air, over = 1 - Math.pow(1 - k, 1.35), far = p.land.subtract(p.mark).horizontalDistance();
            return new Vec3(Mth.lerp(over, from.x, p.land.x), Mth.lerp(k, from.y, p.land.y) + 4 * (.7 + .085 * far) * k * (1 - k), Mth.lerp(over, from.z, p.land.z));
        }
        double k = Mth.clamp((x - air) / roll(p), 0, 1);
        return p.land.lerp(p.rest, 1 - Math.pow(1 - k, 2.1)).add(0, hop(x - air, air), 0);
    }

    /** How far off the ground a body bounces, {@code x} ticks after it first hits it: harder the further it was thrown. */
    private static double hop(float x, float air) {
        double most = .06 * air - .35;
        if (most <= 0) return 0;
        // Twice, the second time half as high.
        if (x < 9) return most * 4 * (x / 9) * (1 - x / 9);
        if (x < 15) return .42 * most * 4 * ((x - 9) / 6) * (1 - (x - 9) / 6);
        return 0;
    }

    /** How far into him {@code p}'s blow is at {@code s}, 0 to 1 as it lands. */
    public static double blow(Part p, float s) {
        double at = Mth.positiveModulo(s - lag(p), BLOW), k = at < LANDS ? at / LANDS : 1 - (at - LANDS) / (BLOW - LANDS);
        return k * k * (3 - 2 * k);
    }
    /** No two of them strike together. */
    public static float lag(Part p) { return Mth.positiveModulo(p.who * 5, BLOW); }

    /** Rows of them before him, off to the side Peter and Claire are on: out from him, and from and to which angle off his front. */
    private static final double[][] ROWS = {{5.4, 33, 72}, {7.3, 29, 70}, {12, 24, 66}, {14, 22, 64}};
    private static final double APART = 1.7;

    /** The {@code slot}th mark he has one of them over, the nearest first: an arc before him, clear of the way the one who runs him through is thrown later. */
    public static Vec3 mark(int slot, Vec3 sylar, Vec3 facing, Vec3 to) {
        int row = 0;
        while (row < ROWS.length - 1 && slot >= in(row)) slot -= in(row++);
        double radius = ROWS[row][0] + (slot / in(row)) * 2, angle = Math.toRadians(ROWS[row][1]) + (slot % in(row)) * APART / radius;
        return sylar.add(facing.scale(Math.cos(angle) * radius)).add(to.scale(Math.sin(angle) * radius));
    }
    private static int in(int row) { return (int) (Math.toRadians(ROWS[row][2] - ROWS[row][1]) * ROWS[row][0] / APART) + 1; }

    /** Where the {@code i}th of {@code n} of them strikes him from: all round him, whoever will stop time face to face with him. */
    public static Vec3 spot(int i, int n, Vec3 sylar, Vec3 facing) {
        // (Eight at most can get at him at once: the rest are a step behind them.)
        int ring = i / 8, round = Math.min(8, n - ring * 8);
        double angle = Math.TAU * (i % 8) / Math.max(1, round) + .39 * ring, r = 1.75 + 1.5 * ring;
        return sylar.add(facing.yRot((float) angle).scale(r));
    }

    /** The way he faces while he has them: the middle of them all; {@code facing} with none. */
    public static Vec3 toward(Scene scene, Vec3 sylar, Vec3 facing) {
        Vec3 sum = Vec3.ZERO;
        for (Part p : scene.parts) sum = sum.add(LastCutGeometry.facing(sylar, p.mark, facing));
        return LastCutGeometry.facing(Vec3.ZERO, sum, facing);
    }

    /** The way he faces, {@code u} into it: whoever runs him through later, all of them, the way he threw that one; and to them again. */
    public static float yaw(Scene scene, Vec3 him, Vec3 facing, float u) {
        float front = LastCutGeometry.yaw(facing), all = LastCutGeometry.yaw(toward(scene, him, facing));
        float s = scene(u);
        if (again(u)) return Mth.rotLerp(ease(u, STANDS, TAKES + 4), all, front);
        Part w = scene.witness();
        float thrown = w == null ? all : LastCutGeometry.yaw(LastCutGeometry.facing(him, w.rest, facing));
        return Mth.rotLerp(ease(s, THROW + 8, THROW + 44), Mth.rotLerp(ease(s, GRAB - 2, GRAB + 8), front, all), thrown);
    }

    /** The way from him to the one behind him: {@link LastCutGeometry#front} and the rest of the thrust's places work from it as they do from the one before him. */
    public static Vec3 behind(Scene scene, Vec3 him, Vec3 facing) { return toward(scene, him, facing).reverse(); }
    /** The thrust's own clock (LastCutGeometry.THRUST is the moment it lands) for the one behind him: and back down it as they pull the blade out. */
    public static float thrust(float u) {
        if (u >= PULLS) return Math.max(LastCutGeometry.THRUST - 2, LastCutGeometry.THRUST - 2.2F * (u - PULLS) / (CLEAR - 3 - PULLS));
        return Math.min(LastCutGeometry.THRUST + u - STABS, LastCutGeometry.LOOK_DOWN);
    }

    // ------------------------------------------------------------------ what comes out of him

    /** The {@code i}th wave's reach at {@code s}, in blocks, or below 0 before it. */
    public static float wave(int i, float s) {
        float x = s - WAVE - i * EVERY;
        return x < 0 ? -1 : .8F + 1.15F * x + .012F * x * x;
    }

    /** How brightly he burns, 0 to 1, up to when he goes. */
    public static float glow(float s) { return ease(s, GLOW, BLAST) * .75F + .25F * ease(s, BLAST - 16, BLAST); }

    /** How far off the one who watches it all is lying. */
    public static double far(Scene scene, Vec3 him) { return scene.plays() ? Math.max(9, scene.witness().rest.subtract(him).horizontalDistance()) : 40; }

    /** The front of it: ticks of the scene after he goes, and how far out it has got; it is a step from the one watching as they stop it. */
    private static final float[] WHEN = {0, 5, 48, 98, 134, STOP - BLAST}, OUT = {.5F, 3, 5.2F, 11.6F, 19};
    /** How near it is to them when it stops. */
    public static final float SHORT = 3.1F;

    /** How far out it is at {@code s}, in blocks, with the one who watches {@code far} off; 0 before he goes. */
    public static float front(float s, double far) {
        float x = s - BLAST;
        if (x <= 0) return 0;
        float last = (float) far - SHORT, less = less(far);
        int i = 0;
        while (i < WHEN.length - 2 && x > WHEN[i + 1]) i++;
        float k = (x - WHEN[i]) / (WHEN[i + 1] - WHEN[i]), a = out(i, less, last), b = out(i + 1, less, last), span = WHEN[i + 1] - WHEN[i];
        // A curve through all of them, that never stops on one.
        float in = slope(i, less, last) * span, out = slope(i + 1, less, last) * span, k2 = k * k, k3 = k2 * k;
        return (2 * k3 - 3 * k2 + 1) * a + (k3 - 2 * k2 + k) * in + (3 * k2 - 2 * k3) * b + (k3 - k2) * out;
    }
    private static float out(int i, float less, float last) { return i >= OUT.length ? last : OUT[i] * less; }
    private static float slope(int i, float less, float last) {
        if (i == 0) return .6F * less;
        // (Quick at the end: it comes at them.)
        if (i == WHEN.length - 1) return (last - out(i - 1, less, last)) / (WHEN[i] - WHEN[i - 1]) * 1.3F;
        return (out(i + 1, less, last) - out(i - 1, less, last)) / (WHEN[i + 1] - WHEN[i - 1]);
    }
    /** A smaller island has everyone nearer, and the front with them. */
    public static float less(double far) { return (float) Math.min(1, (far - SHORT) / 27); }

    /** How near it has come to burn, how near it has them down to the bone, and that it has them. */
    private static final float BURNS = 5.2F, BONE = 1.5F;
    /** How far gone {@code p} is at {@code s}: 0 whole, 1 down to the bone, 2 when it is over them. */
    public static float burnt(Scene scene, Part p, Vec3 him, float s) {
        if (s <= BLAST) return 0;
        double far = far(scene, him), off = p.rest.subtract(him).horizontalDistance() - front(s, far);
        if (p == scene.witness()) return 0;
        float less = less(far), burns = BURNS * less, bone = BONE * less;
        return off > bone ? (float) Mth.clamp((burns - off) / (burns - bone), 0, 1) : 1 + (float) Mth.clamp((bone - off) / bone, 0, 1);
    }

    /** How much of what the one who watches wears has burnt, 0 to 1 (1: all of it that will, part of every piece), {@code s} into the scene. */
    public static float seared(float s) { return Mth.clamp((s - SEARS) / (SEARED - SEARS), 0, 1); }

    public static float ease(float at, float from, float to) {
        float k = Mth.clamp((at - from) / (to - from), 0, 1);
        return k * k * (3 - 2 * k);
    }
}
