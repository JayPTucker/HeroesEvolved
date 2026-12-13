package com.jayptucker.heroesevolved.assembly;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * The shapes and numbers Matter Assembly's server and its drawing share ({@code AssemblyArt}), so a panel's picture is
 * always exactly its blocks and a pad's glow is exactly where it launches you.
 */
public final class AssemblyGeometry {
    /** Panel: how far it reaches, how far out a mid-air panel stands, how long it lasts, how many you keep. */
    public static final double PANEL_RANGE = 16, PANEL_AIR = 5;
    public static final int PANEL_TICKS = 400, PANELS = 3;
    /** A panel's cells land one a tick after a short wind-up (the drawing's blueprint), so its picture is honest. */
    public static final int PANEL_DELAY = 2, PANEL_RATE = 1;
    /** Looking down past this, a flat panel goes straight under your feet (to catch you) instead of ahead. */
    public static final float UNDER_PITCH = 75;
    /** Looking down more steeply than this lays a panel flat. */
    public static final float FLAT_PITCH = 40;
    /** Panel piece flags, packed into its scale (always 1 or more, inside the client's clamp). */
    public static final int FLAG = 1, FLAT = 2, WINGS = 4;

    /** Launch Pad: reach, the mid-air distance, its life, how many you keep, its Matter, and the throws it gives. */
    public static final double PAD_RANGE = 20, PAD_AIR = 7, PAD_HALF = 1.5;
    public static final int PAD_TICKS = 400, PADS = 2, PAD_MATTER = 4, PAD_REARM = 12;
    public static final double FRIEND_FORWARD = 1.05, FRIEND_UP = 1.2, FOE_UP = 1.35;
    /** How long a thrown foe counts as airborne (Shards hit it harder; turrets want it). */
    public static final int AIRBORNE_TICKS = 40;
    public static final float AIRBORNE_BONUS = 1.5F;

    /** Shards: speed per tick, reach, bounces off your own matter (Bank Shot adds two), the bonus each bounce adds. */
    public static final double SHARD_SPEED = 2.8, SHARD_RANGE = 64;
    public static final int SHARD_BOUNCES = 2, BANK_SHOT_BOUNCES = 2;
    /**
     * A Shard a Kaleidoscope catches rattles round its mirrors this many times before it strikes the foe inside; a
     * Shard that ricocheted on the way in keeps those bounces, up to the Kaleidoscope's eight in all.
     */
    public static final int KALEIDO_RATTLE = 3, KALEIDO_BOUNCES = 8;
    public static final float BOUNCE_BONUS = .25F, BANK_SHOT_BONUS = .35F;

    /** Kaleidoscope: the mirror box round a foe, and how long it stands. */
    public static final int KALEIDO_TICKS = 140, KALEIDO_DELAY = 2, KALEIDO_RATE = 2;
    /** The biggest foe a Kaleidoscope rings: it must fit the one-block space inside, under the two-high walls. */
    public static final float KALEIDO_WIDTH = .98F, KALEIDO_HEIGHT = 2.5F;
    /** Where a caught Shard's next ricochet rings: a mirror cell, the point on its inner face, the face's normal. */
    public record Facet(BlockPos cell, Vec3 point, Vec3 normal) {}

    /** When cell {@code index} of a panel lands, in ticks after the cast (the server's schedule and the drawing's). */
    public static float panelArrival(int index) { return PANEL_DELAY + index / (float) PANEL_RATE; }

    /** When cell {@code index} of a Kaleidoscope lands. */
    public static float kaleidoArrival(int index) { return KALEIDO_DELAY + index / (float) KALEIDO_RATE; }

    /**
     * Where a flat panel's middle cell goes: a floor at the level you stand on, two blocks ahead (over a drop, it is
     * the step you take next); looking nearly straight down, right under your feet.
     */
    public static BlockPos floor(Vec3 feet, Direction facing, float pitch) {
        BlockPos under = BlockPos.containing(feet.x, feet.y - .5, feet.z);
        return pitch >= UNDER_PITCH ? under : under.relative(facing, 2);
    }

    private AssemblyGeometry() {}

    /**
     * A panel's cells. Standing, it is three wide and two high across {@code facing}, its lowest middle cell at
     * {@code base}; Buttressed Corners (Panel's Rank III reward) adds a wing folded back at each end. Flat, it is a three-by-three floor
     * centred on {@code base}.
     */
    public static List<BlockPos> panel(BlockPos base, Direction facing, boolean flat, boolean wings) {
        List<BlockPos> cells = new ArrayList<>();
        if (flat) {
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) cells.add(base.offset(x, 0, z));
            return cells;
        }
        Direction side = facing.getClockWise();
        for (int y = 0; y < 2; y++) for (int x = -1; x <= 1; x++) cells.add(base.relative(side, x).above(y));
        if (wings) for (int sign : new int[]{-1, 1}) for (int y = 0; y < 2; y++)
            cells.add(base.relative(side, sign * 2).relative(facing.getOpposite()).above(y));
        return cells;
    }

    /** The scale a panel's piece carries: its shape packed as flags. */
    public static float panelFlags(boolean flat, boolean wings) { return FLAG | (flat ? FLAT : 0) | (wings ? WINGS : 0); }

    /** The space a pad throws from: a flat box over its plate. */
    public static AABB padZone(Vec3 center) {
        return new AABB(center.x - PAD_HALF, center.y - .35, center.z - PAD_HALF, center.x + PAD_HALF, center.y + 1.1, center.z + PAD_HALF);
    }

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

    /** The damage multiplier a Shard has earned after {@code bounces} ricochets. */
    public static float bounced(int bounces, boolean bankShot) { return 1 + bounces * (bankShot ? BANK_SHOT_BONUS : BOUNCE_BONUS); }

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

    /** The standing wall's cells: three across {@code facing}, {@code rows} high, bottom row first. */
    public static List<BlockPos> spanStanding(BlockPos base, Direction facing, int rows) {
        Direction side = facing.getClockWise();
        List<BlockPos> cells = new ArrayList<>();
        for (int row = 0; row < rows; row++) for (int x = -1; x <= 1; x++) cells.add(base.relative(side, x).above(row));
        return cells;
    }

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
