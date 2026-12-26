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
    /** His eyes go to the drawer; it is seen; he has come back from it. */
    public static final int GLANCE = 12, DRAWER = 30, BACK = 62;
    /** Twice quietly, and then not. */
    public static final Line OUT = new Line(76, "Get out.", false), AGAIN = new Line(OUT.read() - 4, "Get out.", false), SHOUT = new Line(AGAIN.read() + 2, "GET OUT OF MY HOUSE!", true);
    public static final List<Line> LINES = List.of(OUT, AGAIN, SHOUT);
    /** Both his hands are on the table; everything on it goes; he is left leaning on it, with his back to them. */
    public static final int LEANS = OUT.at - 10, SWEEP = SHOUT.at + 7, SPENT = SWEEP + 40;
    /** The picture is black; they are all in the street; it is light again. */
    public static final int DARK = SHOUT.read() - 2, STREET = DARK + 8, LIGHT = DARK + 14;
    /** The door goes to in front of them, and the bolt after it. */
    public static final int SLAM = LIGHT + 10, BOLT = SLAM + 17;
    /** His nine clocks, one after another: the first of them, and how long between two (he is quicker as he goes, and waits before the last). */
    public static final int CLOCKS = 9, FIRST = BOLT + 26;
    private static final int[] AFTER = {0, 24, 45, 63, 78, 91, 102, 111, 146};
    public static int clock(int i) { return FIRST + AFTER[i]; }
    /** The lamps go out in the dome behind the last of them; it is over. */
    public static final int LAMPS = clock(CLOCKS - 1) + 12, END = LAMPS + 62;

    // ---- where
    /** Floor there, and the table's top. */
    public static final double FLOOR = 1.0625, TOP = 2;
    /** Where he stands by her chair, sewing; and at the table, when he leans on it. */
    public static final Vec3 HIS = new Vec3(6.28, FLOOR, 26.62), LEANED = new Vec3(6.5, FLOOR, 26.42);
    /** The drawer he keeps it in: the front of the barrel at the end of the dresser, and what it lets out. */
    public static final Vec3 KEPT = new Vec3(12.98, 1.5, 28.5);
    /** What he looks at when he looks at them. */
    public static final Vec3 THEM = new Vec3(7.2, 2.5, 22.8);

    /** Where the {@code i}th of them stands round the table while it ends: along its far side, whoever told him first. */
    public static Vec3 player(int i) {
        double[][] all = {{7.4, 22.7}, {8.6, 22.6}, {6.1, 22.7}, {9.8, 22.9}, {4.9, 22.9}, {10.9, 23.7}, {3.8, 23.7}, {11.0, 25.0}};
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
            new Setting(Laid.PIE, 6.95, 24.98, 30, false), new Setting(Laid.BREAD, 6.15, 24.98, 110, false), new Setting(Laid.JAM, 7.72, 24.96, 0, false), new Setting(Laid.CUP, 8.4, 24.8, 45, false),
            new Setting(Laid.STEW, 9.45, 24.4, 310, true), new Setting(Laid.BREAD, 9.5, 24.85, 200, true));

    /** What always stands on that table, in the drawing's cells, and goes with the rest: his candles, and the dish. (The flowers at her end stay.) */
    public static final List<BlockPos> STANDS = List.of(new BlockPos(5, 2, 24), new BlockPos(6, 2, 25));
    /** It has taken all afternoon to tell him: the hour it is when they are in the street, if it isn't later than that already. */
    public static final int EVENING = 12_950;

    /** How long the {@code i}th of them is in the air, in ticks. */
    public static int flies(int i) { return 11 + i * 5 % 7; }
    /** Where it is at {@code t}: on the table; off it, over their heads or past them; and on the floor. */
    public static Vec3 thrown(int i, float t) {
        Setting s = TABLE.get(i);
        Vec3 from = new Vec3(s.x, TOP + .03, s.z);
        float go = SWEEP + (float) Mth.clamp((s.x - 5.4) * 1.3, 0, 5);
        if (s.hers || t <= go) return from;
        // From his left to his right, and away from him: the way his arms go.
        int fly = flies(i);
        Vec3 to = new Vec3(Mth.clamp(s.x + 1.9 + (i * 37 % 10) * .16, 3.4, 12.6), FLOOR + .03, 23.0 - (i * 53 % 10) * .21);
        float k = Mth.clamp((t - go) / fly, 0, 1);
        return new Vec3(Mth.lerp(k, from.x, to.x), Mth.lerp(k, from.y, to.y) + (.9 + i * 29 % 10 * .07) * 4 * k * (1 - k), Mth.lerp(k, from.z, to.z));
    }
    /** The tick it lands on, or -1 for what he leaves. */
    public static int lands(int i) { return TABLE.get(i).hers ? -1 : (int) Math.ceil(SWEEP + Mth.clamp((TABLE.get(i).x - 5.4) * 1.3, 0, 5) + flies(i)); }

    /** How bright what is in the drawer is at {@code t}: it answers him as he looks. */
    public static float glows(float t) {
        float in = Mth.clamp((t - GLANCE) / 14F, 0, 1), out = 1 - Mth.clamp((t - BACK) / 16F, 0, 1);
        return in * in * out * (.8F + .2F * Mth.sin(t * .8F));
    }
}
