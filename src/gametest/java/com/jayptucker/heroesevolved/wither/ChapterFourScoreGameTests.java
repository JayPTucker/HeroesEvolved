package com.jayptucker.heroesevolved.wither;

import com.jayptucker.heroesevolved.reborn.DoorScoreGameTests;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The music of Chapter Four's title ({@link ChapterFourScore}): its film's beats are where the recording has them, it keeps to the film, and it is there. */
@GameTestHolder("heroesevolved") @PrefixGameTestTemplate(false)
public final class ChapterFourScoreGameTests {
    @GameTest(template = "rewind_empty") public static void theChaptersTitleIsWhereItsMusicHasIt(GameTestHelper h) {
        DoorScoreGameTests.keeps(h, ChapterFourScore.MARKS, 0, ChapterFourGeometry.END, 3);
        DoorScoreGameTests.there(h, "under_the_crown");
        h.assertTrue(ChapterFourScore.ITS_OWN / 20D > ChapterFourScore.CARD + 4 && ChapterFourScore.ITS_OWN / 20D + 1 < ChapterFourScore.END - 2, "The Wither's own score comes in as this rings out");
        DoorScoreGameTests.same(h, "on her", ChapterFourGeometry.HER, ChapterFourScore.ON_HER, "it tears", ChapterFourGeometry.ARRIVES, ChapterFourScore.TEARS, "it lands", ChapterFourGeometry.LANDS, ChapterFourScore.LANDS,
                "the card", ChapterFourGeometry.LANDS + 14, ChapterFourScore.CARD, "the end of it", ChapterFourGeometry.END, ChapterFourScore.FILM_ENDS);
    }
}
