package com.jayptucker.heroesevolved.phasing;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * The numbers of the rework (stone up, hole down), read by the server ({@link Pits} and the moves) and by the drawing
 * ({@code PitArt}, {@code EarthArt}). What rock is and where it may come from is still {@link EarthGeometry}'s.
 */
public final class GeoGeometry {
    // ---- Holes
    /** The jade line runs round the edge for this long before the ground opens, and before it shuts. */
    public static final int WARN = 10;
    /** A stone torn out in front of nobody opens its hole as it comes; and how long the ground takes to come up level. */
    public static final int TEAR = 3, CLOSES = 4;
    /** A hole shuts by itself after this. */
    public static final int LASTS = 400;
    /** Held in one, and then nothing can take them again for as long. A boss only stumbles, and only this often. */
    public static final int HELD = 60, SAFE = 60, STUMBLES = 200;
    /** How far past a cell's edge the middle of a body may be and still go in. */
    public static final double LIP = .35;
    /** A friend within this of the edge has a step come up under them. */
    public static final double STEP = .9;
    public static final float SHUT = 4, STUMBLE = 3;
    /** Whatever hits somebody in the ground lands half as hard again. */
    public static final float STUCK = 1.5F;

    /** What a hole shutting does to whoever is in it: four, and half their Level. */
    public static float shut(int level) { return SHUT + level / 2F; }
    public static int allowed(int level) { return level >= 20 ? 7 : level >= 10 ? 5 : 3; }

    // ---- Planted
    /** Still on earth for this long (half of it with Sei Ping Ma) and stone closes over their boots. */
    public static final int PLANTS = 40;
    public static final float PLANTED = 1.25F;

    // ---- Rock Strike
    public static final double AHEAD = 2, REACH = 28, UNDER = 18, STONE_SPEED = 1.7, BOULDER_SPEED = 1.15, FALLS = .035;
    /** Lifted by here; thrown at {@link com.jayptucker.heroesevolved.newpower.Press#HOLD} if the key is up, or grown until {@code GROWN}. */
    public static final int LIFTED = 5, GROWN = 18, HANGS = 60;
    public static final double STONE = 7, BOULDER = 11, DISC = 3.4, PEBBLE = .6;
    public static final float STONE_SIZE = .95F, BOULDER_SIZE = 1.9F, DISC_SIZE = .7F;

    // ---- Earth Stamp
    /** The foot lands here, and the ground shuts {@code WARN} after the press. All of them, one every {@code EACH}. */
    public static final int FOOT = 5, EACH = 3;
    public static final double DENT = 2.1, SHOVE = 3.5, NEAREST = 40;
    public static final int STRIDES = 60, STRIDE = 7;
    public static final int DIPPED = 20, OVERHEAD = 30;

    // ---- Pillar
    public static final double AIM = 20;
    public static final int TALL = 3, TALLEST = 8, STANDS = 160, WALL_STANDS = 200, SHAFT = 2, STEPS = 50;
    public static final double COLUMN = 5;

    // ---- Earth Shackle
    public static final double SHACKLES = 16;
    public static final int KNEES = 80, CHIN = 60, LEG = 50;
    public static final double KNEE_DEPTH = .3, CHIN_DEPTH = .82;

    // ---- Rising Mountain
    public static final double DISC_R = 3.5, SMALL_R = 1.3, MOUNTAIN_AIM = 24, HEIGHT = 6;
    public static final int MOUNTAIN_WARN = 12, RISES = 10, HOLDS = 60, DROPS = 5, TURNS = 12;
    public static final double MOUNTAIN = 11, CRACK = 16, CRACK_SPEED = 1.3;

    // ---- Broken Ground
    public static final double BROKEN = 16;
    public static final int COMES_APART = 160, FEET_IN = 40;

    private GeoGeometry() {}

    /** The columns of a disc {@code r} wide round a block's middle, nearest first. */
    public static List<BlockPos> disc(BlockPos centre, double r) {
        List<BlockPos> out = new ArrayList<>();
        int n = (int) Math.ceil(r);
        for (int x = -n; x <= n; x++) for (int z = -n; z <= n; z++) if (x * x + z * z <= r * r + .3) out.add(centre.offset(x, 0, z));
        out.sort(java.util.Comparator.comparingDouble(c -> c.distSqr(centre)));
        return out;
    }
    /** The columns under a line, in order. */
    public static List<BlockPos> line(Vec3 from, Vec3 dir, double length) {
        List<BlockPos> out = new ArrayList<>();
        for (double d = 0; d <= length; d += .25) {
            BlockPos at = BlockPos.containing(from.add(dir.scale(d)));
            if (out.isEmpty() || !out.get(out.size() - 1).equals(at)) out.add(at);
        }
        return out;
    }
    /** How far up a disc is, {@code t} ticks after it tore free: eased, so it starts heavy. */
    public static double climb(double t, double ticks) {
        double k = Math.clamp(t / ticks, 0, 1);
        return k * k * (3 - 2 * k);
    }
}
