package com.jayptucker.heroesevolved.endgame;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Every other time they tried (docs/the-living-seal.md, "2,473 timelines"): the middle of the ending that is undone
 * ({@link UndoneGeometry}), with time stopped and the fire a step away. They cut their way back, and are thrown back into this same
 * second, because that is where every one of those timelines ends: so whoever they were in each of them is here too, in what
 * was left of what they wore that time. First one after another, faster and faster, before a lens that doesn't move; then two of
 * them talking it over; then all of them at once, going, until one is left with the sword, who says how many it has been.
 *
 * <p>Its beats are on the film's own clock, as {@link UndoneGeometry}'s are. Read by the server ({@link Undone}, for the two lines),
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
    /** Two of them, talking; two others; and more of them. */
    public static final int TALK = 756, TALK_TWO = 794, TALK_MORE = 826;
    /** All of them; they begin to go, one after another; and one is left. */
    public static final int ALL = 856, THINS = 892, ALONE = 926;
    /** The sword comes up before their eyes; the sigh; "Only one.. out of 2,473 timelines..."; the lens goes round them; "Shit." */
    public static final int LOOKS = 940, SIGHS = 958, ONLY = 980, TURNS = 1042, SWEARS = 1050;

    /** What one of them is doing with the time there is. */
    public enum Act {
        /** Thrown back into it, onto a knee, and up again to face it. */ COMES,
        /** Down on a knee, done. */ KNEELS,
        /** Sat on the ground with the sword across them. */ SITS,
        /** Still holding all of it off at the end of two arms. */ HOLDS,
        /** Shouting at it. */ RAGES,
        /** On their knees, scratching one more of them into the ground. */ MARKS,
        /** Telling another of them what doesn't work; and being told. */ TELLS, HEARS,
        /** Up and down before it. */ PACES
    }

    /**
     * One of them: here from {@code in} until just before {@code out} (they cut their way out of it, if {@code goes}; else only the lens
     * leaves them); where, in blocks from where they all began, toward the side it is filmed from and away from the fire; which way they
     * face (degrees round from the fire toward the lens's side); what they are doing; and which of the {@link #LOOKS_LIKE} they are.
     */
    public record Try(int id, float in, float out, boolean goes, double along, double back, float faces, Act act, int like) {
        public boolean here(float u) { return u >= in && u < out; }
        /** Where they are, {@code from} where it all is, {@code away} from the fire and {@code side} to the lens's side of that. */
        public Vec3 at(Vec3 from, Vec3 away, Vec3 side, float u) {
            // (Pacing, four steps one way and four back.)
            double walked = act == Act.PACES ? pace(u + id * 17) : 0;
            return from.add(side.scale(along + walked)).add(away.scale(back));
        }
        /** The way they face. */
        public Vec3 way(Vec3 away, Vec3 side, float u) {
            double a = Math.toRadians(act == Act.PACES ? paces(u + id * 17) > 0 ? 90 : -90 : faces);
            return away.scale(-Math.cos(a)).add(side.scale(Math.sin(a)));
        }
        /** How long the cut that takes them away takes them: less, the less time they have. */
        public float cut() { return Math.min(TriesMotion.GO, Math.max(2.5F, (out - in) * .45F)); }
    }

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
     * (0 to 2), how much of their skin it has had, how grey they have gone at it, and the sword.
     */
    public record Like(Worn worn, float seared, int side, float skin, boolean grey, Blade blade) {}

    public static final List<Like> LOOKS_LIKE = List.of(
            new Like(Worn.OWN, 1, 0, 0, false, Blade.WHOLE),
            new Like(Worn.BAREHEADED, 1, 1, .55F, false, Blade.WHOLE),
            new Like(Worn.DIAMOND, .9F, 2, .3F, false, Blade.WHOLE),
            new Like(Worn.IRON, 1, 1, .7F, false, Blade.WHOLE),
            new Like(Worn.NETHERITE, 1, 0, .85F, false, Blade.BROKEN),
            new Like(Worn.NOTHING, 0, 0, 1, false, Blade.WHOLE),
            new Like(Worn.GOLD, .92F, 2, .25F, false, Blade.WHOLE),
            new Like(Worn.LEATHER, 1, 1, .5F, false, Blade.WHOLE),
            new Like(Worn.CHAIN, .95F, 2, .4F, true, Blade.WHOLE),
            new Like(Worn.RADIATION, 1, 0, .3F, false, Blade.WHOLE),
            new Like(Worn.ODDS, .9F, 1, .75F, false, Blade.BROKEN),
            new Like(Worn.NOTHING, 0, 0, .3F, true, Blade.WHOLE));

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
            out.add(new Try(out.size(), AGAIN[i][0], AGAIN[i][1], true, 0, 0, 0, act, WHO[i]));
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
        shot(out, TALK_MORE, ALL, -1.15, -.5, 75, Act.TELLS, 3);
        shot(out, TALK_MORE, ALL, 1.2, -.35, -80, Act.TELLS, 9);
        shot(out, TALK_MORE, ALL, .15, -1.25, 180, Act.HEARS, 5);
        shot(out, TALK_MORE, ALL, -2.2, .55, 60, Act.SITS, 8);
        shot(out, TALK_MORE, ALL, 2.35, .6, -70, Act.HEARS, 10);
        shot(out, TALK_MORE, ALL, -3.6, -1.1, 0, Act.HOLDS, 6);
        shot(out, TALK_MORE, ALL, 3.7, -1.3, 0, Act.KNEELS, 2);
        crowd(out);
        return out;
    }

    /** One of them here for {@code ticks} from {@code in}, who goes again if that is before the lens moves. */
    private static void round(List<Try> out, int in, int ticks, double along, double back, float faces, Act act, int like) {
        out.add(new Try(out.size(), in, Math.min(TALK, in + ticks), in + ticks < TALK, along, back, faces, act, like));
    }
    /** One of them there for the whole of a shot. */
    private static void shot(List<Try> out, int from, int to, double along, double back, float faces, Act act, int like) {
        out.add(new Try(out.size(), from, to, false, along, back, faces, act, like));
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
            out.add(new Try(out.size(), ALL, goes(i, spots.size()), true, s[0], s[1], faces, act, 1 + (i * 5 + (int) (3 * hash(48, i))) % (LOOKS_LIKE.size() - 1)));
        }
    }
    /** When the {@code i}th of {@code n} of them goes: slowly at first, and faster and faster. */
    private static float goes(int i, int n) { return THINS + (ALONE - THINS) * (1 - (float) Math.pow(1 - (i + 1F) / n, 2.6)); }

    /** How many of them have been here by {@code u}: one for every mark in the ground. */
    public static int tried(float u) {
        if (u < FIRST) return 0;
        if (u >= ALL) return TIMELINES;
        int n = 1;
        for (float[] a : AGAIN) if (a[1] <= u) n++;
        // (More of them than the lens has time for, once they quicken.)
        float k = Mth.clamp((u - AGAIN[2][0]) / (ALL - AGAIN[2][0]), 0, 1);
        return Math.min(TIMELINES, n + (int) ((TIMELINES - AGAIN.length - 1) * k * k * k));
    }

    private static float hash(int seed, int i) {
        int h = seed * 374761393 + i * 668265263;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFF) / 65535F;
    }
}
