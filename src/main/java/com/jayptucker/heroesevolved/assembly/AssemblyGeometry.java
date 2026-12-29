package com.jayptucker.heroesevolved.assembly;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * The shapes and numbers Matter Assembly's server and its drawing share ({@code BitArt}, {@code AssemblyArt}), so a plate's picture is
 * always exactly its blocks, a pad's glow is exactly where it throws you, and a blade is down on the tick it's seen to be.
 */
public final class AssemblyGeometry {
    // ------------------------------------------------------------------ putting things down

    /** How far off a piece can be put, how far out one hangs when there's nothing there to stand it on, and how long a key can be held. */
    public static final double REACH = 16, AIR = 5;
    /** With nothing there to put it on: how far below that a floor still counts, and how far up they can be looking (degrees). */
    public static final double DROPS = 3.5, LEVEL = 20;
    public static final int MOST_HELD = 100;
    /** How long a piece lasts by itself, and a machine; how many machines, how far off they still work, and what it takes to break one. */
    public static final int LONE = 400, MACHINE = 1200, MACHINES = 3, GUARD = 12000;
    public static final double LEASH = 48;
    public static final float HEALTH = 8;
    /** How near two pieces have to be to be touching: to a plate's own blocks, to another piece, and to a machine. */
    public static final double TOUCH_PLATE = 1.1, TOUCH = 1.6, TOUCH_MACHINE = 2.1;
    /** Looking down more steeply than this lays a plate flat, and this steeply puts it under your feet. */
    public static final float FLAT_PITCH = 40, UNDER_PITCH = 75;
    /** A plate: two wide and two high; held, a column more every {@code WIDENS} ticks, up to {@code WIDEST}. Its cells land one a tick. */
    public static final int PLATE = 2, WIDEST = 5, WIDENS = 5, PLATE_DELAY = 2;
    /** How long a piece is in the air from the hand to where it goes, and how long it takes to open. */
    public static final int FLIES = 4, OPENS = 5;
    /** The drawing's word for a plate that's lying down, packed into its size. */
    public static final int FLAT = 2;

    /**
     * A plate's cells. Standing, it's {@code wide} across {@code facing} and two high, its lowest left cell first; flat, it's two deep.
     * {@code base} is the lowest cell nearest the middle.
     */
    public static List<BlockPos> plate(BlockPos base, Direction facing, boolean flat, int wide) {
        Direction side = facing.getClockWise();
        List<BlockPos> cells = new ArrayList<>();
        int from = -(wide - 1) / 2;
        for (int far = 0; far < PLATE; far++) for (int x = 0; x < wide; x++) {
            BlockPos at = base.relative(side, from + x);
            cells.add(flat ? at.relative(facing, far) : at.above(far));
        }
        return cells;
    }
    /** The middle of the bottom of some cells. */
    public static Vec3 foot(List<BlockPos> cells) {
        double x = 0, z = 0; int y = Integer.MAX_VALUE;
        for (BlockPos c : cells) { x += c.getX() + .5; z += c.getZ() + .5; y = Math.min(y, c.getY()); }
        return new Vec3(x / cells.size(), y, z / cells.size());
    }

    // ------------------------------------------------------------------ throwing people

    /** A Kicker's throw, a Spring's and one wound right up, and how high a foe goes off a Spring. */
    public static final double KICKS = 12, SPRINGS = 7, STRIDES = 8, UP = 4, KICK_HIGH = 3;
    /** How long a thrown foe counts as up in the air, and what Overwound does to a blow on one. */
    public static final int AIRBORNE_TICKS = 40;
    public static final float OVERWOUND = 1.5F;

    /** What goes up at {@code up} a tick goes this high. */
    public static double rise(double up) { double y = 0; for (int i = 0; i < 200 && up > 0; i++) { y += up; up = (up - .08) * .98; } return y; }
    /** How fast to go up to go {@code high}. */
    public static double upFor(double high) { double lo = 0, hi = 8; for (int i = 0; i < 24; i++) { double mid = (lo + hi) / 2; if (rise(mid) < high) lo = mid; else hi = mid; } return hi; }
    /** Ticks in the air before coming down to {@code drop} above where it left. */
    public static int aloft(double up, double drop) { double y = 0; for (int i = 1; i < 400; i++) { y += up; up = (up - .08) * .98; if (up < 0 && y <= drop) return i; } return 400; }
    /**
     * The push that lands a body {@code to} there from {@code from}, going {@code high} above the higher of the two. A player's own game
     * still thinks it's standing on the ground for the first tick of it, and loses nearly half of what it was given.
     */
    public static Vec3 lob(Vec3 from, Vec3 to, double high, boolean player) {
        double drop = to.y - from.y, up = upFor(Math.max(0, drop) + high);
        int ticks = aloft(up, drop);
        double carried = (1 - Math.pow(.91, ticks)) / .09;
        if (player) carried = 1 + .546 * (1 - Math.pow(.91, ticks - 1)) / .09;
        return new Vec3((to.x - from.x) / carried, up, (to.z - from.z) / carried);
    }

    // ------------------------------------------------------------------ the ten machines (see Machines)

    /** Where each one's looking for somebody: under a Chopper, on a Kicker, at a Snapper, near a Flinger, in front of a Shutter. */
    public static final double CHOPS_WIDE = .8, CHOPS_DEEP = .8, CHOPS_HIGH = 2.6, KICKER_HALF = .95, SNAPS = .75, FLINGS = 3.5, CUP = 1.8, SHUTS = 5, THROWS = 24, FETCHES = 16;
    /** When the blow lands after it goes off, and how long before it can go again. */
    public static final int CHOP_LANDS = 3, CHOP_AGAIN = 40, KICK_AGAIN = 16, HOLDS = 60, SNAP_AGAIN = 100, FLING_LANDS = 5, FLING_AGAIN = 50, SHUT_AGAIN = 8, THROW_AGAIN = 20, TWICE = 7;
    /** A Runaway: how fast, how long it's off for, how long it stops for. A Saw: how fast, and how far from where it was put. */
    public static final double RUNS = .62, SAWS = .34, SAW_FAR = 10, ERRANDS = .42;
    public static final int RUN_TICKS = 120, RUN_RESTS = 80;
    /** Damage by ability tier. */
    public static float chop(int tier) { return 5 + tier * 1.4F; }
    public static float snap(int tier) { return 3 + tier * .6F; }
    public static float runDown(int tier) { return 4 + tier * .8F; }
    public static float saw(int tier) { return 2.5F + tier * .6F; }
    public static float fling(int tier) { return 3 + tier; }
    public static float thrown(int tier) { return 2.5F + tier * .5F; }
    /** One going over them, and a set blade under their foot. */
    public static float wheel(int tier) { return 4 + tier; }
    public static float trodden(int tier) { return 1.5F + tier * .4F; }

    private AssemblyGeometry() {}

    // ------------------------------------------------------------------ blades

    /** Shards: speed per tick, reach, bounces off whatever you've built (four with Bank Shot), the bonus each bounce adds. */
    public static final double SHARD_SPEED = 2.8, SHARD_RANGE = 64;
    public static final int SHARD_BOUNCES = 2, BANK_SHOT_BOUNCES = 4;
    /** How long a blade stuck in a wall stays there. */
    public static final int STUCK = 400;
    /**
     * A Shard a Kaleidoscope catches rattles round its mirrors this many times before it strikes the foe inside; a
     * Shard that ricocheted on the way in keeps those bounces, up to the Kaleidoscope's eight in all.
     */
    public static final int KALEIDO_RATTLE = 3, KALEIDO_BOUNCES = 8;
    public static final float BOUNCE_BONUS = .25F, BANK_SHOT_BONUS = 1 / 3F;

    /** Kaleidoscope: the mirror box round a foe, and how long it stands. */
    public static final int KALEIDO_TICKS = 140, KALEIDO_DELAY = 2, KALEIDO_RATE = 2;
    /** The biggest foe a Kaleidoscope rings: it must fit the one-block space inside, under the two-high walls. */
    public static final float KALEIDO_WIDTH = .98F, KALEIDO_HEIGHT = 2.5F;
    /** Where a caught Shard's next ricochet rings: a mirror cell, the point on its inner face, the face's normal. */
    public record Facet(BlockPos cell, Vec3 point, Vec3 normal) {}

    /** When cell {@code index} of a Kaleidoscope lands. */
    public static float kaleidoArrival(int index) { return KALEIDO_DELAY + index / (float) KALEIDO_RATE; }

    /** The cells of a Kaleidoscope: a ring of mirrors two high round {@code center}, open to the sky. */
    public static List<BlockPos> kaleidoscope(BlockPos center) {
        List<BlockPos> cells = new ArrayList<>();
        for (int y = 0; y <= 1; y++) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++)
            if (x != 0 || z != 0) cells.add(center.offset(x, y, z));
        return cells;
    }

    /**
     * The inner face a caught Shard rings off on ricochet {@code step}: across to the opposite mirror, then the other
     * pair, high and low, never twice on the same spot ({@code pattern}, 0 to 3, turns the whole path). The server and
     * the drawing both read it.
     */
    public static Facet rattle(BlockPos middle, int step, int pattern) {
        int[] order = {0, 2, 1, 3};
        Direction wall = Direction.from2DDataValue(order[(step + pattern) % 4]);
        int up = (step + pattern / 2) % 2;
        Vec3 out = Vec3.atLowerCornerOf(wall.getNormal()), along = out.cross(new Vec3(0, 1, 0));
        double height = up + .25 + .25 * ((step * 5 + pattern) % 3), across = ((step * 7 + pattern) % 3 - 1) * .25;
        Vec3 point = Vec3.atBottomCenterOf(middle).add(out.scale(.47)).add(along.scale(across)).add(0, height, 0);
        return new Facet(middle.relative(wall).above(up), point, out.reverse());
    }

    /** What a blade's blow is multiplied by after {@code bounces}: a quarter more each, or with Bank Shot a third more than the last. */
    public static float bounced(int bounces, boolean bankShot) { return bankShot ? (float) Math.pow(1 + BANK_SHOT_BONUS, Math.min(bounces, BANK_SHOT_BOUNCES)) : 1 + bounces * BOUNCE_BONUS; }

    // ------------------------------------------------------------------ the actives of December 2026

    /**
     * Felled Span ({@code FelledSpan}): how far you can aim it, the wall's width and its tallest (in cells), and how long
     * the fallen wall lies as a bridge.
     */
    public static final double SPAN_RANGE = 16;
    public static final int SPAN_WIDTH = 3, SPAN_ROWS = 4, SPAN_TICKS = 200;
    /**
     * Its beats, in ticks from the cast: the blueprint, then one cell a tick from {@code SPAN_RISE} (the bottom row
     * first); it tips over at {@code SPAN_TOPPLE} and lands at {@code SPAN_LAND}, when the server strikes and lays it.
     */
    public static final int SPAN_RISE = 3, SPAN_TOPPLE = 18, SPAN_LAND = 26;
    /** How hard a body under it is knocked away along the fall. */
    public static final double SPAN_KNOCK = .8;

    /** When cell {@code index} of the standing wall lands (rows bottom up, three a row). */
    public static float spanArrival(int index) { return SPAN_RISE + index; }

    /** The angle in radians the wall has tipped through at age {@code t}: 0 standing, a right angle lying. It falls like a felled tree, faster as it goes. */
    public static float spanTilt(float t) {
        float u = Math.clamp((t - SPAN_TOPPLE) / (float) (SPAN_LAND - SPAN_TOPPLE), 0, 1);
        return u * u * (float) Math.PI / 2;
    }

    /** The damage the falling wall deals at an ability tier. */
    public static float spanDamage(int tier) { return 4 + tier; }

    /**
     * Where the wall lies once it has fallen: tipped about the far foot of its base, its row {@code j} lands {@code j + 1}
     * blocks out along {@code facing}, at the base's own height. The drawing's last frame is exactly these cells.
     */
    public static List<BlockPos> spanFallen(BlockPos base, Direction facing, int rows) {
        Direction side = facing.getClockWise();
        List<BlockPos> cells = new ArrayList<>();
        for (int row = 0; row < rows; row++) for (int x = -1; x <= 1; x++) cells.add(base.relative(side, x).relative(facing, row + 1));
        return cells;
    }

    /** What the falling wall strikes: any body standing on the strip it lands on. */
    public static AABB spanStrike(BlockPos base, Direction facing, int rows) {
        AABB box = null;
        for (BlockPos cell : spanFallen(base, facing, rows)) box = box == null ? new AABB(cell) : box.minmax(new AABB(cell));
        return box.setMinY(base.getY() - .25).setMaxY(base.getY() + 2);
    }

    /**
     * Round Trip ({@code RoundTrip}): how far the disc flies out, its speed out and home (blocks a tick), how near the
     * hand counts as caught, how wide it cuts, the Matter it carries, and the longest it flies before coming home anyway.
     */
    public static final double DISC_RANGE = 16, DISC_SPEED = 1.6, DISC_HOME_SPEED = 1.9, DISC_CATCH = 1.2, DISC_RADIUS = .55;
    public static final int DISC_MATTER = 2, DISC_LIFE = 80;

    /** The damage one pass of the disc deals at an ability tier. */
    public static float discDamage(int tier) { return 3 + tier * .5F; }

    /**
     * Breakaway ({@code Breakaway}): plates, how long they stay on, when each lands after the cast, how much of a blow
     * still reaches the body behind a plate, how far you can aim it at a friend, and how near a striker must be for the
     * plate to burst at it.
     */
    public static final int BRACE_PLATES = 4, BRACE_TICKS = 240, BRACE_DELAY = 3, BRACE_GAP = 2;
    public static final float BRACE_TAKEN = .5F;
    public static final double BRACE_RANGE = 24, BRACE_SPALL = 6;

    /** When plate {@code plate} lands on the body: the chest first, then its right, back and left. */
    public static float braceArrival(int plate) { return BRACE_DELAY + plate * BRACE_GAP; }

    /** The damage a bursting plate deals its striker at an ability tier. */
    public static float spallDamage(int tier) { return 2 + tier * .5F; }

    /** Which way plate {@code plate} faces from a body turned {@code bodyYaw} degrees: 0 its chest, 1 its right, 2 its back, 3 its left. */
    public static Vec3 plateFacing(int plate, float bodyYaw) {
        double yaw = Math.toRadians(bodyYaw + plate * 90);
        return new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
    }

    /** The middle of a plate facing {@code facing} on a body {@code width} wide and {@code height} tall standing at {@code feet}. */
    public static Vec3 plateAt(Vec3 feet, float width, float height, Vec3 facing) {
        return feet.add(0, height * .56, 0).add(facing.scale(width * .5 + .09));
    }
}
