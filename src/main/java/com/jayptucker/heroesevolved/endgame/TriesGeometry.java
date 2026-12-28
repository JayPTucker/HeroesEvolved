package com.jayptucker.heroesevolved.endgame;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Every other time they tried (docs/the-living-seal.md, "2,473 timelines"): the middle of the ending that is undone
 * ({@link UndoneGeometry}), with time stopped and the fire a step away. They cut their way back, and are thrown back into this same
 * second, because that is where every one of those timelines ends: so whoever they were in each of them is here too, in what
 * was left of what they wore that time. First one after another, faster and faster, before a lens that doesn't move. Then what
 * it does to them (the user, December 27, 2026: "almost driving themselves mad, visibly exhausted from how long they've been going
 * at this"): one of them scratches the mark of the one that has just gone wrong, and can hardly say which it was; one has an idea,
 * and one who has been at it longer has had it already; two of them talk it over, and two more, and all of them at once; the one who
 * scratched the mark, gone white by now, shouts at their own head to think, with themselves as they have been all round them, and none of
 * it there; and gives out, and somebody holds a hand down to them, who isn't there either. Then all of them, going, until one is
 * left with the sword, who says how many it has been.
 *
 * <p>Its beats are on the film's own clock, as {@link UndoneGeometry}'s are. Read by the server ({@link Undone}, for what they say),
 * the film ({@code client/hole/TriesFilm}, {@code TriesLens}), the bodies ({@link TriesMotion}) and the drawing ({@code
 * setpiece/TriesArt}). <b>The ending's music is written to these beats</b> ({@code endgame/EndingScore}): none of them moves without
 * it.</p>
 */
public final class TriesGeometry {
    private TriesGeometry() {}

    /** How many there have been. (The user's own number, December 25, 2026; the line says it, and there is a mark in the ground for each.) */
    public static final int TIMELINES = 2473;

    /** They go back, for the first time. */
    public static final int FIRST = 596;
    /** One of them, down at the marks; the point goes in, and across four of them; "395... didn't work", from what is left of a voice; and their eyes close. */
    public static final int TALLY = 756, SCORES = TALLY + 10, SCORED = TALLY + 24, TIRED = 802, COUNTS = TIRED + 2, NODS = TIRED + 24;
    /** One of them has an idea ("But if {player} kills Peter...", heard before they are seen, which wakes the one before); and somebody has had it before ("... no that didn't work"). */
    public static final int IDEA = 852, ASKS = IDEA - 5, STALE = 904, ANSWERS = STALE + 6;
    /** Two of them, talking; two others; and more of them. */
    public static final int TALK = 962, TALK_TWO = 1000, TALK_MORE = 1032;
    /** One of them, and all the times they have been here; "THINK."; "THINK!"; and there is nobody there. */
    public static final int THINK = 1062, HITS = THINK + 50, HITS_AGAIN = THINK + 72, CLEARS = THINK + 86;
    /** Their knees go; somebody holds a hand down to them; and it closes on nothing. */
    public static final int BREAKS = 1178, OFFERS = BREAKS + 34, NOTHING_THERE = BREAKS + 70;
    /** All of them; they begin to go, one after another; and one is left. */
    public static final int ALL = 1276, THINS = 1312, ALONE = 1346;
    /** The sword comes up before their eyes; the sigh; "Only one.. out of 2,473 timelines..."; the lens goes round them; "Shit." */
    public static final int LOOKS = 1360, SIGHS = 1378, ONLY = 1400, TURNS = 1462, SWEARS = 1470;
    /** Where the lens is moved: those who are there from one of these on have been there all along. */
    public static final List<Integer> CUTS = List.of(TALLY, IDEA, TALK, TALK_TWO, TALK_MORE, THINK, BREAKS, ALL);

    /** What one of them is doing with the time there is. */
    public enum Act {
        /** Thrown back into it, onto a knee, and up again to face it. */ COMES,
        /** Down on a knee, done. */ KNEELS,
        /** Sat on the ground with the sword across them. */ SITS,
        /** Still holding all of it off at the end of two arms. */ HOLDS,
        /** Shouting at it. */ RAGES,
        /** On their knees, scratching one more of them into the ground. */ MARKS,
        /** Telling another of them what doesn't work; and being told. */ TELLS, HEARS,
        /** Up and down before it. */ PACES,
        /** Down at the marks with the point in the ground: one more of them, and then asleep on it. */ TALLIES,
        /** With an idea, for as long as it lasts. */ HOPES,
        /** Up and down, and then at their own head. */ THINKS,
        /** Down, done, and a hand up to nobody. */ BREAKS,
        /** Holding a hand down to whoever is there. */ OFFERS
    }

    /**
     * One of them: here from {@code in} until just before {@code out} (they cut their way out of it, if {@code goes}; else only the lens
     * leaves them); where, in blocks from where they all began, toward the side it is filmed from and away from the fire; which way they
     * face (degrees round from the fire toward the lens's side); what they are doing; and which of the {@link #LOOKS_LIKE} they are. A
     * {@code mirage} isn't there at all: only whoever is worn out enough sees it.
     */
    public record Try(int id, float in, float out, boolean goes, double along, double back, float faces, Act act, int like, boolean mirage) {
        public boolean here(float u) { return u >= in && u < out; }
        /** Where they are, {@code from} where it all is, {@code away} from the fire and {@code side} to the lens's side of that. */
        public Vec3 at(Vec3 from, Vec3 away, Vec3 side, float u) {
            // (Pacing, four steps one way and four back.)
            double walked = act == Act.PACES ? pace(u + id * 17) : act == Act.THINKS ? wanders(u - THINK) : 0;
            return from.add(side.scale(along + walked)).add(away.scale(back));
        }
        /** The way they face. */
        public Vec3 way(Vec3 away, Vec3 side, float u) {
            // (Whatever they were doing, every one of them turns on whoever it is that can't think.)
            boolean turns = mirage && in < BREAKS && u >= HITS_AGAIN - 8 && act != Act.TALLIES;
            double a = turns ? Math.atan2(-along, back) : Math.toRadians(act == Act.PACES ? paces(u + id * 17) > 0 ? 90 : -90 : act == Act.THINKS && u - THINK < TURNED ? u - THINK < TURNS_BACK ? 90 : -90 : faces);
            return away.scale(-Math.cos(a)).add(side.scale(Math.sin(a)));
        }
        /** How long the cut that takes them away takes them: less, the less time they have. */
        public float cut() { return Math.min(TriesMotion.GO, Math.max(2.5F, (out - in) * .45F)); }
        /** How much of a mirage there is to see at {@code u}, 0 to 1: more and more of it, and then nothing. */
        public float seen(float u) {
            if (!mirage || u < in || u >= out) return 0;
            float comes = Mth.clamp((u - in) / 14, 0, 1), goes = Mth.clamp((out - u) / 5, 0, 1);
            return comes * comes * (3 - 2 * comes) * goes;
        }
    }

    /** Whoever can't think walks this far one way and then back to the middle of it, and stands there turned from the fire. */
    private static final float TURNS_BACK = 23, TURNED = 43;
    private static double wanders(float age) {
        if (age < TURNS_BACK - 2) return Mth.lerp(Mth.clamp(age / (TURNS_BACK - 2), 0, 1), -.95, 1.05);
        float k = Mth.clamp((age - TURNS_BACK - 1) / (TURNED - TURNS_BACK - 1), 0, 1);
        return Mth.lerp(k * (2 - k), 1.05, 0);
    }
    /** Whether whoever can't think is walking, {@code u} on the film's clock. */
    public static boolean wandering(float u) { return u - THINK < TURNS_BACK - 2 || u - THINK > TURNS_BACK + 1 && u - THINK < TURNED - 3; }

    /** One way there and back again takes this many ticks, over this many blocks. */
    private static final float LAP = 44;
    private static final double LANE = 1.9;
    private static double pace(float u) { float k = Mth.positiveModulo(u, LAP) / LAP; return LANE * (k < .5F ? 2 * k : 2 - 2 * k) - LANE / 2; }
    private static int paces(float u) { return Mth.positiveModulo(u, LAP) < LAP / 2 ? 1 : -1; }

    // ------------------------------------------------------------------ who they are

    /** What one of them has on; {@code OWN} is what the player really wears. */
    public enum Worn { OWN, BAREHEADED, NOTHING, IRON, CHAIN, GOLD, DIAMOND, NETHERITE, LEATHER, ODDS, RADIATION }
    /** What is in their hand. */
    public enum Blade { WHOLE, BROKEN }

    /**
     * How one of them ended up: what they wear, how much of that the fire has had (0 to 1) and which side of them it had it from
     * (0 to 2), how much of their skin it has had, how grey they have gone at it, the sword, and how long it is since they slept (0 to 1).
     */
    public record Like(Worn worn, float seared, int side, float skin, boolean grey, Blade blade, float tired) {
        Like(Worn worn, float seared, int side, float skin, boolean grey, Blade blade) { this(worn, seared, side, skin, grey, blade, grey ? .8F : 0); }
    }

    /** The same one, white with it; as they were before any of this; and whoever scratches the mark, before either had happened to them. */
    public static final int GONE_WHITE = 12, UNHURT = 13, COUNTING = 14;

    public static final List<Like> LOOKS_LIKE = List.of(
            new Like(Worn.OWN, 1, 0, 0, false, Blade.WHOLE),
            new Like(Worn.BAREHEADED, 1, 1, .55F, false, Blade.WHOLE),
            new Like(Worn.DIAMOND, .9F, 2, .3F, false, Blade.WHOLE),
            new Like(Worn.IRON, 1, 1, .7F, false, Blade.WHOLE),
            new Like(Worn.NETHERITE, 1, 0, .7F, false, Blade.BROKEN, .6F),
            new Like(Worn.NOTHING, 0, 0, 1, false, Blade.WHOLE),
            new Like(Worn.GOLD, .92F, 2, .25F, false, Blade.WHOLE),
            new Like(Worn.LEATHER, 1, 1, .5F, false, Blade.WHOLE),
            new Like(Worn.CHAIN, .95F, 2, .4F, true, Blade.WHOLE),
            new Like(Worn.RADIATION, 1, 0, .3F, false, Blade.WHOLE),
            new Like(Worn.ODDS, .9F, 1, .75F, false, Blade.BROKEN),
            new Like(Worn.NOTHING, 0, 0, .3F, true, Blade.WHOLE, 1),
            new Like(Worn.BAREHEADED, 1, 0, .38F, true, Blade.WHOLE, 1),
            new Like(Worn.OWN, 0, 0, 0, false, Blade.WHOLE),
            new Like(Worn.BAREHEADED, 1, 0, .32F, false, Blade.WHOLE, .8F));
    /** How many of those are somebody else each: the rest are one of them again. */
    private static final int KINDS = GONE_WHITE;

    // ------------------------------------------------------------------ when, and where

    /** Those before the lens that doesn't move, on the very spot, one after another: when each is thrown back into it, and when they go again. */
    private static final float[][] AGAIN = {{608, 640}, {647, 672}, {678, 696}, {701, 712}, {716, 723}, {726, 731}, {733, 737}, {739, 742}, {743, 746}, {747, 750}, {751, 754}};
    /** Which of them each is. (Whoever it was the first time is first; then nobody is the same twice running.) */
    private static final int[] WHO = {0, 3, 1, 4, 6, 5, 2, 10, 8, 9, 7};

    /** Every one of them, in the order they come. */
    public static final List<Try> ALL_OF_THEM = List.copyOf(all());

    /** The ones who go one after another before the lens that doesn't move: the ones their going back is heard for. */
    public static List<Try> again() { return ALL_OF_THEM.subList(0, AGAIN.length); }

    private static List<Try> all() {
        List<Try> out = new ArrayList<>();
        for (int i = 0; i < AGAIN.length; i++) {
            // (They are only ever standing by the time there is no time for more.)
            Act act = i < 4 ? Act.COMES : i % 3 == 1 ? Act.HOLDS : i % 3 == 2 ? Act.KNEELS : Act.HEARS;
            out.add(new Try(out.size(), AGAIN[i][0], AGAIN[i][1], true, 0, 0, 0, act, WHO[i], false));
        }
        // And round them, for a moment at a time, more and more of them.
        round(out, 664, 22, -2.7, .4, 0, Act.KNEELS, 5);
        round(out, 684, 20, 1.5, 1.7, 20, Act.SITS, 6);
        round(out, 692, 18, -4.4, -.6, 0, Act.HOLDS, 2);
        round(out, 700, 14, -1.7, 2.5, -40, Act.MARKS, 7);
        round(out, 706, 16, -3.4, 1.5, 0, Act.RAGES, 3);
        round(out, 712, 12, 1.7, -.7, 0, Act.KNEELS, 11);
        round(out, 717, 12, -5.6, .8, 0, Act.PACES, 1);
        round(out, 721, 9, -2.2, -.9, 0, Act.COMES, 9);
        round(out, 724, 9, 1.4, 2.2, -120, Act.TELLS, 10);
        round(out, 728, 8, -3.9, 2.6, 30, Act.SITS, 8);
        round(out, 731, 8, -1.5, 1.4, 0, Act.HOLDS, 4);
        round(out, 734, 7, 1.9, -.6, 0, Act.RAGES, 5);
        round(out, 737, 7, -5.0, -.4, 0, Act.KNEELS, 0);
        round(out, 740, 6, -2.9, 1.1, 90, Act.TELLS, 2);
        round(out, 741, 6, -4.5, 1.2, -90, Act.HEARS, 6);
        round(out, 743, 5, 1.3, 1.5, 0, Act.MARKS, 3);
        round(out, 745, 6, -1.9, 2.3, 0, Act.SITS, 1);
        round(out, 746, 5, -3.3, -.8, 0, Act.HOLDS, 9);
        round(out, 748, 8, 1.9, -.5, 0, Act.HOLDS, 11);
        round(out, 749, 7, -6.2, 1.6, 0, Act.RAGES, 7);
        round(out, 750, 6, -2.4, .2, 0, Act.COMES, 4);
        round(out, 751, 5, -4.0, 2.2, 0, Act.MARKS, 8);
        round(out, 752, 4, 1.2, 2.4, 0, Act.KNEELS, 10);
        round(out, 752, 4, -5.3, -.2, 0, Act.HOLDS, 5);
        // One of them at the marks (TriesFilm has them at the one it is), who sees two of everything by the time their eyes close.
        shot(out, TALLY, IDEA, 0, 0, 180, Act.TALLIES, COUNTING);
        mirage(out, NODS, IDEA - 4, 0, 0, 180, Act.TALLIES, COUNTING);
        shot(out, TALLY, IDEA, -3.6, -1.2, 0, Act.HOLDS, 3);
        shot(out, TALLY, IDEA, 3.4, -1.1, -25, Act.SITS, 7);
        // The one whose sword broke, who has it now; and the one who has been at it the longest, who doesn't look up.
        shot(out, IDEA, TALK, -.35, -.75, 142, Act.HOPES, 4);
        shot(out, IDEA, TALK, .85, .6, 172, Act.MARKS, 11);
        shot(out, IDEA, TALK, -3.0, .7, 40, Act.SITS, 8);
        shot(out, IDEA, TALK, 3.3, -1.3, 0, Act.HOLDS, 6);
        shot(out, IDEA, TALK, -2.3, -1.4, 0, Act.KNEELS, 10);
        // Two of them: the one whose sword broke, telling the one who is new to it. And behind them, some who have stopped listening.
        two(out, TALK, TALK_TWO, 4, 0);
        shot(out, TALK, TALK_TWO, 2.9, -1.0, -30, Act.SITS, 6);
        shot(out, TALK, TALK_TWO, -3.3, -1.3, 0, Act.HOLDS, 3);
        // Two others: the one who has been at it the longest.
        two(out, TALK_TWO, TALK_MORE, 11, 2);
        shot(out, TALK_TWO, TALK_MORE, -2.7, -.9, 40, Act.KNEELS, 1);
        shot(out, TALK_TWO, TALK_MORE, 3.5, -1.2, 0, Act.RAGES, 7);
        shot(out, TALK_TWO, TALK_MORE, 2.2, -1.6, 0, Act.HEARS, 9);
        // More of them, round in a ring, and none of them agreed.
        shot(out, TALK_MORE, THINK, -1.15, -.5, 75, Act.TELLS, 3);
        shot(out, TALK_MORE, THINK, 1.2, -.35, -80, Act.TELLS, 9);
        shot(out, TALK_MORE, THINK, .15, -1.25, 180, Act.HEARS, 5);
        shot(out, TALK_MORE, THINK, -2.2, .55, 60, Act.SITS, 8);
        shot(out, TALK_MORE, THINK, 2.35, .6, -70, Act.HEARS, 10);
        shot(out, TALK_MORE, THINK, -3.6, -1.1, 0, Act.HOLDS, 6);
        shot(out, TALK_MORE, THINK, 3.7, -1.3, 0, Act.KNEELS, 2);
        // The one who scratched the mark, on their own; and, one after another, all they have done here, all of it at once.
        shot(out, THINK, BREAKS, 0, -.2, 168, Act.THINKS, GONE_WHITE);
        mirage(out, THINK + 5, CLEARS, -2.1, -1.0, 0, Act.HOLDS, GONE_WHITE);
        mirage(out, THINK + 11, CLEARS, 2.0, -1.3, 30, Act.KNEELS, GONE_WHITE);
        mirage(out, THINK + 17, CLEARS, -.9, -1.7, 0, Act.RAGES, GONE_WHITE);
        mirage(out, THINK + 22, CLEARS, 1.7, .1, -150, Act.TELLS, GONE_WHITE);
        mirage(out, THINK + 26, CLEARS, -1.6, .35, 120, Act.HEARS, GONE_WHITE);
        mirage(out, THINK + 30, CLEARS, .9, -1.6, 0, Act.HOLDS, GONE_WHITE);
        mirage(out, THINK + 33, CLEARS, -3.1, -.1, 60, Act.SITS, GONE_WHITE);
        mirage(out, THINK + 36, CLEARS, 3.0, -.4, 0, Act.RAGES, GONE_WHITE);
        mirage(out, THINK + 39, CLEARS, -2.7, -1.8, 0, Act.MARKS, GONE_WHITE);
        mirage(out, THINK + 41, CLEARS, 2.7, -1.9, 0, Act.HEARS, GONE_WHITE);
        mirage(out, THINK + 43, CLEARS, -4.0, -1.1, 0, Act.RAGES, GONE_WHITE);
        mirage(out, THINK + 45, CLEARS, 4.1, -1.2, 0, Act.KNEELS, GONE_WHITE);
        // And down, on their own; and somebody nobody has laid a hand on.
        shot(out, BREAKS, ALL, 0, -.75, 180, Act.BREAKS, GONE_WHITE);
        mirage(out, OFFERS, NOTHING_THERE + 6, 0, 1.05, 0, Act.OFFERS, UNHURT);
        crowd(out);
        return out;
    }

    /** One of them here for {@code ticks} from {@code in}, who goes again if that is before the lens moves. */
    private static void round(List<Try> out, int in, int ticks, double along, double back, float faces, Act act, int like) {
        out.add(new Try(out.size(), in, Math.min(TALLY, in + ticks), in + ticks < TALLY, along, back, faces, act, like, false));
    }
    /** One of them there for the whole of a shot. */
    private static void shot(List<Try> out, int from, int to, double along, double back, float faces, Act act, int like) {
        out.add(new Try(out.size(), from, to, false, along, back, faces, act, like, false));
    }
    /** One who isn't there, and is to be seen all the same. */
    private static void mirage(List<Try> out, int from, int to, double along, double back, float faces, Act act, int like) {
        out.add(new Try(out.size(), from, to, false, along, back, faces, act, like, true));
    }
    /** Two of them, face to face, on either side of where they all began. */
    private static void two(List<Try> out, int from, int to, int tells, int hears) {
        shot(out, from, to, -.8, 0, 90, Act.TELLS, tells);
        shot(out, from, to, .8, 0, -90, Act.HEARS, hears);
    }

    /** How many of them there are at once, and how near each other they stand. */
    public static final int CROWD = 52;
    private static final double APART = 1.15;

    /** All of them, before the fire from one side of it to the other, but for where the one who will be left is standing. */
    private static void crowd(List<Try> out) {
        List<double[]> spots = new ArrayList<>();
        for (int i = 0; spots.size() < CROWD && i < 4000; i++) {
            double along = 21 * (hash(41, i) - .5), back = -1.75 + 5.6 * hash(42, i) * hash(43, i);
            if (Math.abs(along) < 1.5 && Math.abs(back) < 1.6 || Math.abs(along) < .9 && back > 0) continue;
            boolean free = true;
            for (double[] s : spots) free &= Math.hypot(s[0] - along, s[1] - back) >= APART;
            if (free) spots.add(new double[]{along, back});
        }
        // Those furthest out go first, and the last of them from right beside whoever is left.
        spots.sort((a, b) -> Double.compare(Math.abs(b[0]) + 2 * hash(44, (int) (b[0] * 50)), Math.abs(a[0]) + 2 * hash(44, (int) (a[0] * 50))));
        Act[] acts = {Act.HEARS, Act.KNEELS, Act.HOLDS, Act.SITS, Act.HEARS, Act.RAGES, Act.MARKS, Act.TELLS, Act.HOLDS, Act.KNEELS, Act.PACES, Act.HEARS};
        for (int i = 0; i < spots.size(); i++) {
            double[] s = spots.get(i);
            Act act = acts[(int) (hash(45, i) * acts.length)];
            float faces = act == Act.TELLS ? hash(46, i) < .5F ? 90 : -90 : 50 * (hash(47, i) - .5F);
            // (Nobody beside another of the same: the looks go round.)
            out.add(new Try(out.size(), ALL, goes(i, spots.size()), true, s[0], s[1], faces, act, 1 + (i * 5 + (int) (3 * hash(48, i))) % (KINDS - 1), false));
        }
    }
    /** When the {@code i}th of {@code n} of them goes: slowly at first, and faster and faster. */
    private static float goes(int i, int n) { return THINS + (ALONE - THINS) * (1 - (float) Math.pow(1 - (i + 1F) / n, 2.6)); }

    /** Which of them it is that is scratched before the lens. (The user's own number, December 27, 2026: "395... didn't work".) */
    public static final int COUNTED = 395;
    /** How many of them there have been by the time the lens is next anywhere: every cut is that much later. */
    private static final int[][] LATER = {{IDEA, 806}, {STALE, 806}, {TALK, 1219}, {TALK_TWO, 1391}, {TALK_MORE, 1547}, {THINK, 2204}, {BREAKS, 2391}, {ALL, TIMELINES}};

    /** How many of them have been here by {@code u}: one for every mark in the ground (the last of them still being scratched: {@link #scored}). */
    public static int tried(float u) {
        if (u < FIRST) return 0;
        for (int i = LATER.length - 1; i >= 0; i--) if (u >= LATER[i][0]) return LATER[i][1];
        if (u >= TALLY) return u < SCORES ? COUNTED - 1 : COUNTED;
        int n = 1;
        for (float[] a : AGAIN) if (a[1] <= u) n++;
        // (More of them than the lens has time for, once they quicken.)
        float k = Mth.clamp((u - AGAIN[2][0]) / (TALLY - AGAIN[2][0]), 0, 1);
        return Math.min(COUNTED - 1, n + (int) ((COUNTED - AGAIN.length - 1) * k * k));
    }
    /** How much of the one before the lens is scratched yet, 0 to 1: dragged, and not all of it in one go. */
    public static float scored(float u) {
        float k = Mth.clamp((u - SCORES) / (SCORED - SCORES), 0, 1);
        return k < .45F ? .42F * Mth.sin(k / .45F * Mth.HALF_PI) : k < .55F ? .42F + .03F * (k - .45F) / .1F : Mth.lerp(1 - (1 - (k - .55F) / .45F) * (1 - (k - .55F) / .45F), .45F, 1);
    }

    private static float hash(int seed, int i) {
        int h = seed * 374761393 + i * 668265263;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFF) / 65535F;
    }
}
