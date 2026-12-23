package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.outpost.OutpostStructure;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;

/**
 * Noonday in Volume Two, Chapter One (docs/volume-two-chapter-one.md, "The ending"): the locked hall under it, the way up out of
 * it, and the reactor room at the top of its tower with the door that only shuts from the inside, place by place and tick by
 * tick. Read by the scenes ({@link DeepHall}, {@link LastRun}, {@link IronDoor}), the lenses ({@code client/reborn/HallFilm},
 * {@code DoorFilm}) and the drawing ({@code client/effects/setpiece/TowerArt}). Every place is a point of Noonday's own drawing
 * ({@code tools/generate-outposts.py}; {@link OutpostStructure.Site#point}): x east, z south, its gate at the north.
 */
public final class TowerGeometry {
    private TowerGeometry() {}

    /** The site told by its first block and how it is turned, as the films' payload carries it. */
    public static OutpostStructure.Site site(BlockPos origin, int turn) { return new OutpostStructure.Site(origin, Rotation.values()[turn & 3]); }
    public static Vec3 at(OutpostStructure.Site s, Vec3 in) { return s.point(in.x, in.y, in.z); }

    // ---------------------------------------------------------------- the place

    /** Its fence, corner to corner; how near it nobody comes without the team; how far from it the rest of them count as there. */
    public static final int WIDE = 41, DEEP = 62;
    public static final double KEEP = 24, ROUND = 48;
    /** Where the tower's own drawings ({@code outpost/noonday_tower}, {@code _after}) begin in it. */
    public static final BlockPos HEAD = new BlockPos(8, 18, 47);

    // ---- the hall
    /** The door to it, at the foot of the stair: three wide, four high, its outside to the south. */
    public static final int HALL_X = 24, HALL_Y = 8, HALL_Z = 26;
    /** The table the sun lies on, how far across it is, the case beside it, and the middle of the hall. */
    public static final Vec3 TABLE = new Vec3(20.5, 2.02, 18.5), CASE = new Vec3(20.5, 2, 14.5), HALL = new Vec3(20.5, 5, 19.5);
    public static final double TABLE_R = 2.35;
    /** Where the First stands, behind the case with the table between it and them, and where everybody does, on the gallery inside the door. */
    public static final Vec3 FIRST = new Vec3(20.5, 1, 12.1);
    private static final double[][] HALL_MARKS = {{25.5, 24.5}, {24.2, 24.8}, {26.8, 24.8}, {22.9, 24.5}, {21.6, 24.9}, {28.1, 24.5}, {19.2, 24.6}, {29.4, 24.9}, {17.9, 24.5}, {30.6, 24.5}};
    public static Vec3 hallMark(int i) { double[] m = HALL_MARKS[i % HALL_MARKS.length]; return new Vec3(m[0], 7, m[1]); }

    // ---- the way the light comes down: its middle is as high as it is far south, less sixteen
    public static final double SHAFT_FROM = 18.5, SHAFT_TO = 50;
    public static Vec3 shaft(double z) { return new Vec3(20.5, z - 15.5, z); }

    // ---- the room at the top (people stand at 33)
    public static final double FLOOR = 33;
    /** The room inside its walls, and the doorway in the west one. */
    public static final double ROOM_X0 = 14, ROOM_X1 = 27, ROOM_Z0 = 50, ROOM_Z1 = 59, ROOM_TOP = 43, DOOR_X = 14, DOOR_Z0 = 53, DOOR_Z1 = 56;
    /** The heart of the reactor, its cage round it, and what the blast comes from. */
    public static final Vec3 HEART = new Vec3(20.5, 38.4, 54.5), BLAST = new Vec3(23.5, 37, 54.5);
    /** Her pod, against it, and the gauges on the south wall. */
    public static final BlockPos POD = new BlockPos(18, 33, 54);
    public static final int GAUGE_X0 = 18, GAUGE_X1 = 22, GAUGE_Y0 = 34, GAUGE_Y1 = 35, GAUGE_Z = 59;
    /** The middle of the small window in the shut door, and how thick the iron is. */
    public static final Vec3 WINDOW = new Vec3(14.25, 34.5, 54.5);
    public static final double IRON = .5;
    /** The balcony, where they come to her from. */
    public static final Vec3 BALCONY = new Vec3(10.9, 33, 54.5);
    /** The force field: round this, this far out, and this high over their feet. */
    public static final Vec3 FIELD = new Vec3(10.3, 33, 54.5);
    public static final double FIELD_R = 4.4;

    /** Whether a point of the drawing is in the room (its light drowns every power there), or at its door. */
    public static boolean inRoom(double x, double y, double z) { return x > ROOM_X0 - .6 && x < ROOM_X1 + 1 && z > ROOM_Z0 - 1 && z < ROOM_Z1 + 1 && y > FLOOR - 1.5 && y < ROOM_TOP + .5; }
    /** On the balcony by the door, or further: they have got there. */
    public static boolean reached(double x, double y, double z) { return inRoom(x, y, z) || y > FLOOR - .6 && y < FLOOR + 6 && x > 8.5 && x < 14 && z > 48 && z < 61; }

    // ---------------------------------------------------------------- the run

    /** Where whoever falls is put back: the last of these they have got to, each with the least height it is reached at. */
    public static final Vec3[] STAIRS = {new Vec3(25.5, 7, 24.5), new Vec3(25.5, 17, 37), new Vec3(20.5, 17, 47.6), new Vec3(17.5, 22, 51.5), new Vec3(20.5, 27, 53.5), new Vec3(23.5, 27, 59.5)};
    /** Which of {@link #STAIRS} somebody at this point of the drawing has got to, or -1 (in the air on the way: whatever they had). */
    public static int stairs(double x, double y, double z) {
        boolean tower = x > 13 && x < 28 && z > 48 && z < 61.5;
        if (y >= 26.5 && z >= 59 && tower) return 5;
        if (y >= 26.5 && tower) return 4;
        if (y >= 21.5 && tower) return 3;
        if (y >= 16.5 && z > 42) return 2;
        if (y >= 16.5) return 1;
        return y >= 6.5 && y < 12 ? 0 : -1;
    }
    /** Where the Endborn step out of the dark, a few at a time, as somebody comes this near. */
    public static final Vec3[] STEP_OUT = {new Vec3(28.5, 17, 38.5), new Vec3(14.5, 17, 29.5), new Vec3(10.5, 17, 38.5), new Vec3(18.5, 17, 44.5), new Vec3(25.5, 17, 47.5), new Vec3(22.5, 17, 56.5), new Vec3(22.5, 27, 56.5), new Vec3(14.5, 33, 60.5)};
    public static final double STEPS_OUT = 13;

    // ---------------------------------------------------------------- the hall's film, in ticks

    /** The open case; the sun on the table; up the shaft; who is at the top of it; the First; its three lines; it folds; the lamps go; the last one is out. */
    public static final int CASE_AT = 52, SUN_AT = 114, UP_AT = 200, HER_AT = 236, FIRST_AT = 276, READ = 290, BURNS = 364, NOON = 462, LEAVES = 512, DARK = 520, OUT_BY = 556, HALL_END = 582;

    // ---------------------------------------------------------------- the door's film, in ticks

    /** The gauges; Lily behind the glass; the runner goes in, their light goes out, they are at the glass; it clears, it opens, she is in their arms. */
    public static final int GAUGES = 50, SEES = 92, GOES = 130, DROWNS = 141, HANDS = 185, CLEARS = 250, OPENS = 268, FALLS = 274, CAUGHT = 298, RUNS = 312, OUT = 366;
    /** No wheel on this side; she reads the dials; she goes back in; one of them starts after her; what she says. */
    public static final int NO_WHEEL = 380, DIALS = 440, BACK_IN = 496, STARTS = 508, SAYS_1 = 522, SAYS_2 = 604, SAYS_3 = 724;
    /** The scarf; what to tell him; both hands on the wheel, and it moves; everything hangs; she shakes her head; their light goes out; it is shut. */
    public static final int THROWS = 812, CATCHES = 836, TELLS = 842, LEANS = 892, MOVES = 900, SLOW = 908, DIMS = 984, SHAKES = 962, SHUT = 1018;
    /** They hit it; her hand on the window; dragged back; the curtains join; bright blue; white. */
    public static final int HITS = 1022, WINDOW_AT = 1076, DRAGGED = 1122, CURTAINS = 1140, JOINED = 1176, BLUE = 1192, WHITE = 1212;
    /** The far side of the tower goes; it burns out, the field closes; the door by itself; the last words; the sky; its letters; the end. */
    public static final int GONE = 1222, INSIDE = 1290, BURNS_OUT = 1348, CLOSES = 1384, ALONE = 1396, LAST_WORDS = 1452, SKY = 1520, LETTERS = 1556, DOOR_END = 1720;

    /** How far shut the door is at {@code t}, 0 to 1: a lurch as it comes free, and then it never slows. */
    public static float shuts(float t) {
        if (t <= MOVES) return 0;
        if (t >= SHUT) return 1;
        float u = (t - MOVES) / (SHUT - MOVES);
        return Math.min(1, .94F * u + .06F * (1 - (1 - u) * (1 - u)) );
    }
    /** Where the door's leading edge is, along z. */
    public static double edge(float t) { return DOOR_Z0 + (DOOR_Z1 - DOOR_Z0) * shuts(t); }

    // ---- who stands where. A key: the tick, x, z. Between two of them somebody walks or runs, easing off and up.

    private static final double[][] RUNNER = {{0, 9.7, 54.5}, {GOES, 9.7, 54.5}, {DROWNS, 13.6, 54.5}, {DROWNS + 26, 16.9, 54.5}, {OPENS - 6, 16.9, 54.5}, {FALLS + 6, 16.1, 54.5}, {RUNS, 16.1, 54.5},
            {RUNS + 26, 12.9, 54.6}, {OUT + 4, 10.7, 49.2}, {MOVES + 4, 10.7, 49.2}, {MOVES + 62, 10.95, 52.6}, {SHUT - 8, 12.75, 54.8}, {HITS, 13.55, 54.75}, {HITS + 8, 13.35, 54.7}, {WINDOW_AT - 14, 13.35, 54.7}, {WINDOW_AT - 3, 13.4, 54.06}, {DRAGGED, 13.4, 54.06}, {DRAGGED + 34, 9.7, 53.3}},
            AURORA = {{0, 10.5, 53.1}, {GOES + 14, 10.5, 53.1}, {GOES + 26, 13.4, 54}, {GOES + 48, 16.9, 53.4}, {OPENS, 16.9, 53.4}, {RUNS + 4, 16.2, 53.3}, {RUNS + 22, 13, 54}, {OUT - 6, 9.8, 53}, {DRAGGED + 4, 9.8, 53}, {CURTAINS, 11.7, 54.5}},
            SUNBORN = {{0, 10.5, 55.9}, {GOES + 17, 10.5, 55.9}, {GOES + 30, 13.4, 55}, {GOES + 52, 16.9, 55.6}, {OPENS, 16.9, 55.6}, {RUNS + 10, 16.1, 55.7}, {RUNS + 30, 13, 55}, {OUT + 2, 10.1, 55.9}, {JOINED - 14, 10.1, 55.9}, {JOINED + 4, 10.75, 54.5}},
            /* Nobody else there to turn to the door, to start after her and to drag the runner off it: the Sunborn does, and then sees who is holding the blast back. */
            DRAGS = {{0, 10.5, 55.9}, {GOES + 17, 10.5, 55.9}, {GOES + 30, 13.4, 55}, {GOES + 52, 16.9, 55.6}, {OPENS, 16.9, 55.6}, {RUNS + 10, 16.1, 55.7}, {RUNS + 30, 13, 55}, {OUT + 2, 10.1, 55.9}, {NO_WHEEL - 8, 10.1, 55.9},
                    {NO_WHEEL + 8, 12.95, 53.75}, {DIALS - 8, 12.95, 53.75}, {DIALS + 10, 10.6, 56.3}, {STARTS, 10.6, 56.3}, {STARTS + 14, 12.3, 55.3}, {SAYS_2 - 20, 12.3, 55.3}, {SAYS_2 + 6, 10.4, 56}, {DRAGGED - 14, 10.4, 56},
                    {DRAGGED - 2, 12.6, 54.3}, {DRAGGED + 32, 9.9, 54.2}, {JOINED - 12, 9.9, 54.2}, {JOINED + 4, 10.75, 54.5}},
            FIRST_OTHER = {{0, 9.5, 51.9}, {GOES + 18, 9.5, 51.9}, {GOES + 34, 13.4, 54.1}, {GOES + 46, 15.1, 54}, {GOES + 60, 15.8, 52.3}, {RUNS + 8, 15.8, 52.3}, {RUNS + 20, 15.1, 54}, {RUNS + 32, 13.2, 54.2}, {OUT + 4, 10.6, 56.9}, {NO_WHEEL - 6, 10.6, 56.9}, {NO_WHEEL + 10, 12.95, 53.75},
                    {DIALS - 8, 12.95, 53.75}, {DIALS + 12, 10.8, 56.7}, {STARTS, 10.8, 56.7}, {STARTS + 14, 12.3, 55.3}, {SAYS_2 - 20, 12.3, 55.3}, {SAYS_2 + 6, 11, 56.8}, {DRAGGED - 14, 11, 56.8}, {DRAGGED - 2, 12.7, 54.2}, {DRAGGED + 32, 9.7, 54.6}},
            /* Only the two whose light it takes: the one who ran gives it the sun as well. */
            LENDS_TOO = {{DRAGGED, 13.4, 54.06}, {DRAGGED + 28, 9.9, 54.6}, {JOINED - 12, 9.9, 54.6}, {JOINED + 4, 10.75, 54.5}};
    /** Everybody after the first of the others: where they wait, where they crowd in, and where they get out to. */
    private static final double[][] WAIT = {{9.5, 57.2}, {11, 57.8}, {11, 51.4}, {9.6, 58.6}, {9.5, 50.4}, {11.1, 59.2}, {10.9, 50}},
            IN = {{15.8, 56.8}, {15.2, 57.8}, {15.4, 53.4}, {16.6, 57.6}, {15.4, 55.6}, {14.9, 56.8}, {17.2, 57}},
            FAR_BACK = {{9.5, 57.6}, {10.9, 58.6}, {9.4, 52.1}, {9.6, 58.9}, {9.4, 50.3}, {11.2, 59.4}, {9.5, 51.2}},
            /* The door is three blocks wide, and they all go through it at once, twice: how long each holds back, and where across it they go, so that nobody runs through anybody (looked for, not drawn). */
            GETS_IN = {{10, 55.4}, {0, 54.6}, {14, 54.2}, {2, 53.8}, {18, 54.6}, {10, 54.2}, {6, 54.6}},
            GETS_OUT = {{-2, 55.4}, {18, 54.6}, {-6, 54.6}, {2, 55}, {-4, 55}, {14, 54.6}, {6, 54.6}};

    /** Which part somebody plays: the one who runs, who holds up the light, who gives it the sun, one of the rest (from {@link #REST} on), or, with only two there, the run and the sun both. */
    public static final int RUNS_IN = 0, SHIELDS = 1, LENDS = 2, REST = 3, BOTH = 99;
    /** Where part {@code part} is at {@code t}; {@code alone}: there is nobody there but the three of them. */
    public static Vec3 mark(int part, boolean alone, float t) {
        return switch (part) {
            case RUNS_IN -> along(RUNNER, t);
            case SHIELDS -> along(AURORA, t);
            case LENDS -> along(alone ? DRAGS : SUNBORN, t);
            case REST -> along(FIRST_OTHER, t);
            case BOTH -> along(t < DRAGGED ? RUNNER : LENDS_TOO, t);
            default -> {
                int i = (part - REST - 1) % WAIT.length;
                double in = GETS_IN[i][0], to = GETS_IN[i][1], out = GETS_OUT[i][0], by = GETS_OUT[i][1];
                double[][] keys = {{0, WAIT[i][0], WAIT[i][1]}, {GOES + 22 + in, WAIT[i][0], WAIT[i][1]}, {GOES + 40 + in, 13.4, to}, {GOES + 50 + in, 15.1, to}, {GOES + 64 + in, IN[i][0], IN[i][1]},
                        {RUNS + out, IN[i][0], IN[i][1]}, {RUNS + 12 + out, 15.1, by}, {RUNS + 22 + out, 13.2, by}, {RUNS + 46 + out, FAR_BACK[i][0], FAR_BACK[i][1]}};
                yield along(keys, t);
            }
        };
    }
    /** Lily: out of the glass, out with them, and back in; then with the door, a hand's breadth ahead of its edge, and at last behind the window. */
    public static Vec3 lily(float t) {
        if (t < FALLS) return new Vec3(18.5, FLOOR + .06, 54.5);
        if (t < BACK_IN) return along(new double[][] {{FALLS, 18.45, 54.5}, {CAUGHT, 16.62, 54.5}, {RUNS, 16.62, 54.5}, {RUNS + 24, 13.7, 54.5}, {OUT - 2, 11.6, 54.4}}, t);
        if (t < LEANS - 16) return along(new double[][] {{BACK_IN, 11.6, 54.4}, {BACK_IN + 18, 14.95, 54.3}}, t);
        if (t < MOVES) return along(new double[][] {{LEANS - 16, 14.95, 54.3}, {LEANS - 2, 15.02, 53.25}}, t);
        if (t < SHUT) return new Vec3(15.02, FLOOR, Math.min(55.5, edge(t) + .25));
        return along(new double[][] {{SHUT, 15.02, 55.5}, {SHUT + 26, 14.98, 54.44}}, t);
    }
    /** Which way she looks in it, in the drawing's own degrees (90 is west, at them; 270 is east, into the room). */
    public static float lilyYaw(float t) {
        if (t < RUNS) return 90;
        if (t < OUT) return Mth.lerp(smooth(t, RUNS, RUNS + 6), 90, 88);
        if (t < BACK_IN) return Mth.lerp(smooth(t, OUT, OUT + 14), 88, 264);
        if (t < SAYS_1 - 10) return 264;
        if (t < LEANS - 16) return Mth.lerp(smooth(t, SAYS_1 - 10, SAYS_1 - 2), 264, 90);
        // At the wheel: turned to it, and leaning along with it.
        return Mth.lerp(smooth(t, LEANS - 16, LEANS - 4), 90, 118) - 28 * smooth(t, SHUT, SHUT + 16);
    }

    private static Vec3 along(double[][] keys, float t) {
        if (t <= keys[0][0]) return new Vec3(keys[0][1], FLOOR, keys[0][2]);
        for (int i = 1; i < keys.length; i++) {
            if (t > keys[i][0]) continue;
            double[] a = keys[i - 1], b = keys[i];
            // Easing only where somebody starts from rest or comes to it: through a key they are still moving at, straight on.
            boolean rests = i < 2 || same(keys[i - 2], a), stops = i == keys.length - 1 || same(b, keys[i + 1]);
            double u = (t - a[0]) / (b[0] - a[0]);
            u = rests && stops ? u * u * (3 - 2 * u) : rests ? u * u * (2 - u) : stops ? 1 - (1 - u) * (1 - u) * (1 + u) : u;
            return new Vec3(Mth.lerp(u, a[1], b[1]), FLOOR, Mth.lerp(u, a[2], b[2]));
        }
        double[] z = keys[keys.length - 1];
        return new Vec3(z[1], FLOOR, z[2]);
    }
    private static boolean same(double[] a, double[] b) { return Math.abs(a[1] - b[1]) + Math.abs(a[2] - b[2]) < .02; }

    /** 0 to 1 over {@code from} to {@code to}, easing in and out. */
    public static float smooth(float t, float from, float to) { float x = Mth.clamp((t - from) / (to - from), 0, 1); return x * x * (3 - 2 * x); }
}
