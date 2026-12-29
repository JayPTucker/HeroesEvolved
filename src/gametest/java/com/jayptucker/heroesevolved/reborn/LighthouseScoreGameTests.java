package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.keeper.KeeperMotion;
import com.jayptucker.heroesevolved.reborn.LighthouseScore.Counted;
import com.jayptucker.heroesevolved.reborn.LighthouseScore.Dawn;
import com.jayptucker.heroesevolved.sounds.FilmMarks;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleUnaryOperator;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The music of the lighthouse's two films ({@link LighthouseScore}) is on their clocks: their beats are where the recordings have them, however fast the server runs. */
@GameTestHolder("heroesevolved") @PrefixGameTestTemplate(false)
public final class LighthouseScoreGameTests {
    /** If one of these moves, the keeper's piece must be played again (tools/music/all_of_it.py). */
    @GameTest(template = "rewind_empty") public static void theKeepersBeatsAreWhereTheMusicHasThem(GameTestHelper h) {
        Map<String, double[]> beats = new LinkedHashMap<>();
        beats.put("he sits down", new double[] {KeeperMotion.SITS, Dawn.SITS});
        beats.put("his eye opens", new double[] {KeeperMotion.LOOKS, Dawn.LOOKS});
        beats.put("he goes", new double[] {KeeperMotion.GOES, Dawn.GOES});
        beats.put("the end of it", new double[] {KeeperMotion.ENDS, Dawn.FILM_ENDS});
        same(h, beats);
    }

    /** The same for the nine (tools/music/nine_and_one.py): every page that goes aside has a note of its own. */
    @GameTest(template = "rewind_empty") public static void theNinesPagesAreWhereTheMusicHasThem(GameTestHelper h) {
        Map<String, double[]> beats = new LinkedHashMap<>();
        List<CountedGeometry.Page> pages = CountedGeometry.PAGES;
        h.assertTrue(pages.size() == Counted.OFF.length, "There are " + pages.size() + " pages, and " + Counted.OFF.length + " notes in her tune");
        for (int i = 0, tick = 0; i < pages.size(); i++) {
            beats.put("page " + (i + 1) + " goes aside", new double[] {pages.get(i).off(), Counted.OFF[i]});
            if (pages.get(i).tick() >= 0) beats.put("page " + (i + 1) + " is ticked", new double[] {pages.get(i).tick(), Counted.TICKS[tick++]});
        }
        beats.put("the first page goes down", new double[] {CountedGeometry.LOWERS, Counted.LOWERS});
        beats.put("Where is she?", new double[] {CountedGeometry.WHERE.at(), Counted.WHERE});
        beats.put("nobody answers", new double[] {CountedGeometry.NOBODY, Counted.NOBODY});
        beats.put("her again", new double[] {CountedGeometry.STILL, Counted.STILL});
        beats.put("she goes home", new double[] {CountedGeometry.GOES, Counted.GOES});
        beats.put("the tenth page", new double[] {CountedGeometry.TENTH, Counted.TENTH});
        beats.put("the last page", new double[] {CountedGeometry.LAST, Counted.LAST});
        beats.put("He's missing, though", new double[] {CountedGeometry.THOUGH.at(), Counted.THOUGH});
        beats.put("back on the wall", new double[] {CountedGeometry.PINNED, Counted.PINNED});
        beats.put("it is dark", new double[] {CountedGeometry.BLACK, Counted.BLACK});
        beats.put("the end of it", new double[] {CountedGeometry.END, Counted.FILM_ENDS});
        same(h, beats);
    }
    /** And for the red lamp's (tools/music/nine_fifteen.py): there is nothing under her wave, and the last note is his arm at clear. */
    @GameTest(template = "rewind_empty") public static void theRedLampsBeatsAreWhereTheMusicHasThem(GameTestHelper h) {
        Map<String, double[]> beats = new LinkedHashMap<>();
        beats.put("it arrives", new double[] {NineFifteenGeometry.BOOM, NineFifteenScore.BOOM});
        beats.put("his face", new double[] {NineFifteenGeometry.FACE, NineFifteenScore.FACE});
        beats.put("feet in the dust", new double[] {NineFifteenGeometry.DUST, NineFifteenScore.DUST});
        beats.put("her hand", new double[] {NineFifteenGeometry.HER, NineFifteenScore.HER});
        beats.put("her hand comes down", new double[] {NineFifteenGeometry.DOWN, NineFifteenScore.DOWN});
        beats.put("she gets to him", new double[] {NineFifteenGeometry.REACHES, NineFifteenScore.REACHES});
        beats.put("the bricks", new double[] {NineFifteenGeometry.BRICKS, NineFifteenScore.BRICKS});
        beats.put("the arm is at clear", new double[] {NineFifteenGeometry.DROPS + 5, NineFifteenScore.CLEAR});
        beats.put("the end of it", new double[] {NineFifteenGeometry.ENDS, NineFifteenScore.FILM_ENDS});
        h.assertTrue(Math.abs(NineFifteenGeometry.drops(NineFifteenGeometry.DROPS + 5) - NineFifteenGeometry.CLEAR) < .01, "The arm isn't at clear on the last note");
        same(h, beats);
    }
    private static void same(GameTestHelper h, Map<String, double[]> beats) {
        beats.forEach((what, at) -> h.assertTrue(Math.abs(at[0] / 20 - at[1]) < .11, what + " is at %.2f s in the film and %.2f in the music".formatted(at[0] / 20, at[1])));
        h.succeed();
    }

    /** On time or a little slow, neither is ever far out on a beat, comes in hard, or crosses over more than now and then; and without the tenth page the second crosses over once, there. */
    @GameTest(template = "rewind_empty") public static void theLighthousesMusicKeepsToItsFilms(GameTestHelper h) {
        keeps(h, Dawn.MARKS, KeeperMotion.ENDS, t -> t, 0, Dawn.SEES, Dawn.LENS);
        keeps(h, Counted.MARKS, CountedGeometry.end(true), t -> CountedGeometry.shows((float) t, true), 0, Counted.OFF[0], Counted.OFF[8], Counted.OFF[9], Counted.PINNED);
        keeps(h, Counted.MARKS, CountedGeometry.end(false), t -> CountedGeometry.shows((float) t, false), 1, Counted.OFF[0], Counted.OFF[8], Counted.OFF[10], Counted.PINNED);
        for (double pace : new double[] {1, .99, .97, 1.01}) {                 // (this one has a blow in it, and may come in hard on that)
            double heard = 0;
            int since = 0;
            for (double t = 0; t < NineFifteenGeometry.ENDS; t += pace, heard += .05) {
                double wanted = (int) t / 20.0;
                if (NineFifteenScore.MARKS.step(wanted, heard, ++since) != FilmMarks.Step.ON) { heard = wanted; since = 0; }
                for (double beat : new double[] {NineFifteenScore.BOOM, NineFifteenScore.DOWN, NineFifteenScore.CLEAR}) if (Math.abs(wanted - beat) < .03) h.assertTrue(Math.abs(heard - wanted) < .38, "At a pace of %.2f it is %.2f s out at %.2f".formatted(pace, heard - wanted, beat));
            }
        }
        h.succeed();
    }
    private static void keeps(GameTestHelper h, FilmMarks marks, int end, DoubleUnaryOperator shows, int jumps, double... on) {
        for (double pace : new double[] {1, .99, .97, 1.01}) {
            double heard = 0;
            int crossed = 0, since = 0;
            for (double t = 0; t < end; t += pace) {
                double wanted = shows.applyAsDouble((int) t) / 20;
                var step = marks.step(wanted, heard, ++since);
                h.assertTrue(step != FilmMarks.Step.STRIKE, "It came in hard at " + wanted);
                if (step == FilmMarks.Step.CROSS) { crossed++; since = 0; heard = wanted; }
                for (double beat : on) if (Math.abs(wanted - beat) < .03) h.assertTrue(Math.abs(heard - wanted) < .38, "At a pace of %.2f it is %.2f s out at %.2f".formatted(pace, heard - wanted, beat));
                heard += .05;
            }
            h.assertTrue(pace == 1 ? crossed == jumps : crossed <= jumps + 7, "At a pace of " + pace + " it crossed over " + crossed + " times");
        }
    }

    /** The recordings are there, and are called what the game plays. */
    @GameTest(template = "rewind_empty") public static void theLighthousesRecordingsAreThere(GameTestHelper h) {
        try (var sounds = LighthouseScore.class.getResourceAsStream("/assets/heroesevolved/sounds.json")) {
            String known = sounds == null ? "" : new String(sounds.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            for (String name : new String[] {"all_of_it", "nine_and_one", "nine_fifteen"}) try (var ogg = LighthouseScore.class.getResourceAsStream("/assets/heroesevolved/sounds/music/" + name + ".ogg")) {
                h.assertTrue(ogg != null && ogg.readNBytes(4)[0] == 'O', "No recording of " + name);
                h.assertTrue(known.contains("heroesevolved:music/" + name), "sounds.json doesn't know " + name);
            }
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        h.succeed();
    }
}
