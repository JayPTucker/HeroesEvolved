package com.jayptucker.heroesevolved.dungeon;

import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * The numbers of the tunnel the 9:14 never came out of, in its blueprint's own cells (x runs into the hill, y up): read by its rooms
 * ({@link Tunnel}), the Signalman, the art and the tests. {@code tools/draft-nine-fourteen.py} draws the tunnel to the same numbers, and
 * {@code TunnelGameTests} compares the two. Times are in ticks.
 */
public final class TunnelGeometry {
    private TunnelGeometry() {}

    public static final int LONG = 194, WIDE = 35, HIGH = 28;
    /** The middle of the bore, the floor (feet are one above), and the ground outside. */
    public static final int CZ = 16, FLOOR = 3, FEET = FLOOR + 1, GROUND = 18;
    public static final double MZ = CZ + .5;
    /** Each line's distance from the middle; half of what a train takes up; and between a line's middle and either of its rails. */
    public static final int LINE = 3;
    public static final double TRAIN = 1.45, RAIL = .98;
    public static final int MOUTH = 33, LINE_END = 96, HALL = 100, HALL_END = 141, FALL = 142, FALL_END = 150, CHAMBER = 151, CHAMBER_END = 190;
    /** The west one of the two cells of each hole in the wall, and how far from the middle of the bore the open part of the line's reaches. */
    public static final int[] REFUGES = {46, 60, 88};
    public static final double BORE = 5.5, HALF = 7.5;

    public static final int ON_THE_LINE = 0, TRAIN_ROOM = 1, IN_THE_HALL = 2;
    /** The door off the end of the line into the way beside it; the heading past the engine; the foot of the air shaft. */
    private static final BoundingBox DOOR = new BoundingBox(LINE_END - 3, FEET, CZ - 7, LINE_END - 1, FEET + 3, CZ - 6),
            HEADING = new BoundingBox(FALL, FEET, CZ + 5, FALL_END, FEET + 2, CZ + 7), OUT = new BoundingBox(104, FEET, CZ + 8, 106, FEET + 3, CZ + 9);
    public static final List<Dungeon.Room> ROOMS = List.of(
            new Dungeon.Room("line", new BoundingBox(MOUTH, FEET, CZ - 7, LINE_END, FEET + 8, CZ + 7), DOOR),
            new Dungeon.Room("train", new BoundingBox(CHAMBER, FEET, 1, CHAMBER_END, GROUND - 1, WIDE - 2), HEADING),
            new Dungeon.Room("hall", new BoundingBox(HALL, FEET, CZ - 7, FALL_END, FEET + 9, CZ + 7), OUT));
    public static final List<Dungeon.Side> SIDES = List.of(
            new Dungeon.Side("cutting", -1, List.of(new BoundingBox(0, FLOOR, CZ - 11, MOUTH - 1, HIGH - 1, CZ + 14)), new BoundingBox(1, HIGH - 1, CZ, 1, HIGH - 1, CZ)),
            new Dungeon.Side("way", ON_THE_LINE, List.of(new BoundingBox(LINE_END - 3, FEET, CZ - 13, LINE_END - 1, FEET + 4, CZ - 8), new BoundingBox(LINE_END - 3, FEET, CZ - 13, CHAMBER - 1, FEET + 4, CZ - 11)), DOOR),
            new Dungeon.Side("shaft", IN_THE_HALL, List.of(new BoundingBox(101, FEET, CZ + 10, 109, HIGH - 5, CZ + 17), new BoundingBox(104, GROUND + 1, CZ + 8, 106, GROUND + 3, CZ + 10)), OUT));

    /** Where he waits outside, and where people are put who may not go in. */
    public static final Vec3 DOORSTEP = new Vec3(27.5, FEET, MZ);

    // ---------------------------------------------------------------- the light of the 9:14, still going round
    /** How long the rails sing before it, and from one time to the next; and how soon it is back once somebody is out in the long gap. */
    public static final int SINGS = 40, EVERY = 180, SOON = 66;
    /** Blocks a tick, on the line and across the hall; how long it is from its nose to its tail; and what being in front of it takes off somebody. */
    public static final double RUNS = 3, RUNS_HALL = 4, LIGHT_LONG = 37;
    public static final float LINE_HURT = 8;
    /** Where its nose waits: behind the boards at the end of the line, and beside the engine. It always runs west. */
    public static final double LINE_WAITS = LINE_END + 1.4, HALL_WAITS = FALL - 5;
    /** How far past the second hole somebody is out in the long gap, and from where they are out of it. */
    public static final double GAP_FROM = REFUGES[1] + 3, GAP_TO = REFUGES[2] - .5;
    /** Where its nose is, that many ticks after it was let go. */
    public static double nose(boolean hall, double ran) { return (hall ? HALL_WAITS : LINE_WAITS) - ran * (hall ? RUNS_HALL : RUNS); }
    /** How many ticks it takes until all of it is out of sight. */
    public static int gone(boolean hall) { return (int) Math.ceil(((hall ? HALL_WAITS - HALL : LINE_WAITS - MOUTH + 12) + LIGHT_LONG) / (hall ? RUNS_HALL : RUNS)); }
    /** The middle of line {@code n}: 0 the north one, 1 the south. */
    public static double lineZ(int n) { return MZ + (n == 0 ? -LINE : LINE); }
    /** Whether somebody at {@code x}, {@code z} is in the way of it on line {@code n}. In the narrow bore it fills its whole side; in the hall you can step off the line. */
    public static boolean inTheWay(boolean hall, int n, double x, double z) {
        double off = z - MZ, side = n == 0 ? -off : off;
        return hall ? Math.abs(z - lineZ(n)) < TRAIN + .3 : side > -.35 && side < BORE + .1;
    }

    // ---------------------------------------------------------------- the train, as it hangs
    /** One vehicle of it: its middle (x, blocks over the floor, blocks off the middle of the bore), how it is turned, and how far its front is up. It heads west. */
    public record Car(double x, double up, double off, double yaw, double pitch) {
        /** A point of its own (forward is west and x here, z to the right of that) in the blueprint's cells, {@code on} blocks further on its way. */
        public Vec3 point(double x, double y, double z, double on) {
            double c = Math.cos(pitch), s = Math.sin(pitch), a = -x * c + y * s, b = x * s + y * c;
            // (Forward is -x: what is right of that is -z.)
            double w = -z, cy = Math.cos(yaw), sy = Math.sin(yaw);
            return new Vec3(this.x - on + a * cy - w * sy, FEET + up + b, MZ + off + a * sy + w * cy);
        }
    }
    public static final List<Car> CARS = List.of(new Car(143.5, .4, 0, 0, -.05), new Car(152, 1.9, .6, .2, -.28), new Car(161.2, 1.9, -.4, -.16, .26), new Car(170.6, .2, 0, 0, .02));
    /** Where it lies once it has arrived: down on the floor, on its side of the wall, a carriage's length further on. */
    private static final List<Car> ARRIVED = List.of(new Car(133, -.12, .3, .05, 0), new Car(142.4, .05, -.5, -.08, .03), new Car(152.4, 0, .5, .09, -.02), new Car(162, 0, 0, -.03, 0));
    /** Vehicle {@code i} as it is seen at {@code time}. Held, it does move: a hair in a minute, and a shiver nobody would swear to. */
    public static Car car(int i, TrainPayload.Hang hang, double time) {
        Car c = (hang == TrainPayload.Hang.HELD ? CARS : ARRIVED).get(i);
        if (hang != TrainPayload.Hang.HELD) return c;
        double a = time * .013 + i * 2.1;
        return new Car(c.x, c.up + .012 * Math.sin(a), c.off, c.yaw + .0016 * Math.sin(a * 1.7), c.pitch + .0016 * Math.cos(a * 1.3));
    }
    /** From and to where the rails lie; under the fall they are gone. */
    public static final int[][] RAILS = {{16, LINE_END}, {HALL, FALL - 2}, {CHAMBER + 6, CHAMBER_END - 7}};

    // ---------------------------------------------------------------- who is aboard
    /** One of them: in which vehicle, where their feet are in it (forward, up, to the right of that), which way they face (0 is the way it goes), and what they look like. */
    public record Aboard(int car, double x, double y, double z, float yaw, int look, boolean child) {}
    /** The seven, in the order they are carried out in. The last is Nell, at a window of the second carriage, in the middle of a wave. */
    public static final List<Aboard> ABOARD = List.of(new Aboard(3, 1.22, 1.08, .62, 0, 45, false), new Aboard(3, -1.22, 1.08, .5, 180, 34, false), new Aboard(1, -1.7, 1.78, .62, 55, 41, false), new Aboard(1, 1.95, 1.7, .5, 215, 14, false),
            new Aboard(2, 1.8, 1.74, .62, 160, 29, false), new Aboard(2, -2, 1.66, .5, -20, 26, false), new Aboard(2, -.5, 1.77, .93, 82, 54, true));
    public static final int NELL = ABOARD.size() - 1;
}
