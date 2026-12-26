package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.guynorman.GuyMotion;
import com.jayptucker.heroesevolved.sounds.FilmMarks;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The music of the third mast's two films ({@link KiteScore}) is on their clocks: their beats are where the recordings have them, however fast the server runs. */
@GameTestHolder("heroesevolved") @PrefixGameTestTemplate(false)
public final class KiteScoreGameTests {
    /** If one of these moves, the first film's piece must be played again (tools/music/come_down_love.py). */
    @GameTest(template = "rewind_empty") public static void heComesForTheLightWhereTheMusicHasIt(GameTestHelper h) {
        Map<String, double[]> beats = new LinkedHashMap<>();
        int[] tugs = KiteGeometry.Comes.TUGS;
        h.assertTrue(tugs.length == KiteScore.Comes.TUGS.length, "It is plucked at " + tugs.length + " times, and " + KiteScore.Comes.TUGS.length + " in the music");
        for (int i = 0; i < tugs.length; i++) beats.put("tug " + (i + 1), new double[] {tugs[i], KiteScore.Comes.TUGS[i]});
        beats.put("the light is up", new double[] {KiteGeometry.Comes.UP, KiteScore.Comes.UP});
        beats.put("a hand has it", new double[] {KiteGeometry.Comes.HAND, KiteScore.Comes.HAND});
        beats.put("he winds", new double[] {KiteGeometry.Comes.WINDS, KiteScore.Comes.WINDS});
        beats.put("one pull", new double[] {GuyMotion.PULL, KiteScore.Comes.PULL});
        beats.put("from the other end of it", new double[] {KiteGeometry.Comes.FROM, KiteScore.Comes.FROM});
        beats.put("his palm", new double[] {KiteGeometry.Comes.ENDS, KiteScore.Comes.PALM});
        beats.put("he sees them", new double[] {KiteGeometry.Comes.SEES, KiteScore.Comes.SEES});
        beats.put("It comes down again", new double[] {KiteGeometry.Comes.DOWN.at(), KiteScore.Comes.DOWN});
        beats.put("it comes down", new double[] {KiteGeometry.Comes.FALLS, KiteScore.Comes.FALLS});
        beats.put("the end of it", new double[] {KiteGeometry.Comes.END, KiteScore.Comes.FILM_ENDS});
        same(h, beats);
    }

    /** The same for the second (tools/music/over_there.py). */
    @GameTest(template = "rewind_empty") public static void heGoesAfterTheLightWhereTheMusicHasIt(GameTestHelper h) {
        Map<String, double[]> beats = new LinkedHashMap<>();
        beats.put("it stands over the mast", new double[] {KiteGeometry.Goes.SKY, KiteScore.Goes.SKY});
        beats.put("it bends", new double[] {KiteGeometry.Goes.LEANS, KiteScore.Goes.LEANS});
        beats.put("his face", new double[] {KiteGeometry.Goes.FACE, KiteScore.Goes.FACE});
        beats.put("You're over there", new double[] {KiteGeometry.Goes.OVER_THERE.at(), KiteScore.Goes.OVER_THERE});
        beats.put("he goes", new double[] {KiteGeometry.Goes.WALKS, KiteScore.Goes.WALKS});
        beats.put("where it goes to", new double[] {KiteGeometry.Goes.FAR, KiteScore.Goes.FAR});
        beats.put("Noonday", new double[] {KiteGeometry.Goes.NOONDAY.at(), KiteScore.Goes.NOONDAY});
        beats.put("it is dark", new double[] {KiteGeometry.Goes.BLACK, KiteScore.Goes.BLACK});
        beats.put("the end of it", new double[] {KiteGeometry.Goes.END, KiteScore.Goes.FILM_ENDS});
        same(h, beats);
    }
    private static void same(GameTestHelper h, Map<String, double[]> beats) {
        beats.forEach((what, at) -> h.assertTrue(Math.abs(at[0] / 20 - at[1]) < .06, what + " is at %.2f s in the film and %.2f in the music".formatted(at[0] / 20, at[1])));
        h.succeed();
    }

    /** On time or a little slow, neither is ever far out on a beat, comes in hard, or crosses over more than now and then. */
    @GameTest(template = "rewind_empty") public static void theThirdMastsMusicKeepsToItsFilms(GameTestHelper h) {
        keeps(h, KiteScore.Comes.MARKS, KiteGeometry.end(false), KiteScore.Comes.UP, KiteScore.Comes.FROM, KiteScore.Comes.PALM, KiteScore.Comes.FALLS);
        keeps(h, KiteScore.Goes.MARKS, KiteGeometry.end(true), KiteScore.Goes.SKY, KiteScore.Goes.WALK, KiteScore.Goes.FAR, KiteScore.Goes.NOONDAY);
        h.succeed();
    }
    private static void keeps(GameTestHelper h, FilmMarks marks, int end, double... on) {
        for (double pace : new double[] {1, .99, .97, 1.01}) {
            double heard = 0;
            int crossed = 0, since = 0;
            for (double t = 0; t < end; t += pace) {
                double wanted = (int) t / 20D;
                var step = marks.step(wanted, heard, ++since);
                h.assertTrue(step != FilmMarks.Step.STRIKE, "It came in hard at " + wanted);
                if (step == FilmMarks.Step.CROSS) { crossed++; since = 0; heard = wanted; }
                for (double beat : on) if (Math.abs(wanted - beat) < .03) h.assertTrue(Math.abs(heard - wanted) < .38, "At a pace of %.2f it is %.2f s out at %.2f".formatted(pace, heard - wanted, beat));
                heard += .05;
            }
            h.assertTrue(pace == 1 ? crossed == 0 : crossed <= 4, "At a pace of " + pace + " it crossed over " + crossed + " times");
        }
    }

    /** The recordings are there, and are called what the game plays. */
    @GameTest(template = "rewind_empty") public static void theThirdMastsRecordingsAreThere(GameTestHelper h) {
        try (var sounds = KiteScore.class.getResourceAsStream("/assets/heroesevolved/sounds.json")) {
            String known = sounds == null ? "" : new String(sounds.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            for (String name : new String[] {"come_down_love", "over_there"}) try (var ogg = KiteScore.class.getResourceAsStream("/assets/heroesevolved/sounds/music/" + name + ".ogg")) {
                h.assertTrue(ogg != null && ogg.readNBytes(4)[0] == 'O', "No recording of " + name);
                h.assertTrue(known.contains("heroesevolved:music/" + name), "sounds.json doesn't know " + name);
            }
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        h.succeed();
    }
}
