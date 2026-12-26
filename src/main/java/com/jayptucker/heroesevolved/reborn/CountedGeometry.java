package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.reborn.NightGeometry.Stage;
import com.jayptucker.heroesevolved.story.dialogue.DialogueTiming;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The numbers of the film in which the lighthouse's nine are counted in (docs/volume-two-chapter-two.md, "The lighthouse with no sea"): what the
 * server ({@link CountedIn}) and the lens ({@code client/reborn/CountedFilm}) both read.
 * <p>
 * It is one shot. The lens stands in the road and doesn't move, and somebody's hand holds a drawing up before it: a face that Lily drew, for the
 * board in the town hall. The drawing goes aside, and behind it, in the same place and just as big, is the one it was of. Nine times, quicker and
 * quicker, until one of them asks where she is. Then the one page she didn't draw; and then the last, and there is nobody behind it.
 */
public final class CountedGeometry {
    private CountedGeometry() {}

    /** The nine as they come up ({@link #ORDER}), whoever was the tenth, and him. */
    public enum Who { PETER, CLAIRE, DELL, MARGUERITE, ODELL, PRU, BARNEY, CASS, DORRIE, HUGH, MAE }
    public static final int NINE = 9;
    /** What each of them looks like, in the order of {@link Who} from Dell on: in the pod, in the street, and in her drawings ({@code CivilianEntity.look}). */
    private static final int[] LOOKS = {24, 3, 38, 35, 10, 19, 31, 6, 39};
    public static int look(int i) { return LOOKS[i]; }
    /** What she wrote under each. */
    public static final List<String> NAMES = List.of("MR. DELL", "MARGUERITE", "ODELL", "PRU", "BARNEY", "CASS", "DORRIE", "HUGH", "MAE");
    public static int nine(Who who) { return who.ordinal() - Who.DELL.ordinal(); }

    public record Line(int at, Who who, String text) {
        public int said() { return at + DialogueTiming.ticks(text); }
        public int read() { return at + Speech.ticks(text); }
    }
    private static Line then(Line before, int after, Who who, String text) { return new Line(before.said() + after, who, text); }

    /**
     * One page: when it starts to come in before the lens, when it starts to go aside, when it is ticked (or never, -1), and when it is taken away.
     * {@code who} is the one of the nine behind it, or -1.
     */
    public record Page(int who, int up, int off, int tick, int gone) {}
    /** How long a page takes to come in, to go aside, to be ticked and to go. */
    public static final int IN = 7, ASIDE = 8, TICKS = 9, AWAY = 6;

    // ------------------------------------------------------------------ what is said, and when

    public static final Line NINE_OF_THEM = new Line(16, Who.CLAIRE, "That's all of them off the board. Nine."),
            LOOK = then(NINE_OF_THEM, 10, Who.PETER, "Let's have a look at them, then.");
    /** The first page goes down, and there they are, all the way across the street; and they have stopped where they wait. */
    public static final int LOWERS = LOOK.said() - 4, LOWERED = LOWERS + 12, WAIT = LOWERED + 74;

    private static final int A = WAIT - 8;
    public static final Line TUESDAY = new Line(A + 51, Who.DELL, "Is it still Tuesday?"), THURSDAY = then(TUESDAY, 11, Who.PETER, "Thursday."),
            WHICH = then(THURSDAY, 18, Who.DELL, "Which one?");
    private static final int B = WHICH.said() + 34;
    public static final Line COUNTS = new Line(B + 28, Who.MARGUERITE, "...seven, eight, nine. That's right.");
    /** Two of them who say nothing. */
    private static final int C = COUNTS.said() + 30, D = C + 46, E = D + 37;
    public static final Line REAL_ONE = new Line(E + 22, Who.BARNEY, "That's the one. That's the real one.");
    /** She knocks on the back of hers. */
    private static final int F = REAL_ONE.said() + 28;
    public static final int KNOCK = F + 19, AGAIN = KNOCK + 8;
    /** The lens looks where there is nobody, and down. */
    private static final int G = F + 66;
    public static final Line DOWN_HERE = new Line(G + 32, Who.MAE, "Down here.");
    public static final int LOOKS_DOWN = DOWN_HERE.at + 5, SEES_HER = LOOKS_DOWN + 11;
    /** He has walked by before anybody has looked at his. */
    private static final int H = SEES_HER + 30;
    public static final Line SANDWICH = new Line(H + 15, Who.HUGH, "Morning. Sandwich.");
    public static final int PASSES = H + 17;
    /** And then one of them stops, and so does all of it. */
    private static final int I = H + 46;
    public static final Line HERS = new Line(I + 40, Who.DORRIE, "That's hers. I said it'd be hers."), WHERE = then(HERS, 16, Who.DORRIE, "Where is she? I want to thank her for the nose.");
    /** Everybody she might be asking; and her again. */
    public static final int NOBODY = WHERE.said() + 16, STILL = NOBODY + 68;
    public static final Line OH = new Line(STILL + 18, Who.DORRIE, "...Oh.");
    /** She holds out a hand for it, has it, and goes home with it. */
    public static final int REACHES = OH.said() + 16, HAS = REACHES + 16, GOES = HAS + 26, GONE = GOES + 30;
    /** The page he drew himself. */
    public static final int TENTH = GONE + 12;
    public static final Line WHO_DREW = new Line(TENTH + 16, Who.CLAIRE, "Who drew that one?"), I_DID = then(WHO_DREW, 12, Who.PETER, "I did."), POTATO = then(I_DID, 16, Who.CLAIRE, "Is it a potato?");
    private static final int FOUND = POTATO.said() + 18;
    public static final Line TEN = new Line(FOUND + 18, Who.PETER, "That's ten.");
    /** The last of them. It isn't ticked. */
    public static final int LAST = TEN.said() + 44, EMPTY = LAST + 46, HOVERS = EMPTY + 22;
    public static final Line NOT_NINE = new Line(HOVERS + 14, Who.CLAIRE, "He wasn't one of the nine."), THOUGH = then(NOT_NINE, 24, Who.PETER, "He's missing, though.");
    public static final int LEAVES = NOT_NINE.said() + 10, PINNED = THOUGH.said() + 32, BLACK = PINNED + 78, END = BLACK + 26;

    public static final List<Page> PAGES = List.of(
            new Page(0, A, A + 36, WHICH.said() + 12, B - 2),
            new Page(1, B, B + 24, COUNTS.said() + 5, C - 2),
            new Page(2, C, C + 18, C + 32, D - 2),
            new Page(3, D, D + 14, D + 25, E - 2),
            new Page(4, E, E + 14, REAL_ONE.said() + 6, F - 2),
            new Page(5, F, AGAIN + 7, AGAIN + 24, G - 2),
            new Page(8, G, G + 16, SEES_HER + 8, H - 2),
            new Page(7, H, H + 15, H + 30, I - 2),
            new Page(6, I, I + 28, -1, GONE),
            new Page(9, TENTH, FOUND, TEN.said() + 4, LAST - 8),
            new Page(10, LAST, EMPTY, -1, PINNED));
    private static final List<Line> LINES = List.of(NINE_OF_THEM, LOOK, TUESDAY, THURSDAY, WHICH, COUNTS, REAL_ONE, DOWN_HERE, SANDWICH, HERS, WHERE, OH, WHO_DREW, I_DID, POTATO, TEN, NOT_NINE, THOUGH);
    public static List<Line> lines() { return LINES; }

    /** Where in the whole of it {@code t} is: with nobody who was the tenth, that page of his isn't in it. */
    public static float shows(float t, boolean tenth) { return tenth || t < TENTH - 4 ? t : t + (LAST - TENTH); }
    /** Whether what happens at {@code beat} is in it. */
    public static boolean has(int beat, boolean tenth) { return tenth || beat < TENTH - 4 || beat >= LAST - 4; }
    public static int end(boolean tenth) { return tenth ? END : END - (LAST - TENTH); }

    // ------------------------------------------------------------------ where

    /** How far past his door the lens is, how high over the road where they stop, and how far before it that is. */
    private static final double PAST = 4.4;
    public static final double EYE = 1.62, MARK = 2;
    /** Peter and Claire, behind it; and the {@code i}th of the players, behind them (ahead of the lens, and to its right). */
    public static final double[] PETERS = {-.9, .6}, CLAIRES = {-.95, -.5};
    public static double[] round(int i) {
        double[][] all = {{-1.9, 1.5}, {-1.8, -1.5}, {-2.6, .1}, {-1.5, 2.6}, {-1.5, -2.5}, {-2.9, 1.3}, {-2.9, -1.1}, {-2.3, 3.3}};
        return all[i % all.length];
    }
    /** Which way it looks: along the longer side of the street, from his door. */
    public static double way(Stage at) { double down = at.street().down(at.peters(0, 0, 0)); return at.street().end() - down >= down ? 1 : -1; }
    /** A place before the lens ({@code ahead}, and {@code aside} to its right), {@code up} over the road where they stop. */
    public static Vec3 at(Stage at, double ahead, double aside, double up) {
        double way = way(at), down = at.street().down(at.peters(0, 0, 0)) + way * PAST;
        Vec3 on = at.street().at(down + way * ahead, way * aside, 0);
        return new Vec3(on.x, at.street().high(down + way * MARK) + up, on.z);
    }
    public static Vec3 lens(Stage at) { return at(at, 0, 0, EYE); }

    /** Where each of the nine waits for their turn. */
    private static final double[][] WAITS = {{8, -.4}, {7.4, .9}, {8.2, -1.6}, {7.2, 2.1}, {9, -2.7}, {8.6, 1.7}, {7.3, -2.3}, {9.4, 3}, {9.6, .5}};
    private static final double ACROSS = .98, COMES_FROM = 11, QUICK = .19;
    /** When the {@code i}th of the nine is looked at, and when that is over: whoever is looked at is there by then, and goes when it is. */
    private static Page page(int i) { for (Page p : PAGES) if (p.who == i) return p; return PAGES.getFirst(); }
    private static final int DORRIE = 6, HUGH = 7;

    /** Where the {@code i}th of the nine is at {@code t}: {ahead, aside}; null once they have gone home. */
    public static double @Nullable [] walks(int i, float t) {
        Page page = page(i);
        double[] wait = WAITS[i];
        // All nine of them next to each other, from one side of the street to the other.
        double[] from = {wait[0] * .35 + 5.4 + COMES_FROM + Math.abs(i - 4) * .12, (i - 4) * ACROSS};
        double far = Math.hypot(wait[0] - MARK, wait[1]);
        if (i == HUGH) {
            // (Straight by, on the lens's right, and he doesn't slow down for it.)
            double on = (PASSES - t) * QUICK;
            if (on < -4) return null;
            if (on < far) return on > 0 ? line(wait, new double[] {MARK, .1}, 1 - on / far) : new double[] {MARK + on, .1 - on * .55};
            return stroll(from, wait, t);
        }
        float there = page.off - (i == 0 ? 0 : 2), left = i == DORRIE ? GOES : page.gone + 5;
        if (t >= left) {
            double on = (t - left) * (i == DORRIE ? .1 : QUICK), side = i % 2 == 0 ? -1 : 1;
            if (on > 4.4) return null;
            return on < 1.5 ? new double[] {MARK - on * .45, side * on * .85} : new double[] {MARK - .68 - (on - 1.5), side * (1.28 + (on - 1.5) * .15)};
        }
        double off = (there - t) * QUICK;
        if (off <= 0) return new double[] {MARK, 0};
        if (off < far && t >= WAIT - 30) return line(i == 0 && t < WAIT ? stroll(from, wait, t) : wait, new double[] {MARK, 0}, 1 - off / far);
        return stroll(from, wait, t);
    }
    private static double[] stroll(double[] from, double[] wait, float t) { return line(from, wait, Mth.clamp((t - LOWERS + 10) / (WAIT - LOWERS + 10), 0, 1)); }
    private static double[] line(double[] a, double[] b, double k) { return new double[] {Mth.lerp(k, a[0], b[0]), Mth.lerp(k, a[1], b[1])}; }
}
