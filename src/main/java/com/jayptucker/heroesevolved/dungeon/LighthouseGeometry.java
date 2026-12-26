package com.jayptucker.heroesevolved.dungeon;

import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.List;

/**
 * The lighthouse's numbers, in its blueprint's own cells (y up from the cellar's floor; its middle is {@link #CX}, {@link #CZ}): read by
 * the fights ({@link Lighthouse}), Sunborn's half ({@code reborn/Undercroft}), the keeper, the art and the tests.
 * {@code tools/draft-lighthouse.py} draws the tower to the same numbers, and {@code LighthouseGameTests} compares the two.
 * Angles are in degrees: 0 is east, a quarter turn is south.
 */
public final class LighthouseGeometry {
    private LighthouseGeometry() {}

    public static final int LONG = 62, WIDE = 35, HIGH = 97, CX = 44, CZ = 17;
    /** The middle of it: every floor has glass there (a grate, in the cellar), and the light goes down it. */
    public static final double MX = CX + .5, MZ = CZ + .5;
    /** The floors, each by the layer its boards are: feet are one above. */
    public static final int GROUND = 24, LAMP = 66, RISE = 14, DEEP_RISE = 8;
    public static final int[] CELLAR = {0, 8, 16}, HOUSE = {24, 38, 52};
    /** How far the rooms of the house reach from the middle, those of the cellar, the lamp room, and the light down the middle. */
    public static final double IN = 9.6, DEEP = 11.6, GLASS = 11.5, SHAFT = 1.9;

    public static final int HALL = 0, BUNKS = 1, WATCH = 2, TOP = 3;
    /**
     * (A room wakes once somebody is three blocks past the west of its box. Up here that is out in the wall, so a room wakes as soon as
     * anybody stands on its floor.)
     */
    public static final List<Dungeon.Room> ROOMS = List.of(
            new Dungeon.Room("hall", floor(HOUSE[HALL], RISE), new BoundingBox(CX + 7, GROUND + 1, CZ, CX + 9, GROUND + 3, CZ)),
            new Dungeon.Room("bunks", floor(HOUSE[BUNKS], RISE), new BoundingBox(CX, HOUSE[BUNKS] + 1, CZ - 9, CX, HOUSE[BUNKS] + 3, CZ - 7)),
            new Dungeon.Room("watch", floor(HOUSE[WATCH], RISE), new BoundingBox(CX - 9, HOUSE[WATCH] + 1, CZ, CX - 7, HOUSE[WATCH] + 3, CZ)),
            // Out through the glass, onto the gallery.
            new Dungeon.Room("lamp", new BoundingBox(CX - 15, LAMP + 1, CZ - 12, CX + 12, LAMP + 11, CZ + 12), new BoundingBox(CX - 12, LAMP + 1, CZ - 1, CX - 12, LAMP + 3, CZ + 1)));
    private static BoundingBox floor(int at, int rise) { return new BoundingBox(CX - 13, at + 1, CZ - 10, CX + 10, at + rise, CZ + 10); }

    /** The jetty, where the ground outside is as sealed as the house: nobody is anywhere they shouldn't be on it. */
    public static final BoundingBox JETTY = new BoundingBox(0, GROUND - 6, CZ - 10, CX - 14, GROUND + 6, CZ + 10);
    /** Everything under the hall's floor: Sunborn's half. */
    public static final BoundingBox UNDER = new BoundingBox(CX - 13, 0, CZ - 13, CX + 13, GROUND, CZ + 13);

    /** How far each mirror of the house turns, and how many blows (or hands) that takes; the lamp room's go over at a touch. */
    public static final int NOTCHES = 3;

    // ---------------------------------------------------------------- the watch room: his light comes down through the glass
    /** How wide the round of light is, how fast it goes over the boards (blocks a tick), how long it has to be on somebody, and how long his hand takes. */
    public static final double SPOT = 2.4, SPOT_SPEED = .13;
    public static final int SPOT_SEES = 14, SPOT_STRIKES = 26, SPOT_RESTS = 50;
    public static final float SPOT_DAMAGE = 8;

    /** The angle of {@code x, z} (cells, from the middle) in degrees, 0 to 360. */
    public static double angle(double x, double z) { double a = Math.toDegrees(Math.atan2(z, x)); return a < 0 ? a + 360 : a; }

    /** Ticks its lamp takes to go round once while nobody is up there with its keeper: slower than the dome's, and the other way. */
    public static final int SWEEP = 420;
    /** Which way the lamp looks then, in radians from east towards south. */
    public static double sweep(long gameTime, float partial) { return -(Math.floorMod(gameTime, SWEEP) + partial) / SWEEP * Math.PI * 2; }
}
