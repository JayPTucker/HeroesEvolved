package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.newworld.FeltGeometry;
import com.jayptucker.heroesevolved.newworld.FeltScore;
import com.jayptucker.heroesevolved.sounds.FilmMarks;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.jayptucker.heroesevolved.reborn.TowerGeometry.*;


/** The music of the run out of town ({@link LeavingScore}), of the two hands on the tracker ({@link BeamScore}), of the First feeling it ({@link FeltScore}), of Lily taken from the ship ({@link ColdScore}), of Noonday's locked hall ({@link HallScore}) and of its iron door ({@link DoorScore}) is on their films' clocks: every beat is where the recording has it, however fast the server runs. */
@GameTestHolder(HeroesEvolved.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DoorScoreGameTests {
    /** Each is (what, its tick in the film, its second in the music). Passes the test if they are all the same. */
    public static void same(GameTestHelper h, Object... beats) {
        for (int i = 0; i < beats.length; i += 3) {
            double film = ((Number) beats[i + 1]).doubleValue() / 20, music = ((Number) beats[i + 2]).doubleValue();
            h.assertTrue(Math.abs(film - music) < .06, beats[i] + " is at %.2f s in the film and %.2f in the music".formatted(film, music));
        }
        h.succeed();
    }

    @GameTest(template = "rewind_empty") public static void theRunOutOfTownIsWhereItsMusicHasIt(GameTestHelper h) {
        int[] from = LeavingGeometry.FROM;
        int look = from[LeavingGeometry.LOOK], stops = look + LeavingGeometry.RUNS_ON;
        same(h, "the street", from[LeavingGeometry.STREET], LeavingScore.STREET, "the last lamp", from[LeavingGeometry.LAMP], LeavingScore.LAMP, "the look back", look, LeavingScore.LOOK, "they stop", stops, LeavingScore.STOPS,
                "turned round", stops + LeavingGeometry.TURNS, LeavingScore.TURNS_ROUND, "she goes home", look + LeavingGeometry.SHE_TURNS, LeavingScore.SHE_GOES, "the wheat", from[LeavingGeometry.WHEAT], LeavingScore.WHEAT,
                "the end of it", LeavingGeometry.END, LeavingScore.FILM_ENDS);
    }

    @GameTest(template = "rewind_empty") public static void theTwoHandsAreWhereTheirMusicHasThem(GameTestHelper h) {
        same(h, "they reach", BeamGeometry.REACH, BeamScore.REACH, "they meet", BeamGeometry.MEET, BeamScore.MEET, "the colours", BeamGeometry.RUNS, BeamScore.RUNS, "they can't let go", BeamGeometry.HELD, BeamScore.HELD,
                "blue", BeamGeometry.BLUE, BeamScore.BLUE, "it goes off", BeamGeometry.OFF, BeamScore.OFF, "over the roofs", BeamGeometry.OUTSIDE, BeamScore.OUTSIDE, "spent", BeamGeometry.SPENT, BeamScore.SPENT,
                "the clock", BeamGeometry.CLOCK, BeamScore.CLOCK, "the floor", BeamGeometry.FLOOR, BeamScore.FLOOR, "they look at him", BeamGeometry.LOOKS, BeamScore.LOOKS, "the end of it", BeamGeometry.END, BeamScore.FILM_ENDS);
    }

    @GameTest(template = "rewind_empty") public static void theFirstFeelsItWhereItsMusicHasIt(GameTestHelper h) {
        same(h, "every head", FeltGeometry.FEELS, FeltScore.FEELS, "beside the First", FeltGeometry.SHOT_B, FeltScore.BESIDE, "too late", FeltGeometry.SAYS, FeltScore.SAYS, "it looks up", FeltGeometry.LOOKS, FeltScore.LOOKS,
                "one of them knows", FeltGeometry.KNOWS, FeltScore.KNOWS, "black", FeltGeometry.CUT, FeltScore.CUT, "the end of it", FeltGeometry.END, FeltScore.FILM_ENDS);
    }

    @GameTest(template = "rewind_empty") public static void lilyTakenFromTheShipIsWhereItsMusicHasIt(GameTestHelper h) {
        same(h, "the faces", ShipGeometry.FACES, ColdScore.FACES, "she sees them", ShipGeometry.SEES, ColdScore.SEES, "her hand", ShipGeometry.HAND, ColdScore.HAND, "the names", ShipGeometry.NAMES, ColdScore.NAMES,
                "the Navigator's hand", ShipGeometry.LIFTS_HAND, ColdScore.LIFTS_HAND, "that one", ShipGeometry.WORDS, ColdScore.WORDS, "the glass", ShipGeometry.OPENS_GLASS, ColdScore.OPENS_GLASS,
                "in its arms", ShipGeometry.TAKES, ColdScore.TAKES, "half a name", ShipGeometry.CALLS, ColdScore.CALLS, "it folds", ShipGeometry.FOLDS, ColdScore.FOLDS, "gone", ShipGeometry.GONE, ColdScore.GONE,
                "the lamp stops", ShipGeometry.LAMP_STOPS, ColdScore.LAMP_STOPS, "the wheel", ShipGeometry.LETS_GO, ColdScore.LETS_GO, "turned round", ShipGeometry.TURNED, ColdScore.TURNED, "the end of it", ShipGeometry.END, ColdScore.FILM_ENDS);
    }

    @GameTest(template = "rewind_empty") public static void theLockedHallIsWhereItsMusicHasIt(GameTestHelper h) {
        same(h, "the open case", CASE_AT, HallScore.CASE, "the sun on the table", SUN_AT, HallScore.SUN, "up the light", UP_AT, HallScore.UP, "there she is", HER_AT, HallScore.HER, "the First", FIRST_AT, HallScore.FIRST,
                "read it", TowerGeometry.READ, HallScore.READ, "it burns your kind", BURNS, HallScore.BURNS, "noon", NOON, HallScore.NOON, "it folds away", LEAVES, HallScore.LEAVES, "the first lamp", DARK, HallScore.DARK,
                "the last lamp", OUT_BY, HallScore.OUT, "the end of it", HALL_END, HallScore.FILM_ENDS);
    }

    @GameTest(template = "rewind_empty") public static void theRunAndTheIronDoorAreWhereTheirMusicHasThem(GameTestHelper h) {
        same(h, "they see her", SEES, DoorScore.SEES, "they go in", GOES, DoorScore.GOES, "hands on the glass", HANDS, DoorScore.HANDS, "it clears", CLEARS, DoorScore.CLEARS, "it is open", OPENS, DoorScore.OPENS,
                "she is caught", CAUGHT, DoorScore.CAUGHT, "the needles", NEEDLES, DoorScore.NEEDLES, "we have to go", HURRY, DoorScore.HURRY, "they run", RUNS, DoorScore.RUNS, "no button", NO_BUTTON, DoorScore.NO_BUTTON,
                "the dials", DIALS, DoorScore.DIALS, "back in", BACK_IN, DoorScore.BACK_IN, "she hits it", SLAMS, DoorScore.SLAMS, "time stops", SLOW, DoorScore.SLOW, "nearly there", NEARS, DoorScore.NEARS,
                "she shakes her head", SHAKES, DoorScore.SHAKES, "it is shut", SHUT, DoorScore.SHUT, "the sun gathers", GATHERS, DoorScore.GATHERS, "it hits the iron", BLASTS, DoorScore.BLASTS, "it fades", FADES, DoorScore.FADES);
    }

    @GameTest(template = "rewind_empty") public static void herGoodbyeAndTheBlastAreWhereTheirMusicHasThem(GameTestHelper h) {
        same(h, "the window", WINDOW_AT, DoorScore.WINDOW, "what she says first", SAYS_1, DoorScore.SAYS, "and then", SAYS_2, DoorScore.SAYS_2, "and last", SAYS_3, DoorScore.SAYS_3, "for her dad", TELLS, DoorScore.TELLS,
                "dragged off", DRAGGED, DoorScore.DRAGGED, "the curtains are one", JOINED, DoorScore.JOINED, "it goes blue", BLUE, DoorScore.BLUE, "it fills the room", FILLS, DoorScore.FILLS, "her shadow", SHADOW, DoorScore.SHADOW,
                "white", WHITE, DoorScore.WHITE, "it hits the door", STRIKES_IT, DoorScore.STRIKES, "the tower", QUAKES, DoorScore.QUAKES, "the yard", YARD, DoorScore.YARD, "it leaks", LEAKS, DoorScore.LEAKS,
                "nearly on them", NEARLY, DoorScore.NEARLY, "it is spent", SPENT, DoorScore.SPENT);
    }

    @GameTest(template = "rewind_empty") public static void theChaptersNameAndTheSkyAreWhereTheirMusicHasThem(GameTestHelper h) {
        same(h, "the scarf", HOLDS_IT, DoorScore.SCARF, "Lily", LAST_WORDS, DoorScore.LILY, "up the wall", RISES, DoorScore.RISES, "the title", LETTERS, DoorScore.TITLE, "the first crack", CRACKS, DoorScore.CRACKS,
                "a worse one", WORSE, DoorScore.WORSE, "it tears", TEARS, DoorScore.TEARS, "somebody", SOMEONE, DoorScore.SOMEONE, "gone behind the hills", LOST, DoorScore.LOST, "the end of it", DOOR_END, DoorScore.FILM_ENDS);
    }

    /** On time or a little slow, and from the console's late start too, they are never far out on a beat, and cross over no more than now and then. */
    @GameTest(template = "rewind_empty") public static void theHallsMusicAndTheIronDoorsKeepToTheirFilms(GameTestHelper h) {
        keeps(h, LeavingScore.MARKS, 0, LeavingGeometry.END, 3);
        keeps(h, BeamScore.MARKS, 0, BeamGeometry.END, 3);
        keeps(h, FeltScore.MARKS, 0, FeltGeometry.END, 3);
        keeps(h, ColdScore.MARKS, 0, ShipGeometry.END, 3);
        keeps(h, HallScore.MARKS, 0, HALL_END, 3);
        keeps(h, DoorScore.MARKS, 0, DOOR_END, 11);
        keeps(h, DoorScore.MARKS, TOGETHER, DOOR_END, 11);
        h.succeed();
    }
    public static void keeps(GameTestHelper h, FilmMarks marks, int from, int end, int often) {
        for (double pace : new double[] {1, .99, .97, 1.01}) {
            double heard = from / 20D;
            int crossed = 0, since = 0;
            for (double t = from; t < end; t += pace) {
                double wanted = (int) t / 20D;
                var step = marks.step(wanted, heard, ++since);
                h.assertTrue(step != FilmMarks.Step.STRIKE, "It came in hard at " + wanted);
                if (step == FilmMarks.Step.CROSS) { crossed++; since = 0; heard = wanted; }
                for (double beat : marks.beats()) if (Math.abs(wanted - beat) < .03) h.assertTrue(Math.abs(heard - wanted) < .38, "At a pace of %.2f it is %.2f s out at %.2f".formatted(pace, heard - wanted, beat));
                heard += .05;
            }
            h.assertTrue(pace == 1 ? crossed == 0 : crossed <= often, "At a pace of " + pace + " it crossed over " + crossed + " times");
        }
    }

    /** The recordings are there, and are called what the game plays. */
    @GameTest(template = "rewind_empty") public static void theHallsRecordingAndTheIronDoorsAreThere(GameTestHelper h) {
        there(h, "one_look_back", "both_hands", "one_of_them_knows", "half_of_a_name", "counting_for_years", "her_side_of_the_door");
        h.succeed();
    }
    public static void there(GameTestHelper h, String... names) {
        for (String name : names) try (var sounds = DoorScore.class.getResourceAsStream("/assets/heroesevolved/sounds.json"); var ogg = DoorScore.class.getResourceAsStream("/assets/heroesevolved/sounds/music/" + name + ".ogg")) {
            h.assertTrue(ogg != null && ogg.readNBytes(4)[0] == 'O', "No recording of " + name);
            h.assertTrue(sounds != null && new String(sounds.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).contains("heroesevolved:music/" + name), "sounds.json doesn't know " + name);
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
