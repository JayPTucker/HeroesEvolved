package com.jayptucker.heroesevolved.guynorman;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Guynorman's fight in numbers (docs/guynorman.md): where every blow lands, when, and what it does. The server that fights it
 * ({@link GuyFight}), the drawing ({@code GuyArt}, {@code GuyRenderer}) and the tests all read them here, so a mark fills exactly as
 * the blow under it lands. Lengths are blocks, times ticks from the start of the {@link GuyAct} they belong to.
 */
public final class GuyGeometry {
    private GuyGeometry() {}

    // ---- him
    public static final float HEALTH = 620, PART_TWO = .66F, PART_THREE = .33F, ENDS = .05F;
    /** The power level he is tuned for (combat/BossScaling). */
    public static final int BASELINE = 14;
    public static final float WIDE = 2.8F, TALL = 5.2F;
    public static final float HIT_CAP = .06F, SECOND_CAP = .04F, HIT_FLOOR = 12, NON_PLAYER_CAP = 3, PLAIN = .6F, PIERCE = .3F, HEAVY_SHARE = .05F;
    public static final double FALLOFF_FULL = 24, FALLOFF_NONE = 36;
    /** What a blow does to him while he is open, while his arm is split or dark, and while it lies spent. */
    public static final float OPEN = 1.5F, DOUBLE = 2;
    /** What it costs him, as a share of his health, when his own blade, his yard or his circuit goes off in his arm. */
    public static final float BLADE_COSTS = .05F, YARD_COSTS = .06F, CIRCUIT_COSTS = .05F, FIST_COSTS = .03F;
    /** A power used this long before a blow lands is an answer to it. */
    public static final int DODGE = 8;
    /** How big the arm is as each part begins, and what a split that closes adds to it. */
    public static final float[] SIZES = {.8F, 1, 1.36F};
    public static final float GROWS = .1F, BIGGEST = 1.46F;
    /** What a split that closes gives back of what he has lost. */
    public static final float KNITS = .2F;
    /** Where his health splits the arm: every quarter of it. */
    public static final float[] SPLITS = {.75F, .5F, .25F};
    /** Untouched this long he heals {@link #IDLE_HEAL} of his health a second, no further than his part began. */
    public static final int IDLE = 200;
    public static final float IDLE_HEAL = .05F;
    /** Blocks a tick, by part; the third pulls himself along instead. */
    public static final double[] WALKS = {.11, .13, .11};
    /** How far the fight goes from the middle of its ground, and how long it waits with nobody left in it. */
    public static final double GROUND = 18;
    public static final int EMPTY = 100, CARRIED = 300;

    // ---- the blades
    /** What it takes to break one that is lit, and from when to when in an act that uses one it can be. */
    public static final float BLADE_HEALTH = 25;
    public static final int LIGHTS = 2;

    // ---- it lands twice
    /** How far in front of him he can bring the fist down, from where he stands. */
    public static final double SLAM_NEAR = 2.6, SLAM_FAR = 4.9, SLAM = 2.7;
    public static final float SLAM_HURT = 14, TWICE_HURT = 18;
    public static final int SLAM_FILLS = 2, CLOSES = 14, HANGING = 3;
    /** How long a blow hangs before it comes to nothing by itself, and how long its ground stays broken. */
    public static final int HANGS = 700, BROKEN_GROUND = 160;

    // ---- the long sweep
    public static final double SWEEP_IN = 3, SWEEP_OUT = 6, SWEEP_MID = 4.7, SWEEP_HIGH = 2.1;
    /** Where it begins and ends round him, in radians from the way he faces, to his right. */
    public static final double SWEEP_FROM = 1.5, SWEEP_TO = -1.35;
    public static final int SWEEP_FILLS = 4, SWEEP_STARTS = 27, SWEEP_ENDS = 35, SWEEP_BACK = 6;
    public static final float SWEEP_HURT = 11, WALL_HURT = 3;

    // ---- the yard over your head
    public static final double[][] SLABS = {{6.2, 1.4}, {8.6, -1.2}, {5.6, -3.2}, {9.4, 2.6}, {7.4, 4.6}, {10.8, -3.4}, {4.4, 4.2}, {11.6, .6}};
    public static final double SLAB = 1.6;
    public static final int SLAB_LIFTS = 18, SLAB_CHASES = 44, SLAB_FIRST = 77, SLAB_EVERY = 13, SLAB_STOPS = 12, SLAB_DROPS = 5;
    public static final float SLAB_HURT = 12, YARD_LOOSE = 40;
    /** How much more of his hold on it somebody who moves weight takes off him. */
    public static final float YARD_HEAVY = 3;

    // ---- blades in the ground
    public static final int RODS = 4, ROD_FIRST = 20, ROD_EVERY = 5, ROD_FLIES = 7, CIRCUIT = 92, CIRCUIT_ON = 20;
    public static final double ROD_ROUND = 4.4;
    public static final float CIRCUIT_HURT = 16;

    // ---- the stairs freeze
    public static final int COLD_STARTS = 20, COLD_EVERY = 6, COLD_ROWS = 13, COLD_HOLDS = 60, COLD_SPIKES = 14;
    public static final double COLD_ROW = .9, COLD_HALF = 4;
    public static final float COLD_HURT = 6, SPIKE_HURT = 4;

    // ---- the floor stops
    public static final int PATCHES = 3, PATCH_FILLS = 26, PATCH_HOLDS = 60, PATCH_STRUGGLE = 40, PATCH_LANDS = 78;
    public static final double PATCH = 2.2;

    // ---- the split
    public static final int SPLIT_OPENS = 6, SPLIT_CLOSES = 58, SPLIT_SHUT = 88, WEDGED = 120;
    /** Slowed light on it: it closes at one part in so many of its pace. */
    public static final int SPLIT_SLOWED = 4;

    // ---- the rest
    public static final int SHOVE_LANDS = 10, HURL_LANDS = 30, HAUL_HOLDS = 26, HAUL_FROM = 32, HAUL_TO = 58;
    public static final double SHOVE = 3.4, HURL = 2.2, HAUL = 5;
    public static final float SHOVE_HURT = 6, HURL_HURT = 13;
    /** How long his own fist takes to come back at him. */
    public static final int SENT = 14;

    // ---- the night he comes to town
    /** How far from a door he stands to knock at it, and where to the left of the middle of him its middle is. */
    public static final double DOORSTEP = 2.9;
    /** When each knock lands; how long he takes to get his head down to the gap; when the door is shut again; when the arm is all the way in, and when it has let go of whoever it took hold of. */
    public static final int[] KNOCKS = {16, 26, 36};
    public static final int BENDS = 14, SHUTS = 16, REACHES = 18, HAS = 32, LETS = 52, COUNTS = 6;
    /** What being pulled out through one's own front door does. */
    public static final float PULLS_HURT = 8;
    /** How far from him anybody still is in it that night, and what of his health nobody gets past. */
    public static final double TOWN = 64;
    public static final float TOWN_FLOOR = .7F;

    // ---- the third mast
    /** How far from where he winds the light in he can be fought. */
    public static final double YARD = 24;
    /** When he has it in his hand; when he would have all of it; and how long he forgets it for, after either. */
    public static final int TAKES = 14, WINDS = 260, FORGETS_IT = 220;
    /** How often he has to be made to let go, what it takes each time, and what every point of stamina used at the mast's foot takes off that. */
    public static final int GRIPS = 3;
    public static final float GRIP = 60, PULLS_BACK = .6F;

    /** How far {@code at} is from {@code from} over the ground. */
    public static double flat(Vec3 at, Vec3 from) { return Math.hypot(at.x - from.x, at.z - from.z); }

    /** Where {@code ahead} blocks in front of him and {@code right} to his right is. */
    public static Vec3 ahead(Vec3 him, float yaw, double ahead, double right) { return GuyRig.world(him, yaw, new Vec3(-right * 16, 0, ahead * 16)); }

    /** The angle {@code at} stands at round him, in radians from the way he faces, to his right. */
    public static double round(Vec3 him, float yaw, Vec3 at) {
        Vec3 own = GuyRig.own(him, yaw, at);
        return Math.atan2(-own.x, own.z);
    }

    /** Whether {@code feet} are where the sweep goes: outside his arm's inner half, and not jumping it. */
    public static boolean swept(Vec3 him, float yaw, Vec3 feet) {
        double far = flat(feet, him), round = round(him, yaw, feet);
        return far >= SWEEP_IN && far <= SWEEP_OUT && round <= SWEEP_FROM + .1 && round >= SWEEP_TO - .1 && feet.y - him.y < 1 && feet.y - him.y > -1.5;
    }
    /** How far round the sweep's way that is, 0 where it begins to 1 where it ends: when it gets there. */
    public static double along(double round) { return Mth.clamp((SWEEP_FROM - round) / (SWEEP_FROM - SWEEP_TO), 0, 1); }

    /** Where the {@code i}th blade stands round the middle of them. */
    public static Vec3 rod(Vec3 middle, float yaw, int i) {
        double a = .7 + i * Math.PI / 2;
        return ahead(middle, yaw, Math.cos(a) * ROD_ROUND, Math.sin(a) * ROD_ROUND);
    }
    /** Whether {@code feet} are on the floor between the four of them. */
    public static boolean between(Vec3 middle, float yaw, Vec3 feet) {
        Vec3 own = GuyRig.own(middle, yaw, feet).scale(1 / 16D);
        double a = .7, x = own.z * Math.cos(a) - own.x * Math.sin(a), z = -own.z * Math.sin(a) - own.x * Math.cos(a);
        return Math.abs(x) + Math.abs(z) <= ROD_ROUND && Math.abs(feet.y - middle.y) < 1.2;
    }

    /** How big a slab of the yard is, the {@code i}th, and how high he holds it. */
    public static double slab(int i) { return .95 + .35 * hash(2, i); }
    public static double held(int i) { return 5 + 1.5 * hash(9, i); }
    public static int drops(int i) { return SLAB_FIRST + SLAB_EVERY * i; }

    /** The sketches' own dice ({@code Canvas.hash}), so what was designed there falls the same here. */
    public static float hash(int seed, int i) {
        int h = seed * 374761393 + i * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xFFFF) / 65535F;
    }
    public static double smooth(double a, double b, double x) {
        double k = Mth.clamp((x - a) / (b - a), 0, 1);
        return k * k * (3 - 2 * k);
    }
}
