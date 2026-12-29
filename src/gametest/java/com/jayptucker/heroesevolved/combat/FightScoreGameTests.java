package com.jayptucker.heroesevolved.combat;

import com.jayptucker.heroesevolved.guynorman.GuyGeometry;
import com.jayptucker.heroesevolved.guynorman.GuyScore;
import com.jayptucker.heroesevolved.keeper.KeeperAct;
import com.jayptucker.heroesevolved.keeper.KeeperGeometry;
import com.jayptucker.heroesevolved.keeper.KeeperScore;
import com.jayptucker.heroesevolved.signal.SignalAct;
import com.jayptucker.heroesevolved.signal.SignalGeometry;
import com.jayptucker.heroesevolved.signal.SignalScore;
import com.jayptucker.heroesevolved.sounds.FightScore;
import com.jayptucker.heroesevolved.sounds.FilmMarks;
import com.jayptucker.heroesevolved.turning.DirectorEntity;
import com.jayptucker.heroesevolved.turning.DirectorScore;
import com.jayptucker.heroesevolved.turning.NoonGeometry;
import com.jayptucker.heroesevolved.turning.NoonMoves;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The music of Volume Two's bosses keeps to their fights ({@link FightScore}): every part comes in on its blow, goes round for as long as the fight takes, and nothing of it is ever silent. */
@GameTestHolder("heroesevolved") @PrefixGameTestTemplate(false)
public final class FightScoreGameTests {
    private static final Map<String, FightScore> ALL = Map.of("everything_twice", GuyScore.SCORE, "one_slice_at_a_time", KeeperScore.SCORE, "two_hundred_and_eleven", DirectorScore.SCORE, "and_a_second", SignalScore.SCORE);

    /** A fight as slow as one likes, heard as {@code client/sound/FilmScore} plays it: the parts change on a bar, a round is crossed over once in its own length, and only where the same bars are on both sides. */
    @GameTest(template = "rewind_empty") public static void everyPartGoesRoundUntilTheNextBegins(GameTestHelper h) {
        ALL.forEach((name, score) -> {
            FilmMarks marks = score.marks();
            FightScore.Follower place = new FightScore.Follower(score);
            int parts = score.parts().length, minutes = 5 * 60 * 20, since = 0, strikes = 0, crossed = 0;
            double heard = Double.NaN;
            for (int tick = 0; tick < minutes * parts; tick++) {
                int part = tick / minutes + 1;
                double wanted = place.at(part, heard);
                h.assertTrue(!Double.isNaN(wanted), name + " is silent in part " + part);
                since++;
                if (Double.isNaN(heard)) { h.assertTrue(wanted == 0, name + " begins at " + wanted); heard = wanted; strikes++; }
                else switch (marks.step(wanted, heard, since)) {
                    case ON -> {}
                    case STRIKE -> {
                        h.assertTrue(wanted == score.parts()[part - 1].begins(), name + " comes in hard at " + wanted);
                        h.assertTrue(tick % minutes <= score.change() * 20 + 1, name + " takes " + tick % minutes + " ticks to come to part " + part);
                        double beats = heard / score.change() + 1e-6, off = beats - Math.floor(beats);
                        h.assertTrue(off * score.change() < .06, name + " changes in the middle of a bar");
                        heard = wanted;
                        since = 0;
                        strikes++;
                    }
                    case CROSS -> {
                        FightScore.Stretch on = score.parts()[part - 1];
                        h.assertTrue(Math.abs(heard - on.last()) < .1 && Math.abs(wanted - on.first()) < .1, name + " crosses from " + heard + " to " + wanted);
                        heard = wanted;
                        since = 0;
                        crossed++;
                    }
                }
                heard += .05;
            }
            h.assertTrue(strikes == parts, name + " came in hard " + strikes + " times");
            int rounds = 0;
            for (FightScore.Stretch s : score.parts()) rounds += (int) ((300 - (s.last() - s.begins())) / (s.last() - s.first())) + 1;
            h.assertTrue(Math.abs(crossed - rounds) <= parts, name + " went round " + crossed + " times, not " + rounds);
            // And he goes down at once.
            double wanted = place.at(FightScore.DOWN, heard);
            h.assertTrue(wanted == score.down() && marks.step(wanted, heard, since) == FilmMarks.Step.STRIKE, name + " doesn't end on its last blow");
            h.assertTrue(place.at(FightScore.DOWN, wanted + 3) == wanted + 3, name + " doesn't ring out");
        });
        h.succeed();
    }

    /** Whoever comes late, or was watching a film, hears the part he is in from its beginning; and whoever comes to him when he is down hears nothing. */
    @GameTest(template = "rewind_empty") public static void lateIsHeardFromTheTopOfThePart(GameTestHelper h) {
        ALL.forEach((name, score) -> {
            FightScore.Follower place = new FightScore.Follower(score);
            h.assertTrue(place.at(3, Double.NaN) == score.parts()[2].begins(), name + ": part 3 doesn't begin at its own beginning");
            h.assertTrue(Double.isNaN(place.at(FightScore.NONE, 200)) && place.part() == FightScore.NONE, name + " plays with nobody to fight");
            h.assertTrue(place.at(2, Double.NaN) == score.parts()[1].begins(), name + ": part 2 doesn't begin again");
            place.silent();
            h.assertTrue(Double.isNaN(place.at(FightScore.DOWN, Double.NaN)), name + " ends without having begun");
        });
        h.succeed();
    }

    /** The bars are the fights' own: the arm's swing, a quarter of the lamp's round, and a clock's round but for one step. His second part begins as he takes hold of the lens, and nothing before his lamp is lit. */
    @GameTest(template = "rewind_empty") public static void theBarsAreTheFights(GameTestHelper h) {
        h.assertTrue(KeeperScore.BAR * 4 == KeeperGeometry.TURN, "Four bars aren't once round for the lamp");
        h.assertTrue(GuyScore.SCORE.parts().length == GuyGeometry.SIZES.length, "He has " + GuyGeometry.SIZES.length + " parts");
        h.assertTrue(KeeperScore.part(KeeperAct.WALK, 1, false) == FightScore.NONE && KeeperScore.part(KeeperAct.WALK, 1, true) == 1, "It doesn't wait for his lamp");
        h.assertTrue(KeeperScore.part(KeeperAct.TAKES, 1, true) == 2 && KeeperScore.part(KeeperAct.SNUFF, 3, false) == 3, "His parts aren't the music's");
        h.assertTrue(KeeperScore.part(KeeperAct.DOWN, 3, false) == FightScore.DOWN, "He isn't down");
        h.assertTrue(DirectorScore.SCORE.parts().length == NoonGeometry.LIT.length, "The Director has " + NoonGeometry.LIT.length + " phases");
        h.assertTrue(NoonMoves.Move.NOON.windup == 2 * 12 * DirectorScore.STEP, "Noon isn't twice round the clock");
        h.assertTrue(DirectorScore.part(DirectorEntity.STANDING, 1) == 1 && DirectorScore.part(DirectorEntity.CALLING, 2) == 2 && DirectorScore.part(DirectorEntity.KNEELING, 3) == FightScore.DOWN, "The Director's phases aren't the music's");
        h.assertTrue(SignalScore.BAR == 2 * SignalGeometry.TAP_ENDS, "A bar isn't two blows of the Signalman's hammer");
        h.assertTrue(SignalScore.part(SignalAct.WALK, 1) == 1 && SignalScore.part(SignalAct.TAKES, 1) == 2 && SignalScore.part(SignalAct.CRACKS, 2) == 3 && SignalScore.part(SignalAct.KNEELS, 3) == SignalScore.SCORE.parts().length
                && SignalScore.part(SignalAct.LETS_GO, 3) == FightScore.DOWN, "The Signalman's parts aren't the music's");
        h.succeed();
    }

    /** The recordings are there, are called what the game plays, and are as long as the numbers say. */
    @GameTest(template = "rewind_empty") public static void everyFightsRecordingsAreThere(GameTestHelper h) {
        try (var sounds = FightScore.class.getResourceAsStream("/assets/heroesevolved/sounds.json")) {
            String known = sounds == null ? "" : new String(sounds.readAllBytes(), StandardCharsets.UTF_8);
            for (var piece : ALL.entrySet()) try (var ogg = FightScore.class.getResourceAsStream("/assets/heroesevolved/sounds/music/" + piece.getKey() + ".ogg")) {
                h.assertTrue(ogg != null, "No recording of " + piece.getKey());
                h.assertTrue(known.contains("heroesevolved:music/" + piece.getKey()), "sounds.json doesn't know " + piece.getKey());
                double seconds = seconds(ogg.readAllBytes());
                h.assertTrue(Math.abs(seconds - piece.getValue().end()) < .1, piece.getKey() + " is " + seconds + " s long, not " + piece.getValue().end());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        h.succeed();
    }
    /** How long an Ogg Vorbis file is: its last page says how many samples there have been, its first how many there are to a second. */
    private static double seconds(byte[] file) {
        ByteBuffer all = ByteBuffer.wrap(file).order(ByteOrder.LITTLE_ENDIAN);
        int last = file.length - 27;
        while (last > 0 && !(file[last] == 'O' && file[last + 1] == 'g' && file[last + 2] == 'g' && file[last + 3] == 'S')) last--;
        return all.getLong(last + 6) / (double) all.getInt(28 + 12);
    }
}
