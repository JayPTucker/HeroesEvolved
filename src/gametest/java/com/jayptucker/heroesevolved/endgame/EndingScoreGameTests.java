package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.endgame.ReckoningGeometry.Cast;
import com.jayptucker.heroesevolved.endgame.hole.DriftGeometry;
import com.jayptucker.heroesevolved.endgame.hole.HoleGeometry;
import com.jayptucker.heroesevolved.network.LastCutPayload;
import com.jayptucker.heroesevolved.newworld.LoadingGeometry;
import com.jayptucker.heroesevolved.newworld.NewWorldGeometry;
import com.jayptucker.heroesevolved.newworld.ThroneGeometry;
import com.jayptucker.heroesevolved.newworld.VolumeGeometry;
import com.jayptucker.heroesevolved.sounds.FilmMarks;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntToDoubleFunction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The ending's music (endgame/EndingScore) played through the ending tick by tick, as the game plays it, whichever way the ending goes:
 * it never stops, it crosses over no more than it has to, and each great moment has its own beat under it.
 */
@GameTestHolder("heroesevolved") @PrefixGameTestTemplate(false)
public final class EndingScoreGameTests {
    /** A run through: where the music is, tick after tick. */
    private static final class Heard {
        double at = Double.NaN;
        int crossed, struck, ticks, since;
        final List<String> wrong = new ArrayList<>();
        final List<String> where = new ArrayList<>();

        /** {@code pace}: how fast the server's clock runs against the music's. */
        void play(int length, double pace, IntToDoubleFunction place) {
            for (double t = 0; t < length; t += pace) hear(place.applyAsDouble((int) t));
        }

        void hear(double wanted) {
            ticks++;
            if (Double.isNaN(wanted)) { wrong.add("nowhere at tick " + ticks); return; }
            if (Double.isNaN(at)) { at = wanted; return; }
            at += .05;
            var step = EndingScore.MARKS.step(wanted, at, ++since);
            if (step == FilmMarks.Step.ON) { if (Math.abs(wanted - at) > (since < 60 ? 3.05 : 1.6)) wrong.add("%.2f s out at %.2f".formatted(at - wanted, wanted)); return; }
            where.add("%.1f to %.1f%s".formatted(at, wanted, step == FilmMarks.Step.STRIKE ? " hard" : ""));
            if (step == FilmMarks.Step.CROSS) crossed++; else struck++;
            since = 0;
            at = step == FilmMarks.Step.STRIKE ? EndingScore.MARKS.blow(wanted, .16) : wanted;
        }

        /** What is heard now is the beat at {@code beat}, or no further off it than the music is let be ({@code within}). */
        void beat(String what, double beat) { beat(what, beat, .3); }
        void beat(String what, double beat, double within) { if (Math.abs(at - beat) > within) wrong.add("%s at %.2f, its beat is at %.2f".formatted(what, at, beat)); }
    }

    private static LastCutPayload cut(Cast cast, boolean others, boolean undone) {
        var runs = others ? List.of(new LastCutGeometry.Run(9, 1, Vec3.ZERO, new Vec3(1, 0, 0), 40)) : List.<LastCutGeometry.Run>of();
        var scene = undone ? new UndoneGeometry.Scene(List.of(new UndoneGeometry.Part(9, Vec3.ZERO, Vec3.ZERO, Vec3.ZERO, Vec3.ZERO)), false) : UndoneGeometry.Scene.NONE;
        return new LastCutPayload(1000, 7, 9, -1, false, ItemStack.EMPTY, Vec3.ZERO, new Vec3(1, 0, 0), Vec3.ZERO, Vec3.ZERO, Vec3.ZERO,
                cast == Cast.NONE ? LastCutPayload.Company.NOBODY : new LastCutPayload.Company(cast, 1, 2, Vec3.ZERO, Vec3.ZERO, Vec3.ZERO, Vec3.ZERO), runs, scene);
    }

    /** His death to the end of the drift; the island takes {@code eaten} ticks from when it begins to go. */
    private static Heard death(LastCutPayload cut, int eaten, double pace) {
        Heard heard = new Heard();
        int inside = cut.players() + HoleGeometry.SWEEP_FROM + HoleGeometry.SWEEP_TICKS, end = cut.players() + HoleGeometry.SWEEP_FROM + eaten + 40;
        int from = -cut.lead();
        heard.play(end - from, pace, i -> {
            int t = from + i;
            double at = EndingScore.death(cut, t, t < inside ? -1 : end - t);
            // (A server that runs slow falls behind for one more second after the last moment the music is put right.)
            if (Math.abs(t - cut.wave()) < pace && t >= cut.wave()) heard.beat("the blast", EndingScore.STRIKE + EndGeometry.WAVE / 20.0 - .05, .3 + (1 - pace));
            return at;
        });
        heard.play(DriftGeometry.LENGTH, 1, EndingScore::adrift);
        return heard;
    }

    /** On into the new world: {@code loading} ticks in the sky, the fall from {@code up} blocks, and everything after it. */
    private static void landing(Heard heard, int loading, double up, int lag, boolean titled, boolean throne) {
        heard.play(loading, 1, EndingScore::loading);
        double y = up, fast = LoadingGeometry.FALL;
        int waited = loading;
        for (int eyes = LoadingGeometry.EYES_FROM; y > .6; eyes++) {
            boolean thrown = eyes >= NewWorldGeometry.EYES;
            heard.hear(EndingScore.falling(EndingScore.toGround(y, thrown ? -1 : eyes, fast), ++waited));
            // As the game does it: thrown down, and falling faster and faster from there.
            if (eyes == NewWorldGeometry.EYES - 1) fast = NewWorldGeometry.THROWN;
            y -= fast;
            if (thrown) fast = (fast + .08) * .98;
        }
        for (int i = 0; i < lag; i++) heard.hear(EndingScore.falling(EndingScore.toGround(y - i * .01, -1, .08), ++waited));
        int over = NewWorldGeometry.AFTER + (titled ? VolumeGeometry.TITLE : 0), all = over + (throne ? ThroneGeometry.LENGTH : 0);
        heard.play(all, 1, i -> { if (i == 1) heard.beat("the strike", EndingScore.LANDED + lag * .05); return EndingScore.landed(i, over); });
        if (titled || throne) heard.beat("the end", throne ? EndingScore.THRONE + ThroneGeometry.LENGTH / 20.0 : EndingScore.THRONE);
    }

    @GameTest(template = "rewind_empty", batch = "ending_score")
    public static void withThemBothItIsPlayedStraightThrough(GameTestHelper h) {
        Heard heard = death(cut(Cast.BOTH, true, true), 640, 1);
        landing(heard, 170, LoadingGeometry.FALL * 92 + 212, 2, true, true);
        System.out.println("ENDING_SCORE both: " + heard.crossed + " crossed, " + heard.struck + " struck " + heard.where);
        h.assertTrue(heard.wrong.isEmpty(), "The music went wrong: " + heard.wrong);
        for (int tick : new int[]{EndGeometry.WAVE, EndGeometry.HOLE_OPEN})
            h.assertTrue(!Double.isNaN(EndingScore.MARKS.blow(EndingScore.STRIKE + tick / 20.0 + .01, .05)), "The blast and the hole each have their own downbeat, and there is none at " + tick);
        // (Once to be with the island as it goes, at the very most, and once out of the wait into the fall.)
        h.assertTrue(heard.crossed <= 2 && heard.struck == 0, "It should all but play straight through: " + heard.where);
        h.succeed();
    }

    /** Inside stopped time there is no great downbeat for a minute: a game that stuttered as he went off is put right there all the same, where nothing plays that it would be heard in. */
    @GameTest(template = "rewind_empty", batch = "ending_score")
    public static void whatTheyTryIsOnItsBeatHoweverLateItComesToIt(GameTestHelper h) {
        double[][] beats = {{TriesGeometry.FIRST, EndingScore.GOES}, {TriesGeometry.HITS, EndingScore.THINK}, {TriesGeometry.HITS_AGAIN, EndingScore.THINKS}, {TriesGeometry.OFFERS, EndingScore.HAND}};
        LastCutPayload cut = cut(Cast.BOTH, true, true);
        for (double[] b : beats) h.assertTrue(Math.abs(EndingScore.death(cut, (float) b[0] - UndoneGeometry.LEAD, -1) - b[1]) < .001, "The film has moved from under the music's beat at " + b[1]);
        for (double late : new double[]{0, .45, -.45, .95, -.95, 1.4}) for (int from : new int[]{420, 780, 1140}) {
            Heard heard = new Heard();
            heard.at = EndingScore.death(cut, from - UndoneGeometry.LEAD, -1) - late;
            heard.since = 60;
            heard.play(UndoneGeometry.REWIND - from, 1, i -> {
                int u = from + i;
                for (double[] b : beats) if (u == (int) b[0] + 1 && u > from + 60) heard.beat("late by %.2f from %d, tick %d".formatted(late, from, u), b[1] + .05);
                return EndingScore.death(cut, u - UndoneGeometry.LEAD, -1);
            });
            h.assertTrue(heard.wrong.isEmpty(), "The music went wrong: " + heard.wrong);
            h.assertTrue(heard.crossed + heard.struck == (late == 0 ? 0 : 1), "It is put right once, and stays: " + heard.where);
        }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "ending_score")
    public static void whoeverIsThereItKeepsToTheScene(GameTestHelper h) {
        StringBuilder all = new StringBuilder();
        for (Cast cast : Cast.values()) for (boolean others : new boolean[]{true, false}) for (boolean undone : new boolean[]{true, false}) for (int eaten : new int[]{160, 400, 640, 700, 1100, 2000}) {
            Heard heard = death(cut(cast, others, undone), eaten, 1);
            String who = cast + (others ? ", others" : "") + (undone ? ", undone" : "") + ", island " + eaten;
            all.append("\nENDING_SCORE ").append(who).append(": ").append(heard.where);
            h.assertTrue(heard.wrong.isEmpty(), who + ": the music went wrong: " + heard.wrong);
            // (With nobody to see to them, or no later self to say goodbye, that part is left out.)
            int most = 1 + (cast == Cast.BOTH ? 0 : 2) + (others && undone ? 0 : 1) + Math.max(0, (eaten - 640) / 160 + 1);
            h.assertTrue(heard.crossed + heard.struck <= most, who + ": it crossed over " + heard.where);
        }
        System.out.println(all);
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "ending_score")
    public static void howeverLongTheNewWorldTakesItGoesRoundUntilTheFall(GameTestHelper h) {
        double round = EndingScore.WAIT_TO - EndingScore.WAIT_FROM;
        for (int loading : new int[]{40, LoadingGeometry.LEAST, 170, 400, LoadingGeometry.MOST, 2400}) for (int lag : new int[]{0, 3, 10}) for (int drop : new int[]{70, 130, 212, 300}) {
            Heard heard = new Heard();
            heard.play(DriftGeometry.LENGTH, 1, EndingScore::adrift);
            landing(heard, loading, LoadingGeometry.FALL * 92 + drop, lag, true, true);
            String how = "loading " + loading + ", lag " + lag + ", dropped " + drop;
            h.assertTrue(heard.wrong.isEmpty(), how + ": the music went wrong: " + heard.wrong);
            h.assertTrue(heard.crossed + heard.struck <= 2 + Math.max(0, (loading / 20.0 - 8) / round + 1), how + ": it crossed over " + heard.where);
        }
        // The title or the Endborn's scene off, or neither.
        for (boolean titled : new boolean[]{true, false}) for (boolean throne : new boolean[]{true, false}) {
            Heard heard = new Heard();
            landing(heard, 170, LoadingGeometry.FALL * 92 + 212, 2, titled, throne);
            h.assertTrue(heard.wrong.isEmpty(), "titled " + titled + ", throne " + throne + ": " + heard.wrong);
        }
        h.succeed();
    }

    /** A server whose clock wanders by a quarter of a second, as every one does with this many bodies in the scene: the music is left alone. */
    @GameTest(template = "rewind_empty", batch = "ending_score")
    public static void aServerThatWandersIsLeftAlone(GameTestHelper h) {
        LastCutPayload cut = cut(Cast.BOTH, true, true);
        for (int wave : new int[]{170, 410, 900}) {
            Heard heard = new Heard();
            heard.play(cut.lead() + leapOf(cut), 1, i -> EndingScore.death(cut, i - cut.lead(), -1) + .25 * Math.sin(i * 2 * Math.PI / wave));
            h.assertTrue(heard.wrong.isEmpty() && heard.crossed + heard.struck == 0, "Wandering once in " + wave + " ticks: " + heard.wrong + " " + heard.where);
        }
        h.succeed();
    }

    private static int leapOf(LastCutPayload cut) { return EndingScore.leap(cut) - 5; }

    /** A server a tenth behind for the whole of it: the music is put right now and then under something quiet, not every few seconds. */
    @GameTest(template = "rewind_empty", batch = "ending_score")
    public static void aSlowServerIsWaitedFor(GameTestHelper h) {
        Heard heard = death(cut(Cast.BOTH, true, true), 640, .9);
        System.out.println("ENDING_SCORE slow: " + heard.where);
        h.assertTrue(heard.wrong.isEmpty(), "The music went wrong: " + heard.wrong);
        // (Five minutes of it: once in eleven or twelve seconds, and the four times inside stopped time that nothing else would put it right.)
        h.assertTrue(heard.crossed + heard.struck <= 26, "It crossed over all the time: " + heard.where);
        // At half speed as the scene opens and the world is still busy: at most once in three seconds, and no beat is lost.
        Heard busy = new Heard();
        busy.play(16 * 20, .5, i -> EndingScore.death(cut(Cast.BOTH, true, true), i - UndoneGeometry.LEAD, -1));
        System.out.println("ENDING_SCORE busy: " + busy.where);
        h.assertTrue(busy.wrong.isEmpty(), "The music went wrong: " + busy.wrong);
        h.assertTrue(busy.crossed + busy.struck <= 32 / 3 + 1, "It crossed over all the time: " + busy.where);
        h.succeed();
    }
}
