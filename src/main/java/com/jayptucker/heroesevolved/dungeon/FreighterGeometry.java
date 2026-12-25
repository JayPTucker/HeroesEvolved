package com.jayptucker.heroesevolved.dungeon;

import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.List;

/**
 * The Halcyon Drift's numbers, in her blueprint's own cells (x from the torn bow to the stern, z across her, y up from the
 * keel): read by the fights ({@link Freighter}), the Navigator, the art and the tests. {@code tools/draft-freighter.py}
 * draws the ship to the same numbers, and {@code FreighterGameTests} compares the two.
 */
public final class FreighterGeometry {
    private FreighterGeometry() {}

    public static final int LENGTH = 137, WIDTH = 23;
    /** The deck plates people walk on are this layer; their feet are one above. Her middle line, across. */
    public static final int FLOOR = 2, MIDDLE = 11;

    public static final int FOREPEAK = 0, HOLD = 1, CREW = 2, ENGINE = 3, AFTER = 4, LOCKER = 5;
    public static final List<Dungeon.Room> ROOMS = List.of(
            room("forepeak", 0, 3, 6, 17, 8, 16, 18, 19),
            room("hold", 20, 3, 2, 44, 13, 20, 45, 46),
            room("crew", 47, 3, 2, 71, 6, 20, 72, 73),
            room("engine", 74, 3, 2, 96, 11, 20, 97, 98),
            room("after", 99, 3, 2, 125, 14, 20, 126, 127),
            room("locker", 128, 3, 7, 133, 6, 15, 134, 136));

    /**
     * The throne room over the crew deck, where the one who leads the Endborn sat (newworld/ThroneGeometry), and the top of the
     * stair up to it out of a cabin. The hatch at the stair's foot opens with the crew deck's gate. (Lower down, the stairwell is
     * the crew deck's: on a ship built before there was a stair, that is somebody's cabin.)
     */
    public static final BoundingBox THRONE_ROOM = new BoundingBox(47, 9, 2, 71, 15, 20);
    public static final List<Dungeon.Side> SIDES = List.of(new Dungeon.Side("throne", CREW,
            List.of(THRONE_ROOM, new BoundingBox(58, 7, 19, 61, 8, 20)), new BoundingBox(62, 3, 18, 63, 5, 18)));

    private static Dungeon.Room room(String id, int x0, int y0, int z0, int x1, int y1, int z1, int gate0, int gate1) {
        return new Dungeon.Room(id, new BoundingBox(x0, y0, z0, x1, y1, z1), new BoundingBox(gate0, 3, 10, gate1, 6, 12));
    }

    // ---------------------------------------------------------------- the hold turning over
    /** Lights run up the walls this long before she turns; she stays turned, then rests, this long. */
    public static final int TURN_WARNS = 40, TURNED = 180, RIGHTED = 240;
    /** How hard everything falls the other way: a body's own weight, upward. */
    public static final double TURN_PULL = -2;

    // ---------------------------------------------------------------- the engine room's steam
    /** The pipes each jet leaves, along the length of the room; every jet crosses the whole room. */
    public static final int[] STEAM_X = {78, 83, 88, 93};
    public static final int STEAM_WARNS = 26, STEAM_EVERY = 90;
    public static final double STEAM_HALF = 1.1;
    public static final float STEAM_DAMAGE = 5;

    // ---------------------------------------------------------------- the Navigator's hold
    /** Her compass rose lies round the middle of the after hold. */
    public static final double ROSE_X = 112.5, ROSE_Z = 11.5;
    public static final int COILS = 4;
    /** The four coils stand on pads in the corners. */
    public static final double[][] COIL = {{103.5, 5.5}, {121.5, 5.5}, {103.5, 17.5}, {121.5, 17.5}};

    /** Points of the rose. */
    public static final int POINTS = 8;
    /** True North: the needle settles, then every point but its own is struck. */
    public static final int NORTH_SETTLES = 26, NORTH_STRIKES = 84;
    /** Bearing: the needle swings onto someone and stops; then iron runs down its line. */
    public static final int BEARING_STRIKES = 24;
    public static final double BEARING_REACH = 26, BEARING_HALF = .9;
    /** Deadfall: how long each ring closes, and its size. */
    public static final int DEADFALL_LANDS = 30;
    public static final double DEADFALL_RADIUS = 2.3;
    /** Drift: a seam stands open beside someone, and then she is through it; the rake follows. */
    public static final int DRIFT_OPENS = 14, RAKE_LANDS = 10;
    public static final double RAKE_REACH = 3.6;

    /** Which point of the rose a spot is at: 0 is along +x, going round toward +z. */
    public static int point(double dx, double dz) {
        return Mth.floor((Math.atan2(dz, dx) / (Math.PI * 2) + 1 + .5 / POINTS) * POINTS) % POINTS;
    }
    /** The angle of a point's middle. */
    public static double angle(int point) { return point * Math.PI * 2 / POINTS; }

    /** How far the needle has still to turn at {@code t} ticks into True North, in radians: fast, then slowing onto its point. */
    public static double needleLeft(float t) {
        float k = Mth.clamp(1 - t / NORTH_SETTLES, 0, 1);
        return Math.PI * 7 * k * k * k;
    }
}
