package com.jayptucker.heroesevolved.endportal;


import static com.jayptucker.heroesevolved.endportal.PlungeGeometry.*;

import com.jayptucker.heroesevolved.sounds.FilmMarks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The music of being dragged into the End ({@link PlungeScore}): the scene's beats are where the recording has them, and it is played through the scene as the game plays it, however long anyone waits. */
@GameTestHolder("heroesevolved") @PrefixGameTestTemplate(false)
public final class PlungeScoreGameTests {
    /** Played tick by tick: where it is, and what went wrong. */
    private static final class Heard {
        double at = Double.NaN;
        int crossed, struck, since;
        final List<String> where = new ArrayList<>(), wrong = new ArrayList<>();

        void hear(double wanted) {
            if (Double.isNaN(at)) { at = wanted; return; }
            at += .05;
            since++;
            var step = PlungeScore.MARKS.step(wanted, at, since);
            if (step == FilmMarks.Step.ON) { if (Math.abs(wanted - at) > 1.6) wrong.add("%.2f s out at %.2f".formatted(at - wanted, wanted)); return; }
            where.add("%.1f to %.1f%s".formatted(at, wanted, step == FilmMarks.Step.STRIKE ? " hard" : ""));
            if (step == FilmMarks.Step.CROSS) crossed++; else struck++;
            since = 0;
            at = step == FilmMarks.Step.STRIKE ? PlungeScore.MARKS.blow(wanted, .16) : wanted;
        }
        void beat(String what, double beat) { if (Math.abs(at - beat) > .3) wrong.add("%s at %.2f, its beat is at %.2f".formatted(what, at, beat)); }
    }

    private static Heard played(int slot, int count, int loading, int waits, boolean skips) {
        Heard heard = new Heard();
        for (int t = 0; t < taken(slot, count); t++) heard.hear(PlungeScore.pull(t));
        for (int t = 0; t < loading; t++) heard.hear(PlungeScore.under(heard.at));
        for (int t = 1; t <= (skips ? 40 : LENGTH); t++) {
            heard.hear(PlungeScore.fall(t, heard.at));
            if (t == 3) heard.beat("the fall", PlungeScore.FALL + .15);
            if (t == TEAR) heard.beat("it tears", PlungeScore.TEARS);
        }
        for (int t = 0; t < waits; t++) heard.hear(PlungeScore.fall(LENGTH, heard.at));
        for (int t = -6; t < arrive(count); t++) {
            heard.hear(PlungeScore.arrive(t, count, heard.at));
            if (t == 2) heard.beat("the breach", PlungeScore.BREACH + .1);
        }
        for (int t = 0; t < SPEAKS; t++) {
            heard.hear(PlungeScore.titles(t));
            if (t == 32) heard.beat("the light on the title", PlungeScore.FIRST_BAR);
            if (t == LANDS) heard.beat("it lands", PlungeScore.LANDS_AT);
        }
        return heard;
    }

    @GameTest(template = "rewind_empty") public static void theSceneIsWhereItsMusicHasIt(GameTestHelper h) {
        double[][] same = {{HELD, PlungeScore.HELD_AT}, {swept(0, 4), PlungeScore.SWEPT}, {swept(3, 4), PlungeScore.SWEPT + 3 * PlungeScore.SWEPT_GAP}, {TEAR, PlungeScore.TEARS - PlungeScore.FALL}, {PULL, PlungeScore.HAS_THEM - PlungeScore.FALL},
                {LIGHT, PlungeScore.LIT - PlungeScore.FALL}, {out(0, 4), PlungeScore.THROWN - PlungeScore.BREACH}, {out(3, 4), PlungeScore.THROWN + 3 * PlungeScore.OUT_NEXT - PlungeScore.BREACH}, {arrive(4), PlungeScore.TITLES - PlungeScore.BREACH},
                {ChapterGeometry.IN, PlungeScore.FIRST_BAR - PlungeScore.TITLES}, {LANDS, PlungeScore.LANDS_AT - PlungeScore.TITLES}, {SPEAKS, PlungeScore.SPEAKS_AT - PlungeScore.TITLES}, {9, .45}};
        for (int i = 0; i < same.length; i++) h.assertTrue(Math.abs(same[i][0] / 20 - same[i][1]) < .06, "Beat " + i + " is at %.2f s in the scene and %.2f in the music".formatted(same[i][0] / 20, same[i][1]));
        h.assertTrue(JOLT_EVERY == 9, "A tug is one in .45 s in the music, and one in " + JOLT_EVERY + " ticks in the scene");
        h.succeed();
    }

    @GameTest(template = "rewind_empty") public static void howeverLongAnyoneWaitsItNeverStops(GameTestHelper h) {
        for (int count = 1; count <= 12; count++) for (int slot = 0; slot < count; slot++) for (int loading : new int[] {0, 12, 40, 200, 700}) for (int waits : new int[] {0, 8, 30, 160, 440}) for (boolean skips : new boolean[] {false, true}) {
            Heard heard = played(slot, count, loading, waits, skips);
            String how = "the %d. of %d, loading %d, waiting %d%s".formatted(slot + 1, count, loading, waits, skips ? ", skipped" : "");
            h.assertTrue(heard.wrong.isEmpty(), how + ": the music went wrong: " + heard.wrong + " " + heard.where);
            int most = 1 + (skips ? 1 : 0) + (loading + 40) / 112 + (waits + 30) / 112;
            h.assertTrue(heard.crossed <= most && heard.struck == 2, how + ": it crossed over " + heard.where);
            if (count == 4 && loading <= 40 && waits <= 30 && !skips) h.assertTrue(heard.crossed == 0, how + ": it should play straight through but for its two great beats: " + heard.where);
        }
        System.out.println("PLUNGE_SCORE four, the first of them: " + played(0, 4, 20, 25, false).where + "; the last of ten: " + played(9, 10, 60, 5, false).where);
        h.succeed();
    }

    @GameTest(template = "rewind_empty") public static void itsRecordingIsThere(GameTestHelper h) {
        try (var sounds = PlungeScore.class.getResourceAsStream("/assets/heroesevolved/sounds.json"); var ogg = PlungeScore.class.getResourceAsStream("/assets/heroesevolved/sounds/music/all_the_way_down.ogg")) {
            h.assertTrue(ogg != null && ogg.readNBytes(4)[0] == 'O', "No recording of it");
            h.assertTrue(sounds != null && new String(sounds.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).contains("heroesevolved:music/all_the_way_down"), "sounds.json doesn't know it");
        } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
        h.succeed();
    }
}
