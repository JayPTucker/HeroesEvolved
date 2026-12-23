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
    /** The heart of the reactor, its cage round it. */
    public static final Vec3 HEART = new Vec3(20.5, 38.4, 54.5);
    /**
     * The button that shuts the door, and the middle of its face: at the back of the room, on the south wall past the gauges, ten blocks from the
     * door it shuts (Jay, December 23, 2026: "further back in the room. This would give more reason for her to run in and press it").
     */
    public static final BlockPos BUTTON = new BlockPos(24, 34, 58);
    public static final Vec3 PUSH = new Vec3(24.5, 34.5, 58.64);
    /** Her pod, against it, and the gauges on the south wall. */
    public static final BlockPos POD = new BlockPos(18, 33, 54);
    public static final int GAUGE_X0 = 18, GAUGE_X1 = 22, GAUGE_Y0 = 34, GAUGE_Y1 = 35, GAUGE_Z = 59;
    /** The middle of the small window in the shut door, and how thick the iron is. */
    public static final Vec3 WINDOW = new Vec3(14.25, 34.5, 54.5);
    public static final double IRON = .5;
    /** How far the middle of the door ends up bowed out of its frame: what a model turned by 22.5 degrees comes to ({@code tools/generate-noon-ironwork.py}). */
    public static final float BOWED = .4142F;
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

    /** Lily behind the glass; the runner goes in, their light goes out, they are at the glass; it clears, it opens, she is in their arms. */
    public static final int SEES = 50, GOES = 88, DROWNS = GOES + 11, HANDS = GOES + 55, CLEARS = HANDS + 65, OPENS = CLEARS + 18, FALLS = OPENS + 6, CAUGHT = FALLS + 24;
    /**
     * Her glass is open, and that sets it off: the Endborn rigged it so. She tells them; every needle goes past the red; there isn't much time; they
     * run. (Jay, December 23, 2026: she "needs to tell us we don't have much time and the whole place is rigged to explode once she leaves her pod -
     * thats why she runs in". Nothing in there is wrong before that.)
     */
    public static final int RIGGED = CAUGHT + 6, NEEDLES = RIGGED + 36, HURRY = RIGGED + 76, RUNS = HURRY + 38, OUT = RUNS + 54;
    /**
     * No button on this side; she reads the dials, and sees where it is; and, without a word, she runs back in, all the way to the back of the
     * room, and hits it; and as its bolts let go, one of them starts after her, and the door shoots out. (She shuts it first. What else she has
     * to say, she says through its window.)
     */
    public static final int NO_BUTTON = RUNS + 68, DIALS = NO_BUTTON + 60, BACK_IN = DIALS + 56, SLAMS = BACK_IN + 54, MOVES = SLAMS + 12, STARTS = MOVES - 15;
    /** Her scarf, thrown to them the length of the room; the runner throws their light out, and everything goes red and all but stops; they run. */
    public static final int THROWS = SLAMS + 7, SLOW = MOVES + 10, FLIES = SLOW + 11;
    /** Her scarf has got as far as the gap; she shakes her head; the runner's hand shuts on the scarf, and not on her; the reactor's light puts theirs out; it is shut. */
    public static final int NEARS = FLIES + 23, SHAKES = FLIES + 46, DIMS = FLIES + 100, CATCHES = DIMS - 4, SHUT = DIMS + 8;
    /** They hit it, and whoever ran shouts in to her; the Sunborn gathers the sun, the runner gets out of its way, all of it goes at the door, and it is spent. */
    public static final int HITS = SHUT + 4, PLEADS = HITS + 8, GATHERS = HITS + 34, SHIES = HITS + 50, BLASTS = GATHERS + 30, FADES = BLASTS + 28;
    /** Her hand on the window; she is sorry; what she says through it, and what to tell him. */
    public static final int WINDOW_AT = FADES + 44, SORRY = WINDOW_AT + 12, SAYS_1 = SORRY + 60, SAYS_2 = SAYS_1 + 82, SAYS_3 = SAYS_2 + 120, TELLS = SAYS_3 + 90;
    /** Where the sun is thrown at the door, on the outside of it: over her window and to one side, so that none of it is thrown at her. All it leaves is a mark there ({@code tools/generate-noon-ironwork.py}, {@code MARK}). */
    public static final Vec3 MARK = new Vec3(13.98, 35.55, 53.85);
    /** Dragged back; the curtains join; bright blue. */
    public static final int DRAGGED = TELLS + 92, CURTAINS = DRAGGED + 18, JOINED = CURTAINS + 36, BLUE = JOINED + 16;
    /** Inside, it fills the room; she is a shadow in the window; and there is only light in it. */
    public static final int FILLS = BLUE + 18, SHADOW = FILLS + 52, WHITE = SHADOW + 40;
    /** It hits the door; the whole place shakes, inside and from the yard; what gets out is on them; it nearly has them; it is spent. */
    public static final int STRIKES_IT = WHITE + 6, QUAKES = STRIKES_IT + 58, YARD = QUAKES + 34, LEAKS = YARD + 40, NEARLY = LEAKS + 50, SPENT = NEARLY + 26;
    /**
     * The field closes; the door by itself; whoever ran, and what is in their hand; all of them stand in front of it, seen from
     * straight in front; her name; the lens goes up the wall; it is at the letters on it; the end.
     */
    public static final int CLOSES = SPENT + 16, ALONE = CLOSES + 12, HOLDS_IT = ALONE + 44, TOGETHER = HOLDS_IT + 38, LAST_WORDS = TOGETHER + 34, RISES = LAST_WORDS + 44, LETTERS = RISES + 100;
    /**
     * The lens goes up past the title without stopping at it, and off the top of the tower, until there is only sky; a crack in
     * the sky, a long way off, and a worse one; it tears open; somebody comes out of it, burning; it shuts behind them; they strike,
     * a long way off; the end. (The user: "when it passes the title card and goes to the sky ... we should see a breach/rift open
     * in the sky - someone else falling from the sky in the distance", and then "Use the same animations and stuff as like the
     * houses / builds falling", "flying down at a 45 degree angle far from us", "it doesnt need to stop on the chapter title".
     * It is Claire, too far off for anybody to be sure of it, and nothing here says so: no name and no word.)
     */
    public static final int OVER = LETTERS + 110, CRACKS = OVER - 14, WORSE = CRACKS + 16, TEARS = WORSE + 16, SOMEONE = TEARS + 14, HEALS = SOMEONE + 30, LOST = SOMEONE + 84, DOOR_END = LOST + 54;
    /** How high the lens is while it looks straight at the door, and by the time there is only sky. */
    public static final double LOW = 35.15, SKY = 60;
    /** How fast it goes past the title, and how fast it still goes once it is up there, in blocks a tick. */
    private static final double PAST = .05, DRIFTS = .03;
    /** How high the lens is from {@link #RISES} on: up the wall, past the title (slower there, and never still), then faster off the top of the tower. */
    public static double climbs(float t) {
        if (t <= RISES) return LOW;
        if (t < LETTERS) return glide(LOW, TITLE_AT.y, 0, PAST, LETTERS - RISES, t - RISES);
        if (t < OVER) return glide(TITLE_AT.y, SKY, PAST, DRIFTS, OVER - LETTERS, t - LETTERS);
        return SKY + DRIFTS * 100 * (1 - Math.exp((OVER - t) / 100));
    }
    /** From {@code a} to {@code b} in {@code n} ticks, going at {@code v0} as it starts and at {@code v1} as it gets there. */
    private static double glide(double a, double b, double v0, double v1, double n, double t) {
        double u = t / n, u2 = u * u, u3 = u2 * u;
        return a * (2 * u3 - 3 * u2 + 1) + v0 * n * (u3 - 2 * u2 + u) + b * (3 * u2 - 2 * u3) + v1 * n * (u3 - u2);
    }
    /**
     * Where it breaks, in degrees round to the right of the middle of the picture and up from level: its middle, and how far up
     * and down from that it goes. And where whoever comes out of it is at first, and about where they strike (each player's own
     * land has the last word: {@code DoorFilm.Sky.falls}).
     */
    public static final float RIFT_ROUND = -12, RIFT_UP = 17, RIFT_HALF = 9, FALLS_FROM = 15.5F, FALLS_TO = -10;
    /** How far round they strike, if that is {@code to} degrees up from level: as far across as down, which is forty-five degrees. */
    public static float lands(float to) { return RIFT_ROUND + FALLS_FROM - to; }

    /** How far it has cracked, 0 to 1: some of the way at the first blow, and all of it at the second. */
    public static float cracked(float t) { return .45F * out((t - CRACKS) / 6) + .55F * out((t - WORSE) / 6); }
    /** How wide it stands open, 0 to 1 (a little more as it is thrown open), and shut again once they are out. */
    public static float torn(float t) {
        float u = Mth.clamp((t - TEARS) / 13, 0, 1);
        return (out(u) + .14F * (float) Math.sin(u * Math.PI)) * (1 - smooth(t, HEALS, HEALS + 26));
    }
    /** How far down they are, 0 to 1 of the way (over 1 once they have struck; below 0 before they are out): {@code BuildGeometry.at} has where that is, as it has for a house. */
    public static float down(float t) { return (t - SOMEONE) / (LOST - SOMEONE); }
    private static float out(float k) { k = 1 - Mth.clamp(k, 0, 1); return 1 - k * k * k; }

    /** The next chapter's title, on the wall over the door: the middle of it, and how wide its picture is there (the lettering is nearly all of that, and a quarter as high). */
    public static final Vec3 TITLE_AT = new Vec3(12.97, 40.5, 54.5);
    public static final double TITLE_WIDE = 10.4;

    /** How much of its way the door has gone as the red takes hold of it, and as the red lets go. */
    private static final float SHOT = .62F, HUNG = .86F;
    /** How far shut the door is at {@code t}, 0 to 1: it shoots out, all but stops while the runner holds the light, and slams the rest. */
    public static float shuts(float t) {
        if (t <= MOVES) return 0;
        if (t >= SHUT) return 1;
        if (t <= SLOW) { float u = (t - MOVES) / (SLOW - MOVES); return SHOT * u * (1.25F - .25F * u); }
        // (What is left of its speed goes in a tick or two: it is thick iron, and then it is only creeping.)
        if (t <= DIMS) { float carries = .06F * (1 - (float) Math.exp((SLOW - t) / .6F)); return SHOT + carries + (HUNG - SHOT - .06F) * (t - SLOW) / (DIMS - SLOW); }
        float u = (t - DIMS) / (SHUT - DIMS);
        return HUNG + (1 - HUNG) * u * (.3F + .7F * u);
    }
    /** Where the door's leading edge is, along z. */
    public static double edge(float t) { return DOOR_Z0 + (DOOR_Z1 - DOOR_Z0) * shuts(t); }

    /** How far the middle of the door is pushed out of its frame at {@code t}: most of it at the first blow, and the rest a groan at a time. It never goes back. */
    public static float bows(float t) {
        if (t <= STRIKES_IT) return 0;
        float out = .27F * (1 - (float) Math.exp((STRIKES_IT - t) / 2.2F));
        for (int i = 0; i < GROANS.length; i++) out += (BOWED - .27F) / GROANS.length * smooth(t, GROANS[i], GROANS[i] + 5);
        return Math.min(out, BOWED);
    }
    /** When it gives a little more. */
    public static final int[] GROANS = {STRIKES_IT + 18, STRIKES_IT + 34, STRIKES_IT + 47};
    /** The tick it is as far out as it will go, and is a bowed door in the world. */
    public static final int SET = STRIKES_IT + 54;
    /** How much of what is in there gets out round it, 0 to 1: a hiss at first, all it can by the time it nearly has them, and then no more. */
    public static float leaks(float t) {
        return smooth(t, STRIKES_IT + 1, STRIKES_IT + 7) * (.35F + .3F * smooth(t, QUAKES - 10, LEAKS) + .35F * smooth(t, NEARLY - 26, NEARLY - 4)) * (1 - smooth(t, NEARLY + 8, SPENT));
    }
    /** How well the two of them hold it back, 1 to 0: it is all but gone at {@link #NEARLY}. */
    public static float holds(float t) { return 1 - .35F * smooth(t, STRIKES_IT + 4, LEAKS) * (1 - smooth(t, SPENT - 6, SPENT + 6)) - .5F * smooth(t, LEAKS + 14, NEARLY) * (1 - smooth(t, NEARLY + 6, SPENT)); }
    /** How hot the door is, 0 to 1: white by the time it has stopped giving, and only slowly cold again. */
    public static float heat(float t) {
        if (t < STRIKES_IT) return 0;
        return t < SPENT ? .3F + .7F * smooth(t, STRIKES_IT, STRIKES_IT + 40) : Math.max(.34F, (float) Math.exp((SPENT - t) / 240F));
    }
    /** Where the face of the field is, in front of whoever holds it up: how far out of its own middle it still stands on the door's side. */
    public static double face(float t) {
        double pushed = smooth(t, STRIKES_IT + 2, STRIKES_IT + 10) * (1 - smooth(t, SPENT - 4, SPENT + 10));
        return FIELD_R * (1 - .34 * pushed) - .75 * smooth(t, LEAKS + 10, NEARLY) * (1 - smooth(t, NEARLY + 5, SPENT));
    }

    // ---- who stands where. A key: the tick, x, z. Between two of them somebody walks or runs, easing off and up.
    // (Whoever starts after her at STARTS stops short of the doorway, and to the south of it: the lens is in front of the gap, and then the runner is.)

    private static final double[][] RUNNER = {{0, 9.7, 54.5}, {GOES, 9.7, 54.5}, {DROWNS, 13.6, 54.5}, {DROWNS + 26, 16.9, 54.5}, {OPENS - 6, 16.9, 54.5}, {FALLS + 6, 16.1, 54.5}, {RUNS, 16.1, 54.5},
            {RUNS + 26, 12.9, 54.6}, {OUT + 4, 10.7, 49.2}, {FLIES, 10.7, 49.2}, {FLIES + 48, 10.95, 52.6}, {DIMS, 12.95, 54.75}, {HITS, 13.55, 54.75}, {HITS + 8, 13.35, 54.7}, {SHIES, 13.35, 54.7}, {SHIES + 6, 12.6, 55.2}, {SHIES + 13, 12.55, 56.2}, {FADES + 22, 12.55, 56.2}, {FADES + 32, 12.5, 55.2}, {WINDOW_AT - 3, 13.4, 54.06}, {DRAGGED, 13.4, 54.06}, {DRAGGED + 34, 9.7, 53.3}, {TOGETHER + 2, 9.7, 53.3}, {TOGETHER + 32, 11.9, 54.5}},
            AURORA = {{0, 10.5, 53.1}, {GOES + 14, 10.5, 53.1}, {GOES + 26, 13.4, 54}, {GOES + 42, 15.3, 54.1}, {RUNS + 4, 15.3, 54.1}, {RUNS + 22, 13, 54}, {OUT - 6, 9.8, 53}, {DRAGGED + 4, 9.8, 53}, {CURTAINS, 11.7, 54.5}, {TOGETHER - 2, 11.7, 54.5}, {TOGETHER + 18, 11, 52.9}},
            SUNBORN = {{0, 10.5, 55.9}, {GOES + 17, 10.5, 55.9}, {GOES + 30, 13.4, 55}, {GOES + 48, 16, 55.8}, {RUNS + 10, 16, 55.8}, {RUNS + 30, 13, 55}, {OUT + 2, 10.1, 55.9}, {GATHERS - 6, 10.1, 55.9}, {GATHERS + 8, 10.6, 54.35}, {FADES + 16, 10.6, 54.35}, {FADES + 34, 10.1, 55.9}, {JOINED - 14, 10.1, 55.9}, {JOINED + 4, 10.75, 54.5}, {TOGETHER - 2, 10.75, 54.5}, {TOGETHER + 18, 11, 56.1}},
            /* Nobody else there to turn to the door, to start after her and to drag the runner off it: the Sunborn does, and then sees who is holding the blast back. */
            DRAGS = {{0, 10.5, 55.9}, {GOES + 17, 10.5, 55.9}, {GOES + 30, 13.4, 55}, {GOES + 48, 16, 55.8}, {RUNS + 10, 16, 55.8}, {RUNS + 30, 13, 55}, {OUT + 2, 10.1, 55.9}, {NO_BUTTON - 8, 10.1, 55.9},
                    {NO_BUTTON + 8, 12.95, 53.75}, {DIALS - 8, 12.95, 53.75}, {DIALS + 10, 10.6, 56.3}, {STARTS, 10.6, 56.3}, {STARTS + 14, 11.5, 55.85}, {GATHERS - 7, 11.5, 55.85}, {GATHERS + 8, 10.6, 54.35}, {FADES + 16, 10.6, 54.35}, {FADES + 34, 10.4, 56}, {DRAGGED - 14, 10.4, 56},
                    {DRAGGED - 2, 12.6, 54.3}, {DRAGGED + 32, 9.9, 54.2}, {JOINED - 12, 9.9, 54.2}, {JOINED + 4, 10.75, 54.5}, {TOGETHER - 2, 10.75, 54.5}, {TOGETHER + 18, 11, 56.1}},
            FIRST_OTHER = {{0, 9.5, 51.9}, {GOES + 18, 9.5, 51.9}, {GOES + 34, 13.4, 54.1}, {GOES + 46, 15.05, 53.42}, {GOES + 60, 15.8, 52.3}, {RUNS + 8, 15.8, 52.3}, {RUNS + 20, 15.1, 54}, {RUNS + 32, 13.2, 54.2}, {OUT + 4, 10.6, 56.9}, {NO_BUTTON - 6, 10.6, 56.9}, {NO_BUTTON + 10, 12.95, 53.75},
                    {DIALS - 8, 12.95, 53.75}, {DIALS + 12, 10.8, 56.7}, {STARTS, 10.8, 56.7}, {STARTS + 14, 11.5, 55.85}, {HITS + 16, 11.5, 55.85}, {HITS + 42, 11, 56.8}, {DRAGGED - 14, 11, 56.8}, {DRAGGED - 2, 12.7, 54.2}, {DRAGGED + 32, 9.7, 54.6}, {TOGETHER - 2, 9.7, 54.6}, {TOGETHER + 20, 10.5, 57.2}},
            /* Only the two whose light it takes: the one who ran gives it the sun as well. */
            LENDS_TOO = {{DRAGGED, 13.4, 54.06}, {DRAGGED + 28, 9.9, 54.6}, {JOINED - 12, 9.9, 54.6}, {JOINED + 4, 10.75, 54.5}, {TOGETHER + 2, 10.75, 54.5}, {TOGETHER + 32, 11.9, 54.5}};
    /** Everybody after the first of the others: where they wait, where they crowd in, and where they get out to. */
    private static final double[][] WAIT = {{9.5, 57.2}, {11, 57.8}, {11, 51.4}, {9.6, 58.6}, {9.5, 50.4}, {11.1, 59.2}, {10.9, 50}},
            IN = {{17.2, 57}, {15.8, 56.8}, {16.6, 57.6}, {15.4, 55.6}, {15.4, 53.4}, {14.9, 56.8}, {15.2, 57.8}},
            FAR_BACK = {{9.5, 57.6}, {10.9, 58.6}, {9.4, 52.1}, {9.6, 58.9}, {9.4, 50.3}, {11.2, 59.4}, {9.5, 51.2}},
            /* And at the very end, seen from straight in front of the door: each where nobody hides them, and they hide nobody. */
            IN_FRONT = {{9.6, 57.36}, {10.9, 58.6}, {9.4, 52.1}, {9.2, 56.15}, {11.1, 49.9}, {11.2, 59.4}, {9.5, 51.55}},
            /* The door is three blocks wide, and they all go through it at once, twice: how long each holds back, and where across it they go, so that nobody runs through anybody (looked for, not drawn). */
            GETS_IN = {{0, 55.2}, {18, 55.4}, {4, 55}, {24, 54.8}, {8, 53.4}, {24, 55.4}, {8, 54.8}},
            GETS_OUT = {{10, 55.6}, {0, 55.4}, {20, 53.6}, {-6, 54.8}, {-6, 53.4}, {-6, 55.6}, {24, 54.4}};

    /** Which part somebody plays: the one who runs, who holds up the light, who gives it the sun, one of the rest (from {@link #REST} on), or, with only two there, the run and the sun both. */
    public static final int RUNS_IN = 0, SHIELDS = 1, LENDS = 2, REST = 3, BOTH = 99;
    /**
     * Whose hands open her pod: one of them's, whoever ran, and it is their arms she falls into (Jay, December 23, 2026: "only one opens it and makes
     * the hand motions, not everyone"). The rest of them stand back from it and watch, where they don't hide it.
     */
    public static boolean opens(int part) { return part == RUNS_IN || part == BOTH; }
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
                // (Along the wall by the door first, and only then out to where they stand: two of them are in the way of anybody cutting across.)
                double turn = Math.min(IN[i][1], 56.4);
                double[][] keys = {{0, WAIT[i][0], WAIT[i][1]}, {GOES + 20 + in, WAIT[i][0], WAIT[i][1]}, {GOES + 38 + in, 12.5, to}, {GOES + 50 + in, 15, to}, {GOES + 57 + in, 15, turn}, {GOES + 66 + in, IN[i][0], IN[i][1]},
                        {RUNS + out, IN[i][0], IN[i][1]}, {RUNS + 8 + out, 15, turn}, {RUNS + 15 + out, 15, by}, {RUNS + 27 + out, 12.5, by}, {RUNS + 49 + out, FAR_BACK[i][0], FAR_BACK[i][1]},
                        // (One of them goes round behind another.)
                        {TOGETHER - 2, FAR_BACK[i][0], FAR_BACK[i][1]}, {TOGETHER + 8, Math.min(i == 3 ? 8.85 : 99, (FAR_BACK[i][0] + IN_FRONT[i][0]) / 2), (FAR_BACK[i][1] + IN_FRONT[i][1]) / 2}, {TOGETHER + 18, IN_FRONT[i][0], IN_FRONT[i][1]}};
                yield along(keys, t);
            }
        };
    }
    /** Where she stands to hit it. */
    private static final double BY_X = 24.5, BY_Z = 57.74;
    /** Lily: out of the glass, out with them, and straight back in, past the reactor and the gauges, to the button; and then behind the window. */
    public static Vec3 lily(float t) {
        if (t < FALLS) return new Vec3(18.5, FLOOR + .06, 54.5);
        if (t < BACK_IN) return along(new double[][] {{FALLS, 18.45, 54.5}, {CAUGHT, 16.62, 54.5}, {RUNS, 16.62, 54.5}, {RUNS + 24, 13.7, 54.5}, {OUT - 2, 11.6, 54.4}}, t);
        if (t < SHUT + 8) return along(new double[][] {{BACK_IN, 11.6, 54.4}, {BACK_IN + 12, 14.2, 55}, {BACK_IN + 27, 18.6, 56.5}, {BACK_IN + 37, 21.8, 56.5}, {SLAMS - 5, BY_X, BY_Z}}, t);
        // Back up the room, while they do all they can to the door; and then to the window.
        // (Back from the glass at the end, so that there is light on every side of her in it.)
        return along(new double[][] {{SHUT + 8, BY_X, BY_Z}, {SHUT + 32, 21.8, 56.5}, {SHUT + 57, 18.6, 56.5}, {SHUT + 86, 15.9, 54.9}, {WINDOW_AT - 28, 15.9, 54.9}, {WINDOW_AT - 9, 14.98, 54.44}, {FILLS - 30, 14.98, 54.44}, {FILLS - 8, 16.2, 54.5}}, t);
    }
    /** Which way she faces to hit it with her left hand, and to look back at the door from there. */
    private static final float AT_IT = 37, FROM_IT = 101;
    /** Which way she looks in it, in the drawing's own degrees (90 is west, at them; 270 is east, into the room). */
    public static float lilyYaw(float t) {
        if (t < RUNS) return 90;
        if (t < OUT) return Mth.lerp(smooth(t, RUNS, RUNS + 6), 90, 88);
        if (t < BACK_IN) return Mth.lerp(smooth(t, OUT, OUT + 14), 88, 264);
        // In at the gap and down the room, facing the way she runs; and round on her heel as she gets there, so that the button is on her left hand's side.
        if (t < SLAMS) {
            float now = Math.min(t, SLAMS - 7);
            Vec3 way = lily(now + 2).subtract(lily(Math.max(now - 2, BACK_IN)));
            float runs = 360 + (float) Math.toDegrees(Math.atan2(-way.x, way.z));
            return Mth.lerp(smooth(t, SLAMS - 11, SLAMS - 2), Mth.lerp(smooth(t, BACK_IN, BACK_IN + 4), 264, runs), 360 + AT_IT);
        }
        // To them, as she throws it; and she never turns her back on them again.
        return Mth.lerp(smooth(t, SHUT + 60, SHUT + 84), Mth.lerp(smooth(t, SLAMS + 2, SLAMS + 6), AT_IT, FROM_IT), 90);
    }
    /** Which way she looks, in the same degrees. */
    public static float lilyLooks(float t) {
        float body = lilyYaw(t);
        // Round at the rest of them, from the runner's arms, as she tells them.
        if (t < RUNS + 6) return body + 58 * smooth(t, RIGGED - 6, RIGGED + 4) * (1 - smooth(t, RUNS - 6, RUNS + 6));
        if (t < BACK_IN + 4) return body;
        // At the button, all the way to it.
        if (t < SLAMS + 2) { Vec3 to = PUSH.subtract(lily(t)); return body + Mth.clamp(Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-to.x, to.z)) - body), -70, 70); }
        if (t < SHUT + 4) return TO_THEM + 26 * swings(t, SHAKES, 45, 3);
        if (t < WINDOW_AT - 10) return body;
        // Round at it, once, as she says what it will do; and at every one of them, as she says it has to be them.
        return Mth.lerp(smooth(t, WINDOW_AT - 10, WINDOW_AT), body, TO_THEM) - 58 * swings(t, SAYS_1 + 3, 32, 1) - 40 * swings(t, SAYS_3 + 34, 44, 1);
    }
    /** How far she looks down: at the dials; and at nothing, when all she can say is that she is sorry. */
    public static float lilyDown(float t) {
        if (t < SORRY - 6) return t >= DIALS && t < BACK_IN ? 4 : 0;
        return 17 * smooth(t, SORRY - 5, SORRY + 7) * (1 - smooth(t, SORRY + 34, SORRY + 48));
    }
    /** Whoever ran is this way from her, at the button and at the window both. */
    private static final float TO_THEM = 104;
    /** So many half turns of the head over {@code ticks}, dying away: nothing before it or after. */
    private static float swings(float t, float from, float ticks, int halves) {
        float u = (t - from) / ticks;
        return u <= 0 || u >= 1 ? 0 : (float) Math.sin(u * halves * Math.PI) * (halves == 1 ? 1 : 1 - .75F * u);
    }

    /** Where her scarf has got to as the red takes hold of it, on its way to the gap; and where the runner's hand shuts on it, just outside. */
    private static final Vec3 HANGS = new Vec3(15.6, 34.3, 55.95), IN_HAND = new Vec3(13.3, 34, 55.3);
    /**
     * Her scarf, from her hand to the runner's: thrown the length of the room at the gap, and still in the air when everything goes red. From
     * there it only drifts, slower all the time, out through what is left of the gap, and it is there as their hand comes.
     */
    public static Vec3 scarf(float t) {
        Vec3 from = lily(THROWS).add(-.35, 1.35, -.1);
        if (t <= SLOW + 1) { float u = Mth.clamp((t - THROWS) / (SLOW + 1 - THROWS), 0, 1); return from.lerp(HANGS, u).add(0, .3 * Math.sin(u * Math.PI), 0); }
        double n = CATCHES - SLOW - 1, on = Math.min(t - SLOW - 1, n);
        return new Vec3(glide(HANGS.x, IN_HAND.x, -.045, -.002, n, on), Mth.lerp(on / n, HANGS.y, IN_HAND.y), glide(HANGS.z, IN_HAND.z, -.012, -.004, n, on));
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
