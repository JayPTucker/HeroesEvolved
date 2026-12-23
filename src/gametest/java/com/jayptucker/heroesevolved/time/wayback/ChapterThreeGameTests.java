package com.jayptucker.heroesevolved.time.wayback;

import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.cutscene.ChapterTitles;
import com.jayptucker.heroesevolved.cutscene.ChapterTitles.Chapter;
import com.jayptucker.heroesevolved.cutscene.Cutscene;
import com.jayptucker.heroesevolved.cutscene.CutsceneGuard;
import com.jayptucker.heroesevolved.cutscene.TitleMove;
import com.jayptucker.heroesevolved.cutscene.TitleReads;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.newworld.VolumeGeometry;
import com.jayptucker.heroesevolved.story.sylar.FrozenCityGameTests;
import com.jayptucker.heroesevolved.time.intro.city.CityGrid;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * VOLUME ONE, CHAPTER THREE, "103 Years Ago..." (ChapterThreeGeometry, cutscene/ChapterTitles): shown to each traveller once as
 * they land in the stopped second, which waits for it.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class ChapterThreeGameTests {
    /** A trip for two who haven't seen it, as far as their landing. */
    private static GameTestSequence landed(GameTestHelper h, FakePlayer[] p, String name, int timeout) {
        MinecraftServer server = h.getLevel().getServer();
        h.runAtTickTime(timeout - 2, () -> FrozenCityGameTests.cleanUp(server, p[0], p[1]));
        return h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(WayBack.cityFree(server) && !WayBack.running(), "Waiting for the city"))
                .thenExecute(() -> {
                    p[0] = FrozenCityGameTests.crosser(h, name + "-owner", new BlockPos(3, 2, 3), true);
                    p[1] = FrozenCityGameTests.crosser(h, name + "-friend", new BlockPos(5, 2, 3), false);
                    for (FakePlayer one : p) one.removeData(ModDataAttachments.CHAPTERS_SEEN);
                    h.assertTrue(WayBack.begin(p[0], true) == null, "The console starts the trip");
                })
                .thenWaitUntil(() -> h.assertTrue(WayBack.stage() == WayBack.Stage.THERE, "Waiting to arrive"));
    }

    @GameTest(template = "rewind_empty", batch = "wayback.chapter", timeoutTicks = 1600)
    public static void theTitlePlaysOnceAsTheyLandAndTheMomentWaitsForIt(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer[] p = new FakePlayer[2];
        landed(h, p, "ch3", 1600)
                .thenWaitUntil(() -> h.assertTrue(ChapterTitles.ticks(Chapter.THREE) >= 20, "Waiting for the title"))
                .thenExecute(() -> {
                    h.assertTrue(WayBackPast.ticks() == 0, "Nothing in the moment has moved: " + WayBackPast.ticks());
                    for (FakePlayer one : p) {
                        h.assertTrue(ChapterTitles.watching(one) && CutsceneGuard.watching(one), "Both are watching it");
                        one.addTag("heroesevolved_test_mortal");
                        float health = one.getHealth();
                        one.hurt(one.damageSources().generic(), 5);
                        one.hurt(one.damageSources().playerAttack(p[0] == one ? p[1] : p[0]), 5);
                        h.assertTrue(one.getHealth() == health, "Nothing hurts them while they watch");
                        one.removeTag("heroesevolved_test_mortal");
                        h.assertTrue(!ChapterTitles.seen(one, Chapter.THREE), "It counts once it is over for them");
                    }
                    clear(h, p[0].serverLevel());
                    h.assertTrue(WayBack.status(server).contains(Cutscene.CHAPTER_THREE.title), "The console says so: " + WayBack.status(server));
                    ChapterTitles.skipped(p[0]);
                    h.assertTrue(!ChapterTitles.watching(p[0]) && ChapterTitles.seen(p[0], Chapter.THREE), "One has seen enough of it");
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    h.assertTrue(ChapterTitles.watching(p[1]) && WayBackPast.ticks() == 0, "It isn't taken from the other, and the moment still waits");
                    ChapterTitles.skipped(p[1]);
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    h.assertTrue(!ChapterTitles.running(Chapter.THREE) && WayBackPast.ticks() > 0, "Everyone has seen it: the moment runs");
                    WayBack.cancel(server);
                })
                .thenWaitUntil(() -> h.assertTrue(WayBack.cityFree(server) && !WayBack.running(), "Waiting for the city again"))
                .thenExecute(() -> {
                    p[1].removeData(ModDataAttachments.CHAPTERS_SEEN);
                    h.assertTrue(WayBack.begin(p[0], true) == null, "A second trip");
                })
                .thenWaitUntil(() -> h.assertTrue(WayBack.stage() == WayBack.Stage.THERE, "Waiting to arrive again"))
                .thenExecute(() -> {
                    h.assertTrue(!ChapterTitles.watching(p[0]) && ChapterTitles.watching(p[1]), "Shown only to the one who hasn't seen it");
                    // They leave in the middle of it.
                    ChapterTitles.logout(new PlayerEvent.PlayerLoggedOutEvent(p[1]));
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    h.assertTrue(!ChapterTitles.running(Chapter.THREE) && WayBackPast.ticks() > 0, "Nobody is left to wait for");
                    h.assertTrue(!ChapterTitles.seen(p[1], Chapter.THREE), "One who left in the middle is shown it next time");
                    FrozenCityGameTests.cleanUp(server, p[0], p[1]);
                    h.assertTrue(!ChapterTitles.running(Chapter.THREE), "Home, nothing of it is left");
                })
                .thenSucceed();
    }

    /** The lettering lies on bare street, and the lens never touches anything or anyone, however many stand there. */
    private static void clear(GameTestHelper h, ServerLevel city) {
        double wide = VolumeGeometry.WIDTH * ChapterThreeGeometry.SIZE / 2, high = VolumeGeometry.HEIGHT * ChapterThreeGeometry.SIZE / 2;
        for (double x = -wide + .1; x < wide; x += .8) for (double z = -high + .1; z < high; z += .8) {
            BlockPos on = BlockPos.containing(ChapterThreeGeometry.LETTERS.add(x, 0, z));
            h.assertTrue(city.getBlockState(on).isAir() && city.getBlockState(on.below()).isCollisionShapeFullBlock(city, on.below()), "Bare street under the lettering at " + on);
        }
        for (int count = 1; count <= 5; count++) {
            TitleMove move = ChapterThreeGeometry.move(count);
            h.assertTrue(TitleReads.lettering(move) >= 60, "VOLUME ONE can be read for three seconds with " + count + ": " + TitleReads.lettering(move) + " ticks");
            h.assertTrue(TitleReads.quickest(move) < 50, "It glides, and never swings, with " + count + ": " + TitleReads.quickest(move) + " degrees a second");
            for (float t = 0; t <= move.end; t++) {
                Vec3 at = move.at(t);
                BlockPos lens = BlockPos.containing(at);
                h.assertTrue(city.getBlockState(lens).getShape(city, lens).isEmpty(), "The lens is in the open at " + t + " with " + count + ": " + at);
                for (int i = 0; i < count; i++) {
                    Vec3 them = WayBackMoment.landing(i);
                    h.assertTrue(at.y > CityGrid.STREET_Y + 2.6 || Math.hypot(at.x - them.x, at.z - them.z) > .8, "and past them, not through them, at " + t + " with " + count + ": " + at);
                }
                if (t > 0) h.assertTrue(at.distanceTo(move.at(t - 1)) < .4 && Math.abs(net.minecraft.util.Mth.wrapDegrees(move.yaw(t) - move.yaw(t - 1))) < 2
                        && Math.abs(move.pitch(t) - move.pitch(t - 1)) < 2, "It glides, and never jumps, at " + t);
            }
        }
    }

    @GameTest(template = "rewind_empty", batch = "wayback.chapter_off", timeoutTicks = 1200)
    public static void switchedOffTheMomentRunsAsTheyLand(GameTestHelper h) {
        FakePlayer[] p = new FakePlayer[2];
        var film = HeroesEvolvedConfig.COMMON.cutscenes.get(Cutscene.CHAPTER_THREE);
        h.runAtTickTime(1197, () -> film.set(true));
        h.startSequence().thenExecute(() -> film.set(false));
        landed(h, p, "ch3off", 1200)
                .thenIdle(3)
                .thenExecute(() -> {
                    boolean title = ChapterTitles.running(Chapter.THREE), seen = ChapterTitles.seen(p[0], Chapter.THREE);
                    int ticks = WayBackPast.ticks();
                    film.set(true);
                    FrozenCityGameTests.cleanUp(h.getLevel().getServer(), p[0], p[1]);
                    h.assertTrue(!title && !seen && ticks > 0, "No title, and the moment runs at once (" + ticks + ")");
                })
                .thenSucceed();
    }
}
