package com.jayptucker.heroesevolved.cutscene;

import com.jayptucker.heroesevolved.cutscene.ChapterTitles.Chapter;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.story.sylar.FrozenCityGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/** What the first volume's chapter titles share (ChapterTitles): each chapter's own tests are beside its scene. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class ChapterTitlesGameTests {
    /** A title waits, all black, until everyone's world has loaded round them: a loading screen covered it on a real trip. */
    @GameTest(template = "rewind_empty", batch = "chapter_titles", timeoutTicks = 100)
    public static void itsClockStartsOnceEveryoneHasLoaded(GameTestHelper h) {
        Chapter c = Chapter.THREE;
        FakePlayer a = FrozenCityGameTests.crosser(h, "title-a", new BlockPos(3, 2, 3), false), b = FrozenCityGameTests.crosser(h, "title-b", new BlockPos(5, 2, 3), false);
        List<FakePlayer> both = List.of(a, b);
        List<String> over = new ArrayList<>();
        try {
            // Both still loading.
            loading(h, c, both, over);
            for (int i = 0; i < 100; i++) h.assertTrue(ChapterTitles.tick(c), "It waits, and so does whoever waits for it");
            h.assertTrue(ChapterTitles.ticks(c) == 0 && ChapterTitles.watching(a) && CutsceneGuard.watching(b), "It hasn't begun, and nothing can touch them meanwhile");
            h.assertTrue(ChapterTitles.status(c).contains("waiting for 2 to load"), "The console says so: " + ChapterTitles.status(c));
            ChapterTitles.ready(a);
            ChapterTitles.tick(c);
            h.assertTrue(ChapterTitles.status(c).contains("waiting for 1 to load"), "One has: " + ChapterTitles.status(c));
            ChapterTitles.ready(b);
            for (int i = 0; i < 11; i++) ChapterTitles.tick(c);
            h.assertTrue(ChapterTitles.ticks(c) == 9, "Both have, and it begins at once: " + ChapterTitles.ticks(c));
            // One who never says so.
            loading(h, c, both, over);
            ChapterTitles.ready(a);
            for (int i = 0; i < ChapterTitles.WAIT_FRIENDS - 1; i++) ChapterTitles.tick(c);
            h.assertTrue(ChapterTitles.ticks(c) == 0, "It gives a friend their time");
            for (int i = 0; i < 6; i++) ChapterTitles.tick(c);
            h.assertTrue(ChapterTitles.ticks(c) > 0, "and then goes on without them");
            // Nobody ever does.
            loading(h, c, both, over);
            for (int i = 0; i < ChapterTitles.WAIT_ANYONE + 5; i++) ChapterTitles.tick(c);
            h.assertTrue(ChapterTitles.ticks(c) > 0, "It never waits for good");
            // The one still loading leaves, or has had enough: the other needn't wait for them.
            loading(h, c, both, over);
            ChapterTitles.ready(a);
            over.clear();
            ChapterTitles.skipped(b);
            for (int i = 0; i < 5; i++) ChapterTitles.tick(c);
            h.assertTrue(over.equals(List.of("title-b")) && ChapterTitles.ticks(c) > 0, "It begins for the one who is left: " + over + ", " + ChapterTitles.ticks(c));
            loading(h, c, both, over);
            ChapterTitles.skipped(a);
            ChapterTitles.skipped(b);
            h.assertTrue(!ChapterTitles.tick(c) && !ChapterTitles.running(c), "With nobody left it is over");
        } finally {
            ChapterTitles.end(c);
            for (FakePlayer p : both) p.removeData(ModDataAttachments.CHAPTERS_SEEN);
            FrozenCityGameTests.cleanUp(h.getLevel().getServer(), a, b);
        }
        h.succeed();
    }

    private static void loading(GameTestHelper h, Chapter c, List<FakePlayer> both, List<String> over) {
        ChapterTitles.begin(c, h.getLevel(), List.copyOf(both), both.size(), false, p -> over.add(p.getGameProfile().getName()));
        for (FakePlayer p : both) ChapterTitles.unready(p);
    }
}
