package com.jayptucker.heroesevolved.entropy;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Entropy's numbers, shared by the server and the drawing: how fast an edge runs, how long old lasts, when each hand
 * lands. A place is old for the server on the tick the brown closes over it on every client.
 */
public final class EntropyGeometry {
    /** Ticks an edge takes over one place at its ordinary pace; an edge with nothing new dies after LIVES; old lasts STAYS more. */
    public static final int PLACE = 30, LIVES = 100, STAYS = 200, WAITS = 1200;
    /** The longest anything of a player's is ever old or gone. */
    public static final int PLAYER_MOST = 200;
    public static final double REACH = 3, REACH_UP = .45, TOUCHING = .35, IRON_JUMP = 3;
    /** How much faster an edge runs under a hand kept there, on the dead, and on a boss. */
    public static final double KEPT = 3, UNDEAD = 2, BOSS = 1 / 3.0;

    // ---- When each thing lands, in ticks from the press
    public static final int PRINT_LANDS = 4, KEEP_MOST = 60, VAULT = 9, TRAIL = 12;
    public static final int CATCH = 10, PALMS_MOST = 120, SHAKE = 40;
    public static final int KNOCK_LANDS = 5, LEAN_MOST = 44, LEAN_STEP = 9, STOMP_MOST = 40, THROUGH = 12, HOOK_LANDS = 7, KICK_LANDS = 5, PIECE_LASTS = 160;
    public static final int SCRAPE = 7, WALK_MOST = 60, SHOULDER = 10, TAKE = 8;
    public static final int PALM_DOWN = 6, FAN = 14, RING_MOST = 90, GROUND = 200, STEPS = 200, WALL_BACK = 400;
    public static final double THROW = 16, THROW_SPEED = 1.15, FAN_LONG = 10, RING = 8, CAVE = 2.6;
    // ---- The tree
    public static final int SCRAP = 200, SOIL = 200, CARRIES = 1200, PAPER = 200, HAND_ME_DOWN = 2400, ASHFALL = 160, FALLS_IN = 60, KEEPS_GOING = 240, OLD_HAND = 240, STATUE = 200;
    public static final double SOIL_RADIUS = 5, ASHFALL_RADIUS = 6, FAMILY = 8, WHOLE_LOT = 10;
    public static final int HEART = 14, TAKEN = 120, TAKEN_PUSH = 14;
    public static final int HANDFUL_FILL = 26, HANDFUL_SINK = 34, HANDFUL_HOLD = 60, HANDFUL_FIST = 8;
    public static final double HANDFUL = 5.2, HANDFUL_FAR = 9;
    // ---- The Supers
    public static final int EVERYTHING_OUT = 34, EVERYTHING_STILL = 16, EVERYTHING_BACK = 26, NOTHING_LANDS = 200, GOOD_TAKES = 30, GOOD_GIVES = 52;
    public static final double EVERYTHING = 24, NOTHING = 12, GOOD = 16;
    /** How far out Nothing Lands' edge stands, {@code age} ticks in. */
    public static double nothing(double age) { double k = 1 - Mth.clamp(age / 14, 0, 1); return NOTHING * (1 - k * k * k); }
    // ---- Gone Grey
    public static final int GREY_SAFE = 160, WORN = 120, GREY_LONGEST = 280;

    private EntropyGeometry() {}

    public static int streaks(int level) { return level >= 30 ? 10 : level >= 20 ? 8 : level >= 10 ? 6 : 4; }

    // ---- Old Ground

    /** How long after the palm is down the edge gets to {@code d} blocks along the fan. */
    public static int fanAt(double d) { return (int) Math.round(d / FAN_LONG * FAN); }
    /** Whether a point {@code off} from the palm (level) lies in the fan along {@code way}. */
    public static boolean fan(Vec3 off, Vec3 way) {
        double along = off.x * way.x + off.z * way.z, side = Math.abs(off.x * -way.z + off.z * way.x);
        return along > -.6 && along < FAN_LONG && side < .9 + along * .42;
    }
    /** The ring's reach {@code age} ticks after it began to grow. */
    public static double ring(int age) { return Math.min(RING, 1.6 + age * .11); }

    /** The surface column at {@code x, z} near {@code y}: the top solid block, or null. */
    public static BlockPos surface(net.minecraft.world.level.BlockGetter level, int x, double y, int z, int up, int down) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(x, Mth.floor(y) + up, z);
        for (int i = 0; i <= up + down; i++, at.move(0, -1, 0)) {
            var state = level.getBlockState(at);
            if (state.getCollisionShape(level, at).isEmpty()) continue;
            var over = level.getBlockState(at.above());
            return over.getCollisionShape(level, at.above()).isEmpty() ? at.immutable() : null;
        }
        return null;
    }

    /** What stands on the ground rather than being it: trees, and from the feet up whatever people made. */
    public static boolean stands(net.minecraft.world.level.block.state.BlockState state) {
        return state.is(net.minecraft.tags.BlockTags.LEAVES) || state.is(net.minecraft.tags.BlockTags.LOGS) || Surfaces.made(state);
    }
    /** The ground itself, through anything that {@link #stands} on it from {@code y} up. */
    public static BlockPos ground(net.minecraft.world.level.BlockGetter level, int x, double y, int z, int up, int down) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(x, Mth.floor(y) + up, z);
        for (int i = 0; i <= up + down; i++, at.move(0, -1, 0)) {
            var state = level.getBlockState(at);
            if (state.getCollisionShape(level, at).isEmpty() || at.getY() >= Mth.floor(y) && stands(state)) continue;
            var over = level.getBlockState(at.above());
            return over.getCollisionShape(level, at.above()).isEmpty() || stands(over) ? at.immutable() : null;
        }
        return null;
    }

    // ---- Handful: the print of an open hand as long as a house

    /**
     * Five fingers and a palm as ellipses {x across, z along, half width, half length, turn}, in shares of {@link #HANDFUL};
     * the thumb on the inner side. Spread: the gaps are most of a block wide, room for somebody to stand between two of them.
     */
    public static final double[][] HAND = {
            {0, -.42, .50, .42, 0}, {-.54, .30, .10, .40, .24}, {-.19, .52, .105, .46, .08}, {.19, .52, .105, .46, -.08}, {.54, .30, .10, .38, -.24}, {-.80, -.26, .115, .36, .80}};

    /** Which part of the hand, {@code grow} (in shares) fatter all round, covers a point {@code across, along}, or -1 between the fingers. */
    public static int hand(double across, double along, double grow) {
        for (int i = 0; i < HAND.length; i++) {
            double[] f = HAND[i];
            double dx = across - f[0], dz = along - f[1], c = Math.cos(f[4]), s = Math.sin(f[4]);
            double u = (dx * c + dz * s) / (f[2] + grow), v = (-dx * s + dz * c) / (f[3] + grow);
            if (u * u + v * v < 1) return i;
        }
        return -1;
    }
    /** How far up from the heel a point is, 0 to 1: the order the hand fills in. */
    public static double handFills(double along) { return Mth.clamp((along + .86) / 1.86, 0, 1); }

    /** A line of whole blocks from {@code a} to {@code b}. */
    public static List<BlockPos> line(Vec3 a, Vec3 b) {
        List<BlockPos> out = new ArrayList<>();
        double d = a.distanceTo(b);
        for (double s = 0; s <= d; s += .2) { BlockPos at = BlockPos.containing(a.lerp(b, d < 1e-4 ? 0 : s / d)); if (out.isEmpty() || !out.getLast().equals(at)) out.add(at); }
        return out;
    }
}
