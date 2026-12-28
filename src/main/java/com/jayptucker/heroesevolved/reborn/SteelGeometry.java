package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.story.dialogue.DialogueTiming;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * The numbers of how Guynorman takes the steel out of whoever the blade broke in (docs/volume-two-chapter-one.md, "The kitchen table"): what
 * the server ({@link Splinter}) and the film ({@code client/reborn/SteelFilm}) both read. It begins as he looks at them, and ends on "What
 * happened to you?". Every place is in the lab's own drawing ({@code tools/generate-town-buildings.py}, {@code lab}): the kitchen is x 2 to 13 and
 * z 20 to 30, its table x 5 to 10 and z 24 to 26 with its top at 2; he is south of it, and everybody else north and west.
 * <p>
 * There are two clocks. The film's own ({@code t}) never stops; the room's ({@link #moves}) does, from the moment the piece is out of them until
 * somebody has seen whose face is in it. What hangs in the air meanwhile hangs there because it goes by the second.
 */
public final class SteelGeometry {
    private SteelGeometry() {}

    /** What he says, and when it comes up. */
    public record Line(int at, String text) {
        public int said() { return at + DialogueTiming.ticks(text); }
        public int read() { return at + Speech.ticks(text); }
        /** When the last letter of {@code upTo} of it is there. */
        int said(String upTo) { return at + DialogueTiming.ticks(text.substring(0, text.indexOf(upTo) + upTo.length() + 1)); }
    }

    // ---- when, in ticks
    public static final Line TABLE = new Line(8, "Table. Lily, clear the, no, leave the jam. Shirt up.");
    /** Lily has the flowerpot; and then she reaches for the jam, and is told; and her hand is gone again. */
    public static final int POT = 14, POT_UP = 26, JAM = TABLE.said("clear the") - 2, NO = TABLE.said("no"), LEAVES = TABLE.said("leave the") + 2;
    /** They are down on it, with their back to the wood; from over them. */
    public static final int LAID = TABLE.said() + 5;
    public static final Line OH = new Line(LAID + 18, "...Oh. Oh, you have been in the wars.");
    /** Out of their own eyes: him, and what he has in his hand. */
    public static final int EYES = OH.read() - 14;
    /** On what is in them: he touches the first of the five, it rings and it goes in; and each of the others is quicker than he is. */
    public static final int CHEST = EYES + 72;
    private static final int[] TOUCHES = {CHEST + 26, CHEST + 72, CHEST + 104, CHEST + 118};
    /** How long one of them takes to sink. */
    public static final int SINKS = 16;
    /** The fifth: he keeps still; he has it. */
    public static final int LAST = CHEST + 132, GRIPS = LAST + 20;
    /** Their hand comes down on the edge of the table, and what stood there goes over it. */
    public static final int GRABS = GRIPS + 14, KNOCKS = GRABS + 5, OVER = KNOCKS + 8;
    /** The piece is out of them, and everything stops; and goes on again. */
    public static final int OUT = OVER + 7, ROOM = OUT + 10, LOOKS = ROOM + 66, MACRO = ROOM + 96, HIM = MACRO + 16, TURNS = HIM + 52, HIS = TURNS + 10, BACK = HIS + 40, THERE = BACK + 34, JAR = THERE + 12, RUNS = JAR + 8;
    /** Lily has it. */
    public static final int CATCHES = RUNS + 3;
    /** The dish: he lets go over it, and it rings. */
    public static final int DISH = CATCHES + 26, LETS_GO = DISH + 9, RINGS = LETS_GO + 5;
    public static final Line ONLY = new Line(RINGS + 20, "That's the only one that's coming.");
    /** His hand is flat on where the rest of it is. */
    public static final int PALM = ONLY.said() + 8;
    public static final Line REST = new Line(PALM + 16, "The rest have, I don't know what they've done."), WHERE = new Line(REST.said() + 18, "I can't find where the steel stops and you start.");
    /** Them, all the way along the table. */
    public static final int THEM = WHERE.said() + 14;
    public static final Line TAKING = new Line(THEM + 4, "If I took it out I'd be taking you out with it.");
    /** They sit up, and everybody has eyes for nobody else; and the dish goes. */
    public static final int UP = TAKING.said() + 22, SLIDES = UP + 34, GONE = SLIDES + 36, END = GONE + 24;
    public static final List<Line> LINES = List.of(TABLE, OH, ONLY, REST, WHERE, TAKING);

    /** What the room's clock says at {@code t} of the film. */
    public static float moves(float t) { return t <= OUT ? t : t <= RUNS ? OUT : t - (RUNS - OUT); }
    /** Whether it stands still. */
    public static boolean stopped(float t) { return t >= OUT && t < RUNS; }

    /** From 0 to 1 between two moments, slowly in and out. */
    public static float k(float t, float from, float to) { float x = Mth.clamp((t - from) / (to - from), 0, 1); return x * x * (3 - 2 * x); }
    /** The same, all of its hurry at the start of it. */
    public static float snap(float t, float from, float to) { float x = 1 - Mth.clamp((t - from) / (to - from), 0, 1); return 1 - x * x * x; }

    // ---- where
    public static final double FLOOR = 1.0625, TOP = 2;
    /** Where he stands (on whatever it is he stands on when he can't reach), and where Lily does. */
    public static final Vec3 GUYS = new Vec3(6.5, FLOOR + .13, 26.18), LILYS = new Vec3(8.9, FLOOR, 23.25);
    /** One pixel of anybody, in blocks. */
    public static final double PX = .9375 / 16;
    /**
     * Whoever it is, on their back: the pit of their neck, head to the west; they lie on his tablecloth, folded, so that their head is on it too. From there
     * {@code down} pixels toward their feet, {@code left} of them to their own left (north, away from him) and {@code up} off the table.
     */
    public static final Vec3 NECK = new Vec3(6.5, TOP + 4.6 * PX, 25.05);
    public static Vec3 lying(double left, double down, double up) { return NECK.add(down * PX, up * PX, -left * PX); }

    /**
     * What is in them, as they have worn it since the End ({@code client/hole/WoundLayer} has the same five): how far to their left, how far down from the
     * neck, how far out of them it stands and how thick it is, all in pixels, and the way it leans. The last is the least of them, and the only one that comes.
     */
    public record Piece(float left, float down, float out, float thick, float leanX, float leanY) {}
    public static final List<Piece> PIECES = List.of(new Piece(.3F, 7.4F, 3.1F, 1.0F, 6, 20), new Piece(1.6F, 4.8F, 1.8F, .7F, -24, 8), new Piece(-2.6F, 8.8F, 1.4F, .6F, 30, -6),
            new Piece(-1.4F, 3.6F, 2.6F, .9F, 18, -12), new Piece(2.7F, 2.2F, 1.5F, .55F, -14, -10));
    /** Where the {@code i}th of them comes out of the skin; the front of anybody is two pixels off the middle of them. */
    public static Vec3 wound(int i) { Piece p = PIECES.get(i); return lying(p.left, p.down, 2); }
    /** How much of the {@code i}th stands out of them at {@code t}: all of it, and then, once it has been touched, none. (The last goes with him.) */
    public static float stands(int i, float t) { return i >= TOUCHES.length ? t < OUT ? 1 : 0 : 1 - k(t, touched(i), touched(i) + SINKS); }
    public static int touched(int i) { return TOUCHES[i]; }
    public static int touches() { return TOUCHES.length; }
    /** How bright the seam it leaves is: as it shuts, and then a little with every beat of their heart. */
    public static float seam(int i, float t) {
        if (i >= TOUCHES.length) return 0;
        float in = t - touched(i) - 3;
        return in < 0 ? 0 : Math.max(Mth.clamp(in / 5, 0, 1) * (1 - Mth.clamp((in - 8) / 26, 0, 1)), Mth.clamp((in - 8) / 20, 0, 1) * (.12F + .3F * beat(t)));
    }

    /** Their heart, 0 to 1: twice, and then nothing for a while. It is the one thing in that room that goes on. */
    public static float beat(float t) { float in = Mth.positiveModulo(t, BEATS); return Math.max(knock(in), .7F * knock(in - 5)); }
    public static final int BEATS = 22;
    private static float knock(float in) { return in < 0 ? 0 : in < 2 ? in / 2 : Math.max(0, 1 - (in - 2) / 6); }

    /** The jar of jam: where it stands; the edge it goes over; and where she has it afterwards. */
    public static final Vec3 JAR_STOOD = new Vec3(6.98, TOP, 24.17), JAR_EDGE = new Vec3(7.2, TOP, 23.98);
    /** Its foot at {@code m} of the room's clock, before it is caught. */
    public static Vec3 jar(float m) {
        if (m <= KNOCKS) return JAR_STOOD;
        if (m <= OVER) return JAR_STOOD.lerp(JAR_EDGE, snap(m, KNOCKS, OVER));
        float f = m - OVER;
        return JAR_EDGE.add(.022 * f, .09 * f - .012 * f * f, -.028 * f);
    }
    /** How far over it has gone, in degrees. */
    public static float tips(float m) { return m <= KNOCKS ? 0 : m <= OVER ? 38 * snap(m, KNOCKS, OVER) : 38 + 6.2F * (m - OVER); }

    /** The dish: by his right hand; and what it is on by the time nobody is looking. */
    public static final Vec3 DISHES = new Vec3(7.26, TOP, 25.81), DISH_GOES = new Vec3(7.2, 1.5, 26.42);

    /** Where the {@code i}th of them stands once they are asked: whoever it is in, and then the rest, along the table and round the end of it. */
    public static Vec3 stands(int i) {
        double[][] all = {{7.15, 23.35}, {6.1, 23.32}, {5.2, 23.4}, {4.5, 24.35}, {4.5, 25.4}, {5.25, 26.55}, {10.5, 24.6}, {10.5, 25.5}, {3.75, 23.6}, {3.65, 25.9}};
        double[] at = all[i % all.length];
        return new Vec3(at[0], FLOOR, at[1] - .35 * (i / all.length));
    }
}
