package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.story.dialogue.DialogueTiming;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * The numbers of how supper at Guynorman's ends (docs/volume-two-chapter-two.md, "Guynorman's door"): what the server ({@link Supper}),
 * the lens ({@code client/reborn/SupperFilm}) and the drawing ({@code client/effects/setpiece/SupperArt}) all read. It begins on the
 * last thing they tell him. Every place is in the lab's own drawing ({@code tools/generate-town-buildings.py}, {@code lab}): the
 * kitchen is x 2 to 13 and z 20 to 30, its table x 5 to 9 and z 24 to 25 with its top at 2; the front door is x 10, z 1, and the street is north of it.
 */
public final class SupperGeometry {
    private SupperGeometry() {}

    /** What he says, and when it comes up. */
    public record Line(int at, String text, boolean shout) {
        public int said() { return at + DialogueTiming.ticks(text); }
        public int read() { return at + Speech.ticks(text); }
    }

    // ---- when, in ticks
    /** His eyes go off them and to her place. */
    public static final int GLANCE = 8;

    /**
     * One evening at that table, seen from the one still lens ({@code client/reborn/SupperEvenings} says who is there): how long it
     * is on the screen, the hours that pass outside the window meanwhile, and the moment of it that is kept once his clocks go.
     */
    public record Evening(int lasts, int from, int to, float kept) {}
    /** Three with her, and six without: each of those shorter than the one before it. */
    public static final List<Evening> EVENINGS = List.of(
            new Evening(60, 12_100, 12_900, 40), new Evening(46, 14_300, 16_200, 26), new Evening(46, 17_200, 18_600, 34),
            new Evening(38, 23_400, 24_600, 13), new Evening(25, 11_900, 12_700, 12), new Evening(18, 17_600, 18_300, 10),
            new Evening(14, 5_600, 6_400, 6), new Evening(12, 13_100, 13_400, 6), new Evening(11, 500, 900, 9));
    /** The first of them begins; and it is tonight, from the same place, with all of them in it. */
    public static final int REMEMBERS = 42, TONIGHT = REMEMBERS + EVENINGS.stream().mapToInt(Evening::lasts).sum();
    /** When the {@code i}th evening begins. */
    public static int evening(int i) { int at = REMEMBERS; for (int k = 0; k < i; k++) at += EVENINGS.get(k).lasts; return at; }
    /** Which of them is on the screen at {@code t}, or -1. */
    public static int remembered(float t) {
        if (t < REMEMBERS || t >= TONIGHT) return -1;
        int i = 0;
        while (i + 1 < EVENINGS.size() && t >= evening(i + 1)) i++;
        return i;
    }

    /** Twice quietly, the first of them to her chair, and then not. */
    public static final Line OUT = new Line(TONIGHT + 36, "Get out.", false), AGAIN = new Line(OUT.read() - 4, "Get out.", false), SHOUT = new Line(AGAIN.read() + 2, "GET OUT OF MY HOUSE!", true);
    public static final List<Line> LINES = List.of(OUT, AGAIN, SHOUT);
    /** Nobody moves: their faces, over which he says it again. Then the drawer, for as long as he looks at it. */
    public static final int THEM_SEEN = OUT.at + 32, DRAWER = AGAIN.at + 24, BACK = DRAWER + 27;
    /** Both his hands are on the table, and everything on it goes. */
    public static final int LEANS = BACK - 16, SWEEP = SHOUT.at + 7;
    /** Time hangs while it does: from here, for so long, everything goes at a sixth of its pace. */
    public static final int HANGS = SWEEP + 2, HUNG = 54;
    private static final float SLOWLY = 1 / 6F;
    /** How far on everything he throws is at {@code t} of the film, and the arms he throws it with. */
    public static float moves(float t) { return t <= HANGS ? t : t <= HANGS + HUNG ? HANGS + (t - HANGS) * SLOWLY : t - HUNG * (1 - SLOWLY); }
    /** The tick of the film at which they are {@code m} on. */
    public static float when(float m) { return m <= HANGS ? m : m <= HANGS + HUNG * SLOWLY ? HANGS + (m - HANGS) / SLOWLY : m + HUNG * (1 - SLOWLY); }
    /** The pose of the sweep begins this long before anything goes. */
    public static final int WINDS_UP = 5;
    /** It is all on the floor, and he is left leaning on the table: the still lens again. */
    public static final int SPENT = (int) when(SWEEP + 24);
    /** The picture is black; they are all in the street; it is light again. */
    public static final int DARK = Math.max(SPENT + 40, SHOUT.read() - 2), STREET = DARK + 8, LIGHT = DARK + 14;
    /** The door goes to in front of them, and the bolt after it. */
    public static final int SLAM = LIGHT + 10, BOLT = SLAM + 17;
    /** His nine clocks, one after another: the first of them, and how long between two (he is quicker as he goes, and waits before the last). */
    public static final int CLOCKS = 9, FIRST = BOLT + 28;
    private static final int[] AFTER = {0, 34, 64, 90, 112, 130, 146, 160, 222};
    public static int clock(int i) { return FIRST + AFTER[i]; }
    /**
     * With each clock one of the evenings goes, the last of them first: the picture of it from two ticks after the blow, whole for
     * {@link #whole} ticks and then in pieces. The last to go is the first of them, and he can hardly do it.
     */
    public static int goes(int i) { return EVENINGS.size() - 1 - i; }
    public static int whole(int i) { return i == CLOCKS - 1 ? 24 : 3; }
    public static final int BREAKS = 7;
    /** Which clock's evening is on the screen at {@code t}, or -1; and how far into it that is. */
    public static int going(float t) {
        for (int i = 0; i < CLOCKS; i++) { float in = going(t, i); if (in >= 0 && in < whole(i) + BREAKS) return i; }
        return -1;
    }
    public static float going(float t, int i) { return t - clock(i) - (i == CLOCKS - 1 ? 0 : 2); }
    /** The lamps go out in the dome behind the last of them. */
    public static final int LAMPS = clock(CLOCKS - 1) + whole(CLOCKS - 1) + BREAKS + 12;
    /** And inside, from the still lens: he sits in her chair with her candle. He puts it out; the drawer answers; and then, for the first time, the lens is where the drawer is, and he has turned to it. It is over. */
    public static final int ALONE = LAMPS + 44, PINCHED = ALONE + 74, ANSWERS = PINCHED + 22, REACHED = ANSWERS + 40, TURNS = REACHED + 6, END = TURNS + 62;

    // ---- where
    /** Floor there, and the table's top. */
    public static final double FLOOR = 1.0625, TOP = 2;
    /** Where he stands by her chair, sewing; and at the table, when he leans on it. */
    public static final Vec3 HIS = new Vec3(6.28, FLOOR, 26.62), LEANED = new Vec3(6.5, FLOOR, 26.42);
    /** The drawer he keeps it in: the front of the barrel at the end of the dresser, and what it lets out. */
    public static final Vec3 KEPT = new Vec3(12.98, 1.5, 28.5);
    /** Her chair: the end of the table nearest the drawer. Where whoever sits on it has their feet; and what he looks at when he looks there. */
    public static final BlockPos CHAIR = new BlockPos(10, 1, 24);
    public static final Vec3 HERS_TO_SIT = new Vec3(10.42, 1, 24.5), HER_PLACE = new Vec3(10.3, 1.05, 24.6);
    /** The one candle he sits with there: its foot, and its flame. */
    public static final Vec3 CANDLE = new Vec3(9.04, TOP, 23.92), FLAME = CANDLE.add(0, .5, 0);
    /** What he looks at when he looks at them. */
    public static final Vec3 THEM = new Vec3(7.2, 2.5, 22.8);

    /** Where the {@code i}th of them stands round the table while it ends: along its far side, whoever told him first. */
    public static Vec3 player(int i) {
        double[][] all = {{7.4, 22.7}, {8.6, 22.6}, {6.1, 22.7}, {9.8, 22.9}, {4.9, 22.9}, {10.9, 23.7}, {3.8, 23.7}, {11.8, 25.3}};
        double[] at = all[i % all.length];
        return new Vec3(at[0], i % all.length == 7 ? 1 : FLOOR, at[1] - (i >= all.length ? .7 : 0));
    }
    /** And in the street: in front of his door, not under it. (On whatever the ground is there.) */
    public static Vec3 street(int i) {
        double[][] all = {{10.1, -3.0}, {11.6, -3.4}, {8.7, -3.3}, {12.9, -4.3}, {7.4, -4.2}, {10.9, -4.9}, {9.2, -5.0}, {12.2, -5.7}};
        double[] at = all[i % all.length];
        return new Vec3(at[0], 1, at[1] - (i >= all.length ? 2 : 0));
    }
    /** Claire, in the street with them; the front door; and the middle of the dome, where the noise comes from. */
    public static final Vec3 HERS = new Vec3(9.4, 1, -2.2), DOOR = new Vec3(10.5, 2, 1.5), INSIDE = new Vec3(10.5, 2.5, 13);

    // ---- what is on the table
    /** What is laid, by place: a bowl at each, and what is between them. The end where Lily sits is laid too, and he leaves that. */
    public enum Laid { STEW, BREAD, BOWL, JAM, PIE, CUP }
    public record Setting(Laid what, double x, double z, float yaw, boolean hers) {}
    public static final List<Setting> TABLE = List.of(
            new Setting(Laid.STEW, 5.55, 24.35, 20, false), new Setting(Laid.STEW, 6.62, 24.3, 75, false), new Setting(Laid.STEW, 7.75, 24.34, 140, false),
            new Setting(Laid.STEW, 5.7, 25.62, 200, false), new Setting(Laid.STEW, 8.35, 25.66, 260, false),
            new Setting(Laid.PIE, 6.95, 24.98, 30, false), new Setting(Laid.BREAD, 6.15, 24.98, 110, false), new Setting(Laid.JAM, 7.72, 24.96, 0, false), new Setting(Laid.CUP, 8.35, 24.7, 45, false),
            new Setting(Laid.STEW, 9.42, 24.92, 310, true), new Setting(Laid.BREAD, 9.5, 24.36, 200, true));

    /** What always stands on that table, in the drawing's cells, and goes with the rest: his candles, and the dish. (The flowers at her end stay.) */
    public static final List<BlockPos> STANDS = List.of(new BlockPos(5, 2, 24), new BlockPos(6, 2, 25));
    /** It has taken all afternoon to tell him: the hour it is when they are in the street, if it isn't later than that already. */
    public static final int EVENING = 12_950;

    /** Where the {@code i}th of those is once it goes: its middle, over the room; and the tick it comes down on. */
    public static Vec3 stood(int i, float t) {
        BlockPos at = STANDS.get(i);
        Vec3 from = new Vec3(at.getX() + .5, TOP + .2, at.getZ() + .5), to = new Vec3(8.6 + i * 1.7, FLOOR + .1, 21.9 - i * .4);
        float k = Mth.clamp((moves(t) - SWEEP - 1 - i) / (15 + i * 3F), 0, 1);
        return new Vec3(Mth.lerp(k, from.x, to.x), Mth.lerp(k, from.y, to.y) + 4.6 * k * (1 - k), Mth.lerp(k, from.z, to.z));
    }
    public static int falls(int i) { return (int) Math.ceil(when(SWEEP + 16 + i * 4)); }

    /** How long the {@code i}th of them is in the air, in ticks. */
    public static int flies(int i) { return 11 + i * 5 % 7; }
    /** Where it is at {@code t}: on the table; off it, over their heads or past them; and on the floor. */
    public static Vec3 thrown(int i, float t) {
        Setting s = TABLE.get(i);
        Vec3 from = new Vec3(s.x, TOP + .03, s.z);
        float go = goes(s), m = moves(t);
        if (s.hers || m <= go) return from;
        // From his left to his right, and away from him: the way his arms go.
        Vec3 to = new Vec3(Mth.clamp(s.x + 1.9 + (i * 37 % 10) * .16, 3.4, 12.6), FLOOR + .03, 23.0 - (i * 53 % 10) * .21);
        float k = Mth.clamp((m - go) / flies(i), 0, 1);
        return new Vec3(Mth.lerp(k, from.x, to.x), Mth.lerp(k, from.y, to.y) + (.9 + i * 29 % 10 * .07) * 4 * k * (1 - k), Mth.lerp(k, from.z, to.z));
    }
    private static float goes(Setting s) { return SWEEP + (float) Mth.clamp((s.x - 5.4) * 1.3, 0, 5); }
    /** The tick it lands on, or -1 for what he leaves. */
    public static int lands(int i) { return TABLE.get(i).hers ? -1 : (int) Math.ceil(when(goes(TABLE.get(i)) + flies(i))); }

    /** How bright what is in the drawer is at {@code t}: it answers him as he looks, and once he has nothing else to look at it doesn't stop. */
    public static float glows(float t) {
        float beats = .8F + .2F * Mth.sin(t * .8F);
        if (t >= ALONE) { float in = Mth.clamp((t - ANSWERS) / 34F, 0, 1); return in * in * beats; }
        float in = Mth.clamp((t - DRAWER + 8) / 14F, 0, 1), out = 1 - Mth.clamp((t - BACK) / 16F, 0, 1);
        return in * in * out * beats;
    }
    /** How far across his floor it has come to him, 0 to 1, the second time. */
    public static float creeps(float t) { float k = Mth.clamp((t - ANSWERS) / (float) (REACHED - ANSWERS), 0, 1); return t < ALONE ? 0 : k * k * (3 - 2 * k); }
}
