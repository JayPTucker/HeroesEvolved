package com.jayptucker.heroesevolved.cutscene;

import com.jayptucker.heroesevolved.endgame.EndBattle;
import com.jayptucker.heroesevolved.endgame.EndClientState;
import com.jayptucker.heroesevolved.endgame.EndView;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The clock every film runs on ({@link SteadyClock}), in a world played for a year, with servers that keep time well and badly. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class CutsceneClockGameTests {
    /** A world millions of ticks old, where a float can't tell one tick from the next. */
    private static final long OLD = 26_112_551L;
    private static final int FPS = 150;

    /** What a film saw of a clock: the smallest and the largest step it took in a frame, and how far it got from the server's. */
    private record Seen(double least, double most, double off, double end) {}

    /**
     * {@code seconds} of a film. The client counts twenty ticks a second; the server counts {@code pace} as many, stands still
     * for {@code stall} seconds from the third on, and says what time it is every twenty of its ticks.
     */
    private static Seen play(double pace, double stall, int seconds) {
        SteadyClock clock = new SteadyClock();
        long level = OLD;
        double least = Double.MAX_VALUE, most = 0, off = 0, before = Double.NaN;
        long told = 0;
        double start = OLD;
        for (int f = 0; f < seconds * FPS; f++) {
            double at = f / (double) FPS, ran = at < 3 ? at : Math.max(3, at - stall), server = ran * 20 * pace;
            int ticks = (int) (at * 20);
            // The client's own tick, then the server's word.
            if (ticks > (int) ((f - 1) / (double) FPS * 20) && f > 0) level++;
            if ((long) (server / 20) > told) { told = (long) (server / 20); clock.set(level, OLD + told * 20); level = OLD + told * 20; }
            double raw = level + (at * 20 - ticks);
            clock.frame(raw);
            float since = (float) (clock.at(raw) - start);
            if (!Double.isNaN(before)) { least = Math.min(least, since - before); most = Math.max(most, since - before); }
            before = since;
            if (stall == 0 || at < 3) off = Math.max(off, Math.abs(since - server));
        }
        return new Seen(least, most, off, before - (seconds - stall) * 20 * pace);
    }

    @GameTest(template = "rewind_empty", batch = "cutscene.clock", timeoutTicks = 40)
    public static void aFilmMovesOnEveryFrameInAnOldWorld(GameTestHelper h) {
        double frame = 20.0 / FPS;
        Seen good = play(1, 0, 20);
        h.assertTrue(Math.abs(good.least - frame) < .001 && Math.abs(good.most - frame) < .001, "On time, every frame is as long as the last: " + good);
        h.assertTrue(good.off < .01, "and it is the level's own clock: " + good);
        // What it was: a long plus a float is a float.
        float was = OLD + .3F, is = OLD + .9F;
        h.assertTrue(was == is, "(A float can't hold a part of a tick here, which is why there is a film clock)");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "cutscene.clock", timeoutTicks = 40)
    public static void aSlowServerNeverPullsAFilmBack(GameTestHelper h) {
        double frame = 20.0 / FPS;
        for (double pace : new double[] {.97, .8, .5, 1.03}) {
            Seen slow = play(pace, 0, 40);
            h.assertTrue(slow.least > 0, "A server at " + pace + " of its pace never takes a film back: " + slow);
            h.assertTrue(slow.most < frame * 1.8, "nor makes it leap: " + slow);
            // At half speed the server's first word comes two seconds in, 20 ticks late already, and only the second tells its pace.
            h.assertTrue(slow.off < (pace < .8 ? 35 : 14), "and the film keeps near its time: " + slow);
            h.assertTrue(Math.abs(slow.end) < 3, "and is on it by the end: " + slow);
        }
        Seen stopped = play(1, 2, 40);
        h.assertTrue(stopped.least > 0 && stopped.most < frame * 1.8, "Nor does a server that stops for two seconds: " + stopped);
        h.assertTrue(Math.abs(stopped.end) < 3, "and half a minute on it has caught up: " + stopped);
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "cutscene.clock", timeoutTicks = 40)
    public static void anotherWorldsTimeIsTakenAtOnce(GameTestHelper h) {
        SteadyClock clock = new SteadyClock();
        clock.frame(100.5);
        clock.set(100, 5_000_000);
        clock.frame(5_000_000.6);
        h.assertTrue(Math.abs(clock.at(5_000_000.6) - 5_000_000.6) < 1e-6, "A leap no film should run through is taken at once");
        clock.reset();
        clock.frame(7);
        h.assertTrue(clock.offset() == 0, "and a new level starts afresh");
        h.succeed();
    }

    /** The End fight tells everyone how far its scripted beats are four times a second (Sylar's reveal, his death): early or late, they never hop. */
    @GameTest(template = "rewind_empty", batch = "cutscene.clock", timeoutTicks = 40)
    public static void sylarsRevealNeverHopsAsTheServersWordArrives(GameTestHelper h) {
        EndClientState.clear();
        // When each word of the server's (at 5, 10, 15...) reaches a client that has counted so many ticks by then.
        int[] late = {0, 1, 0, -1, 0, 1, 1, 0, -1, 0, 0, 1, 0, -1, -1, 0, 0, 0, 0};
        EndClientState.accept(view(0));
        float before = 0, least = 9, most = 0;
        for (int tick = 0; tick < 5 * late.length; tick++) {
            for (int f = 0; f < 5; f++) {
                float partial = f / 5F, age = EndClientState.age(partial);
                if (tick + f > 0) { least = Math.min(least, age - before); most = Math.max(most, age - before); }
                before = age;
                for (int w = 1; w < late.length; w++) if (f == 2 && 5 * w + late[w] == tick) EndClientState.accept(view(5 * w));
            }
            EndClientState.tick(1);
        }
        float end = EndClientState.age(0);
        // A word of another beat, or one far from what is drawn, is taken as it is.
        EndClientState.accept(view(300));
        float leapt = EndClientState.age(0);
        EndClientState.clear();
        // (Taken at once, a word a tick late or early is a frame of -.8 or 1.2.)
        h.assertTrue(least > .05F && most < .36F, "A frame is a fifth of a tick, and never back nor a leap: " + least + " to " + most);
        h.assertTrue(Math.abs(end - 5 * late.length) < 1, "and it keeps the server's time: " + end + " at " + 5 * late.length);
        h.assertTrue(leapt == 300, "A leap is a leap: " + leapt);
        h.succeed();
    }

    private static EndView view(int age) {
        EndView e = EndView.EMPTY;
        return new EndView(EndBattle.CHANGE, 1, 0, age, -1, -1, -1, 0, 0, 0, 64, e.refuge(), e.spires(), e.anchors(), e.seal(), e.duel());
    }
}
