package com.jayptucker.heroesevolved.mirage;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The numbers a Mirage's server and drawing share: how big each lie is, how long a step of belief takes, where a giant
 * puts its boot, and the ticks between the shadow and the blow. A lie's age and belief are all either side needs to know
 * how it stands.
 */
public final class MirageGeometry {
    private MirageGeometry() {}

    // ---- Belief

    /** Steps of belief, and the ticks one of them takes a single foe. */
    public static final int STEPS = 3, STEP = 20;
    /** From the shadow landing to the blow, and from being found out to lying in pieces. */
    public static final int SHADOW = 8, FOLD = 6;
    /** It slides in over this many ticks; and is gone from the drawing this long after it ended. */
    public static final int FORMS = 8, GONE = 28;
    /** A foe with nowhere left to go strikes after this long; at an edge it goes over after this. */
    public static final int CORNERED = 30, OVER_THE_EDGE = 18;
    /** Fool me once: it won't believe that kind again for this long; a boss for this. And how long a boss believes anything. */
    public static final int ONCE = 200, BOSS_ONCE = 400, BOSS_SEES = 40;
    /** Off balance, having struck nothing. */
    public static final int BALANCE = 20;
    /** How long a lie lasts untouched, a False Front, and how long a shimmer that was found out stays away. */
    public static final int LASTS = 240, FRONT_LASTS = 400, LOST = 160;
    /** How far off a foe notices a lie, and in the pitch dark; how far one can be clapped true. */
    public static final double NOTICE = 24, DARK = 8, CLAP = 48;
    /** Held true, it strikes again every so often, for this long at most. */
    public static final int AGAIN = 12, HOLD_MOST = 80, STAYS_TRUE = 200;

    /** How many shimmers at a Level: three, five, seven, nine. */
    public static int shimmers(int level) { return level >= 30 ? 9 : level >= 20 ? 7 : level >= 10 ? 5 : 3; }

    // ---- The four kinds, and what each can look like

    public enum Kind { WOLF, FRONT, TURNCOAT, TALE }

    /** What a lie shows. {@code keep}: how far foes keep from it; {@code wide}, {@code high}: what has to be touched; {@code blow}: what a step of it is worth come true. */
    public enum Shape {
        WOLF(Kind.WOLF, 3, .8, 1.1, 4), WINGS(Kind.WOLF, 0, 1.4, 1.2, 4), CATTLE(Kind.WOLF, 3.4, 2.2, 1.6, 3.5), HISS(Kind.WOLF, 0, 0, 0, 4), SNAKE(Kind.WOLF, 0, 0, 0, 3.5),
        ANVIL(Kind.WOLF, 0, .5, 1, 5), DOG(Kind.WOLF, 10, .7, .9, 4),
        WALL(Kind.FRONT, 0, 0, 0, 4), HOUSE(Kind.FRONT, 0, 0, 0, 4.5), HILL(Kind.FRONT, 0, 0, 0, 4), DOOR(Kind.FRONT, 0, 0, 0, 4), PIT(Kind.FRONT, 0, 0, 0, 3.5), GROUND(Kind.FRONT, 0, 0, 0, 3),
        OASIS(Kind.FRONT, 0, 0, 0, 2), IMAGE(Kind.FRONT, 0, 0, 0, 0),
        BLAME(Kind.TURNCOAT, 0, 0, 0, 1), ARROW(Kind.TURNCOAT, 0, 0, 0, 1), RUDE(Kind.TURNCOAT, 0, 0, 0, 1),
        GIANT(Kind.TALE, 6, 1.2, 2, 6), HAND(Kind.TALE, 4.5, 1.6, 1.4, 5), STEPPING(Kind.TALE, 0, 0, 0, 4),
        LAVA(Kind.TALE, 0, 0, 0, 5), TOWN(Kind.TALE, 0, 0, 0, 8.5);
        public final Kind kind;
        public final double keep, wide, high, blow;
        Shape(Kind kind, double keep, double wide, double high, double blow) { this.kind = kind; this.keep = keep; this.wide = wide; this.high = high; this.blow = blow; }

        /** Only a sound: nothing to touch, and nobody believes it past the first step. */
        public boolean heard() { return this == HISS || this == RUDE || this == STEPPING; }
        /** On the body of the one it is told about. */
        public boolean worn() { return this == SNAKE || this == BLAME || this == ARROW || this == RUDE; }
        /** A picture made of blocks. */
        public boolean built() { return this == WALL || this == HOUSE || this == HILL || this == DOOR || this == PIT || this == GROUND || this == OASIS || this == IMAGE; }
        /** Comes down out of the sky, or lies over everything: not one place. */
        public boolean great() { return this == LAVA || this == TOWN; }
        /** Ticks from its shadow to its blow. */
        public int shadow() { return this == TOWN ? TOWN_SHADOW : SHADOW; }
    }

    // ---- A lie's own flags, synced

    /** One of a pack of three; as big as a horse; twenty blocks of story; all of the story at once. */
    public static final int PACK = 1, BIG = 2, LONG = 4, WHOLE = 8;
    /** Its owner is driving it; Shade lent it a shadow; it comes true straight up; it stays true for a while. */
    public static final int DRIVEN = 16, SHADED = 32, UPWARD = 64, STAYS = 128;
    /** Told in the heat: true at once. It comes down as soon as it's told. It walks with its owner. */
    public static final int HEATED = 256, FALLING = 512, WALKS = 1024;
    /** Nothing hostile gets through it (Safe as Houses); its own side can stand on it (Good Enough for Us). */
    public static final int SOLID = 2048, HOLDS = 4096;
    /** What a stranger is told of a lie's state: only what changes how it looks. */
    public static final int SHOWN = PACK | BIG | LONG | WHOLE | SHADED | UPWARD | FALLING | SOLID;

    public static boolean is(int state, int flag) { return (state & flag) != 0; }

    /** How the wolves of a pack stand about its middle. */
    public static Vec3 packed(int i, float yaw) {
        if (i == 0) return Vec3.ZERO;
        Vec3 ahead = Vec3.directionFromRotation(0, yaw), side = new Vec3(-ahead.z, 0, ahead.x);
        return side.scale(i == 1 ? 1.5 : -1.5).add(ahead.scale(-.7));
    }

    // ---- The giant

    /** How many blocks to the crown of its hat. */
    public static double tall(int state) { return is(state, LONG) ? 20 : is(state, WHOLE) ? 9 : 12.5; }
    /** How much of it there is, from the boots up, by how far it is believed. */
    public static double shown(double belief) {
        double b = Math.clamp(belief, 0, 3);
        return b < 1 ? Mth.lerp(b, .17, .36) : b < 2 ? Mth.lerp(b - 1, .36, .62) : Mth.lerp(b - 2, .62, 1);
    }
    /** Ticks and blocks of one stride. */
    public static final int STRIDE = 24;
    public static double stride(int state) { return tall(state) * .3; }
    /** What its boot covers, or its hand. */
    public static double boot(int state) { return tall(state) * .2; }
    /** The middle of the boot it stamps with: the right one, a little ahead of where it stands. */
    public static Vec3 stamp(Vec3 at, float yaw, int state) {
        double k = tall(state) / 40;
        Vec3 ahead = Vec3.directionFromRotation(0, yaw), right = new Vec3(-ahead.z, 0, ahead.x);
        return at.add(ahead.scale(9 * k)).add(right.scale(4 * k));
    }

    /** How high its open hand hangs over them: down out of the sky, and lower the surer they are. Nobody on the ground can reach it. */
    public static double hangs(double belief, double age) { return 5.5 - 2.2 * Math.clamp(belief / STEPS, 0, 1) + 5 * (1 - out(age / 14)); }

    // ---- The other shapes

    /** A wall: across, up; and with Long Front. */
    public static final int WALL_WIDE = 5, WALL_HIGH = 3, LONG_WIDE = 15;
    public static final double PIT = 2.5, HOUSE = 2.5, HILL = 2.5;
    /** The herd: how many, over how much ground, and how fast it runs. */
    public static final int HERD = 12, HERD_TICKS = 50;
    public static final double HERD_WIDE = 3.4, HERD_DEEP = 4.5;
    /** Where one of the herd runs, from its middle. */
    public static Vec3 herd(int i, float yaw) {
        Vec3 ahead = Vec3.directionFromRotation(0, yaw), side = new Vec3(-ahead.z, 0, ahead.x);
        int row = i / 4, at = i % 4;
        double across = (at - 1.5) * 1.9 + .5 * Math.sin(i * 2.4), along = (1 - row) * 2.6 + .7 * Math.sin(i * 4.1);
        // Its middle is left open: whoever told it is running there.
        if (Math.abs(across) < 1.3) across = Math.copySign(1.5, across);
        return side.scale(across).add(ahead.scale(along));
    }
    /** The thing with wings: it comes in from behind them, low, over this many ticks and this far. */
    public static final int SWOOP = 34, FLAT = 30;
    public static final double SWOOP_FAR = 30, SWOOP_LOW = 3.1;
    /** How far along its way it is, and how high: down, along, and up again. */
    public static Vec3 swoop(Vec3 over, float yaw, double age) {
        double k = Math.clamp(age / SWOOP, 0, 1.6) - .5;
        Vec3 ahead = Vec3.directionFromRotation(0, yaw);
        return over.add(ahead.scale(k * SWOOP_FAR)).add(0, SWOOP_LOW + 26 * k * k, 0);
    }

    // ---- Heatstroke

    /** Safe for this long, then the price climbs a second a second, until it breaks by itself. */
    public static final int HEAT = 160, HEAT_MOST = 160;
    /** Only Light: two seconds at least, and one for every second past eight. */
    public static int onlyLight(int held) { return 40 + Math.clamp(held - HEAT, 0, HEAT_MOST); }

    // ---- Signatures and Supers

    public static final int LAVA_TICKS = 160, TOWN_LOOKS = 60, TOWN_SHADOW = 20, TOWN_MOST = 200;
    public static final double LAVA_WIDE = 16, TOWN_WIDE = 11, TOWN_HIGH = 15;
    public static final int NOTHING_AT = 22, NOTHING_ENDS = 122, HOUSE_AT = 16, HOUSE_ENDS = 216, FINE_ENDS = 200;
    public static final double NOTHING_WIDE = 12, FINE_WIDE = 16;
    /** Safe as Houses, from its middle to its walls, and how high they are. */
    public static final double SAFE = 4.5, SAFE_HIGH = 5;

    // ---- Getting around

    /** A look steeper than this is a look down; and how long one may last. */
    public static final float DOWN = 50;
    public static final int GRACE = 10, FOOTSTEPS = 100;
    public static final int STAIRS_LEVEL = 6, FOOTSTEPS_LEVEL = 10, ALONG_LEVEL = 20;
    public static final double ALONG = 96;
    /** How far the ground goes on past its edge. */
    public static double goesOn(int level) { return level >= 20 ? 1e9 : level >= 10 ? 24 : 8; }

    public static double ease(double k) { double x = Math.clamp(k, 0, 1); return x * x * (3 - 2 * x); }
    public static double out(double k) { double x = 1 - Math.clamp(k, 0, 1); return 1 - x * x * x; }
    public static double flat(Vec3 a, Vec3 b) { return Math.hypot(a.x - b.x, a.z - b.z); }
    public static float yaw(Vec3 way) { return (float) Math.toDegrees(Math.atan2(-way.x, way.z)); }
}
