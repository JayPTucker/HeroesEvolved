package com.jayptucker.heroesevolved.turning;

import com.jayptucker.heroesevolved.outpost.OutpostStructure;
import net.minecraft.world.phys.Vec3;

/**
 * Every place, reach and timing of the Director's fight and the push after it (docs/the-director.md), which the server
 * ({@link NoonFight}, {@link NoonMoves}) and the drawing ({@code client/effects/setpiece/NoonArt}) both read. Places are
 * points of Noonday's drawing ({@code tools/generate-outposts.py}, {@code noonday}): a cell's middle is at .5, people
 * stand at 17, x 20.5 is the noon line.
 */
public final class NoonGeometry {
    private NoonGeometry() {}

    /** Where people stand in the yard, and the middle of the ring let into it. */
    public static final double FLOOR = 17, CX = 20.5, CZ = 12.5;
    /** The ring they gather in, and the dome over the fight: nobody lasts outside it once the flare comes down on it. */
    public static final double RING = 7, DOME = 17, DOME_HIGH = 15;
    /** The mirrors' feet, in the order they come up. The first two shield him from the start; one more each phase. */
    public static final double[][] MIRRORS = {{10.5, 8.5}, {30.5, 19.5}, {30.5, 8.5}, {10.5, 19.5}};
    public static final int[] LIT = {2, 3, 4};
    /** The glass of a mirror over its foot, and how wide it and its shadow are. */
    public static final double MIRROR_HIGH = 2.1, MIRROR_HALF = 1.1;
    /** The big mirror on the tower, which throws the push at the sky; and the doors he comes out of. */
    public static final double[] TOWER = {20.5, 49.5, 54.5}, DOORS = {19.5, 22.5};
    /** The two rings the push is fed at, on either side of the noon line. */
    public static final double[] FIELD = {14.5, 12.5}, LIGHT = {26.5, 12.5};
    public static final double FEED = 3;

    // ---- times, in ticks
    /** Crouching in the ring until the masts answer; the dome rising and him coming out; a phase's change; his death; the end. */
    public static final int CALL = 40, RISE = 100, CHANGE = 50, DEATH = 90, FINISH = 260, THROWN = 130;
    /** Everyone gone from the dome this long: it falls. */
    public static final int EMPTY = 100;
    /** In the story, how long whoever goes down is out of it: longer than {@link #EMPTY}, so all of them down at once is the end of it. */
    public static final int CARRIED = 300;

    // ---- his numbers
    public static final float HEALTH = 460, PHASE_TWO = .66F, PHASE_THREE = .33F;
    /** The power level he is tuned for (combat/BossScaling). */
    public static final int BASELINE = 12;
    public static final float HIT_CAP = .06F, SECOND_CAP = .04F, HIT_FLOOR = 10, NON_PLAYER_CAP = 3, PLAIN = .6F, PIERCE = .3F, HEAVY_SHARE = .05F;
    public static final double FALLOFF_FULL = 24, FALLOFF_NONE = 36;
    /** What a blow does to him while any mirror still throws its light on him, reeling, and spent. */
    public static final float SHIELDED = .2F, REELING = 1.35F, SPENT = 1.5F;
    /** What a broken mirror's light does to him, as a share of his health, and how long he reels. */
    public static final float BACKFIRE = .06F;
    public static final int BACKFIRE_REEL = 50, CONCENTRATION = 36, SPENT_TICKS = 45, IDLE = 200;
    /** Untouched for {@link #IDLE} ticks he heals this share of his health a second, back to where his phase began. */
    public static final float IDLE_HEAL = .05F;
    public static final float MIRROR_HEALTH = 46;

    // ---- his moves (reaches in blocks, damage before armour)
    public static final double SWEEP = 3.7, SWEEP_COS = .1, THRUST = 5.2, THRUST_HALF = 1;
    public static final double LINE_HALF = 1.4, FOCUS = 3, FLASH = 24, FLASH_COS = .35, WICK = 26, WICK_BURST = 4.5;
    /** The glass over his feet as he stands, and how much higher he holds it up for his noon. */
    public static final double GLASS_HIGH = 2.4, NOON_HIGH = 1;
    public static final float SWEEP_HURT = 9, THRUST_HURT = 12, LINE_HURT = 13, FOCUS_HURT = 12, FLASH_HURT = 5, NOON_HURT = 21, WICK_HURT = 2.5F, WICK_END = 14;
    public static final int WICK_POUR = 80, WICK_BEAT = 10;
    /** A power used in the moment (a dodge, a stopped second) carries its user out of the burst. */
    public static final int DODGE = 14;

    // ---- the push
    /** Stamina's worth one fighter must put into each ring; what a crouch in it is worth a second; what the flare takes back a second from a ring nobody is in. */
    public static final float FILL = 260, HAND = 5, LEAK = 1.2F;
    /** What the power each ring is waiting for is worth there: whoever holds the lights in the sky, and whoever eats sunlight. */
    public static final float OWN = 3;
    public static final int SURGE = 170, SURGE_WARN = 32;
    public static final double SURGE_R = 2.8;
    public static final float SURGE_HURT = 8;

    public static Vec3 at(OutpostStructure.Site site, double[] xz) { return site.point(xz[0], FLOOR, xz[1]); }
    public static Vec3 centre(OutpostStructure.Site site) { return site.point(CX, FLOOR, CZ); }
    public static Vec3 tower(OutpostStructure.Site site) { return site.point(TOWER[0], TOWER[1], TOWER[2]); }
    /** How far {@code at} is from {@code from} over the ground. */
    public static double flat(Vec3 at, Vec3 from) { return Math.hypot(at.x - from.x, at.z - from.z); }

    /** Whether {@code at} is within {@code half} of the line from {@code a} to {@code b}, over the ground and no higher than a jump over it. */
    public static boolean inLane(Vec3 at, Vec3 a, Vec3 b, double half) {
        double dx = b.x - a.x, dz = b.z - a.z, l = dx * dx + dz * dz;
        double u = l < 1e-6 ? 0 : Math.clamp(((at.x - a.x) * dx + (at.z - a.z) * dz) / l, 0, 1);
        return Math.hypot(at.x - a.x - dx * u, at.z - a.z - dz * u) <= half && at.y - a.y < 3.2 && at.y - a.y > -2;
    }

    /** Whether a standing mirror at {@code foot} keeps the light at {@code glass} off {@code eye}: they are in its shadow. */
    public static boolean shaded(Vec3 glass, Vec3 eye, Vec3 foot) {
        double dx = eye.x - glass.x, dz = eye.z - glass.z, l = dx * dx + dz * dz;
        if (l < 1e-6) return false;
        double u = ((foot.x - glass.x) * dx + (foot.z - glass.z) * dz) / l;
        if (u <= .02 || u >= 1) return false;
        return Math.hypot(glass.x + dx * u - foot.x, glass.z + dz * u - foot.z) <= MIRROR_HALF
                && glass.y + (eye.y - glass.y) * u <= foot.y + MIRROR_HIGH + MIRROR_HALF;
    }
}
