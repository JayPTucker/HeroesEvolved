package com.jayptucker.heroesevolved.wither;

import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.cutscene.ChapterTitles;
import com.jayptucker.heroesevolved.cutscene.ChapterTitles.Chapter;
import com.jayptucker.heroesevolved.cutscene.Cutscene;
import com.jayptucker.heroesevolved.cutscene.CutsceneGuard;
import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.cutscene.TitleMove;
import com.jayptucker.heroesevolved.cutscene.TitleReads;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.newworld.VolumeGeometry;
import com.jayptucker.heroesevolved.story.claire.ClaireStory;
import com.jayptucker.heroesevolved.story.sylar.FrozenCityGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * VOLUME ONE, CHAPTER FOUR, "Fight or Flight" (WitherTitle, ChapterFourGeometry, cutscene/ChapterTitles): over a Wither fight
 * with Claire in it, once for each player, before the Wither is there.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class ChapterFourGameTests {
    private static final String MORTAL = "heroesevolved_test_mortal";

    /** The Ossuary with its breach open in the test's own room, and Claire caged or not. */
    private static MinecraftServer open(GameTestHelper h, boolean claire) {
        MinecraftServer server = h.getLevel().getServer();
        clean(server);
        if (claire) h.assertTrue(ClaireStory.cageNow(server).startsWith("Claire is caged"), "The console cages her");
        WitherArena.reset(server, false);
        WitherData.get(server).source(new WitherData.Home(h.getLevel().dimension(), Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(5, 2, 5))), 0, 0));
        WitherArena.tick(server);
        return server;
    }

    private static void clean(MinecraftServer server, FakePlayer... players) {
        WitherArena.reset(server, false);
        ClaireStory.reset(server);
        server.overworld().getDataStorage().set("heroesevolved_wither", new WitherData());
        if (players.length > 0) FrozenCityGameTests.cleanUp(server, players);
    }

    /** Someone by the breach who hasn't seen it ({@code far}: too far off to be coming in). */
    private static FakePlayer comer(GameTestHelper h, String name, boolean far) {
        FakePlayer p = FrozenCityGameTests.crosser(h, name, new BlockPos(2, 2, 1), false);
        p.removeData(ModDataAttachments.CHAPTERS_SEEN);
        p.setInvulnerable(false);
        if (far) p.moveTo(p.getX() + 60, p.getY(), p.getZ());
        return p;
    }

    /** One tick of the room and of the Wither in it. */
    private static void tick(MinecraftServer server) {
        RiftWitherEntity b = WitherArena.boss();
        if (b != null) b.tick();
        WitherArena.tick(server);
    }

    /** The boss is this test's own to tick: in the level it would be ticked twice. */
    private static RiftWitherEntity mine(GameTestHelper h, ServerPlayer p) {
        h.assertTrue(WitherArena.enter(p), "They walk in");
        return WitherArena.boss();
    }

    @GameTest(template = "rewind_empty", batch = "wither_chapter_1", timeoutTicks = 100)
    public static void theTitlePlaysOnceOverClairesFightAndTheWitherWaitsForIt(GameTestHelper h) {
        MinecraftServer server = open(h, true);
        FakePlayer p = comer(h, "ch4", false), late = comer(h, "ch4-late", true), later = comer(h, "ch4-later", true);
        try {
            RiftWitherEntity b = mine(h, p);
            tick(server);
            tick(server);
            h.assertTrue(ChapterTitles.watching(p) && CutsceneGuard.watching(p), "The title begins with the first of them");
            h.assertTrue(p.position().distanceTo(ChapterFourGeometry.stands(0)) < .1, "stood where it films them: " + p.position());
            p.addTag(MORTAL);
            float health = p.getHealth();
            p.hurt(p.damageSources().generic(), 5);
            p.hurt(WitherMoves.hunger(b), 5);
            h.assertTrue(p.getHealth() == health, "Nothing hurts them while they watch");
            while (ChapterTitles.ticks(Chapter.FOUR) < 60) tick(server);
            h.assertTrue(b.unarrived() && b.age() == 0, "The Wither hasn't come yet");
            h.assertTrue(WitherArena.enter(late) && ChapterTitles.watching(late), "A friend who comes in now sees the rest of it");
            h.assertTrue(late.position().distanceTo(p.position()) > 1 && late.position().distanceTo(p.position()) < 6, "beside them: " + late.position());
            while (ChapterTitles.ticks(Chapter.FOUR) < ChapterFourGeometry.ARRIVES - 1) tick(server);
            h.assertTrue(b.unarrived(), "It comes only as the film turns to it");
            h.assertTrue(WitherArena.enter(later) && !ChapterTitles.watching(later) && WitherArena.inside(later), "One who comes in once it has reached Claire is simply there");
            while (ChapterTitles.ticks(Chapter.FOUR) < ChapterFourGeometry.LANDS + 2) tick(server);
            h.assertTrue(b.age() >= WitherGeometry.ARRIVAL_LAND && b.position().distanceTo(WitherGeometry.floor()) < 1, "It has dropped onto the dais: " + b.age());
            while (ChapterTitles.running(Chapter.FOUR)) {
                h.assertTrue(b.arriving() && !b.speaking(), "It doesn't speak over the title");
                tick(server);
            }
            tick(server);
            tick(server);
            h.assertTrue(b.speaking(), "Then it speaks, and the fight goes on as ever");
            h.assertTrue(ChapterTitles.seen(p, Chapter.FOUR) && ChapterTitles.seen(late, Chapter.FOUR) && !ChapterTitles.seen(later, Chapter.FOUR), "It counts for those who saw it");
            // A retry.
            WitherArena.reset(server, true);
            WitherArena.tick(server);
            for (var one : List.of(p, late)) h.assertTrue(!WitherArena.inside(one), "The attempt is over");
            b = mine(h, p);
            tick(server);
            tick(server);
            tick(server);
            h.assertTrue(!ChapterTitles.running(Chapter.FOUR) && !b.unarrived(), "On a retry it comes at once");
            h.assertTrue(WitherArena.enter(later) && !ChapterTitles.watching(later), "and nobody is taken out of the fight for a friend who hasn't seen it");
        } finally {
            clean(server, p, late, later);
        }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "wither_chapter_2", timeoutTicks = 100)
    public static void withoutClaireOrSwitchedOffTheFightBeginsAtOnce(GameTestHelper h) {
        MinecraftServer server = open(h, false);
        FakePlayer p = comer(h, "ch4-none", false);
        var film = HeroesEvolvedConfig.COMMON.cutscenes.get(Cutscene.CHAPTER_FOUR);
        try {
            RiftWitherEntity b = mine(h, p);
            for (int i = 0; i < 3; i++) tick(server);
            h.assertTrue(b.claire == null && !ChapterTitles.running(Chapter.FOUR) && !b.unarrived(), "Any other Wither has no title");
            film.set(false);
            open(h, true);
            b = mine(h, p);
            for (int i = 0; i < 3; i++) tick(server);
            h.assertTrue(b.claire != null && !ChapterTitles.running(Chapter.FOUR) && !b.unarrived(), "Switched off, it drops onto the dais as they come in");
            h.assertTrue(!ChapterTitles.seen(p, Chapter.FOUR), "They haven't seen it: it is still theirs if it is switched on");
        } finally {
            film.set(true);
            clean(server, p);
        }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "wither_chapter_3", timeoutTicks = 100)
    public static void itWaitsForAFriendByTheBreachThenEndsWhenEveryoneHasSkippedIt(GameTestHelper h) {
        MinecraftServer server = open(h, true);
        FakePlayer p = comer(h, "ch4-first", false), friend = comer(h, "ch4-friend", false);
        try {
            friend.moveTo(friend.getX(), friend.getY(), friend.getZ() + 6);
            RiftWitherEntity b = mine(h, p);
            for (int i = 0; i < 30; i++) tick(server);
            h.assertTrue(!ChapterTitles.running(Chapter.FOUR) && b.unarrived(), "A friend is by the breach: it waits for them, and so does the Wither");
            h.assertTrue(WitherArena.enter(friend), "They come through");
            tick(server);
            tick(server);
            h.assertTrue(ChapterTitles.watching(p) && ChapterTitles.watching(friend), "Now it begins, for both");
            for (int i = 0; i < 10; i++) tick(server);
            ChapterTitles.skipped(p);
            tick(server);
            h.assertTrue(ChapterTitles.running(Chapter.FOUR) && b.unarrived() && ChapterTitles.watching(friend), "One skipping it doesn't take it from the other");
            ChapterTitles.skipped(friend);
            tick(server);
            tick(server);
            h.assertTrue(!ChapterTitles.running(Chapter.FOUR) && !b.unarrived(), "Everyone has: the Wither comes at once");
            // One who only stands about outside is waited for so long and no longer; one who leaves in the middle sees it next time.
            open(h, true);
            p.removeData(ModDataAttachments.CHAPTERS_SEEN);
            friend.removeData(ModDataAttachments.CHAPTERS_SEEN);
            friend.moveTo(p.getX(), p.getY(), p.getZ() + 6);
            mine(h, p);
            for (int i = 0; i < WitherTitle.WAIT + 2; i++) tick(server);
            h.assertTrue(ChapterTitles.watching(p) && !ChapterTitles.watching(friend), "It waits five seconds, then begins without them");
            ChapterTitles.logout(new PlayerEvent.PlayerLoggedOutEvent(p));
            tick(server);
            h.assertTrue(!ChapterTitles.running(Chapter.FOUR) && !ChapterTitles.seen(p, Chapter.FOUR), "One who left in the middle is shown it next time");
        } finally {
            clean(server, p, friend);
        }
        h.succeed();
    }

    /** The console's showing: the real room, Claire in her cage, a stand-in for the Wither, and nothing of it left. */
    @GameTest(template = "rewind_empty", batch = "wither_chapter_4", timeoutTicks = 200)
    public static void theConsoleShowsItAndNothingOfItHappens(GameTestHelper h) {
        MinecraftServer server = open(h, false);
        clean(server);
        FakePlayer p = comer(h, "ch4-show", false);
        try {
            Vec3 home = p.position();
            String said = Cutscenes.play(p, List.of(Cutscene.CHAPTER_FOUR));
            h.assertTrue(said.startsWith("Showing") && WitherArena.inside(p) && WitherArena.boss() == null, "It begins in the Ossuary, with no fight on: " + said);
            ServerLevel cage = p.serverLevel();
            clear(h, cage, p);
            h.assertTrue(WitherArena.standing(), "The room is up for it");
            Cutscenes.stop(p);
            h.assertTrue(p.level() == h.getLevel() && p.position().distanceTo(home) < .6, "They are back where they stood");
            h.assertTrue(!WitherArena.standing() && WitherData.get(server).source == null && !ChapterTitles.running(Chapter.FOUR), "The room is let go, and no breach is open");
            h.assertTrue(!ChapterTitles.seen(p, Chapter.FOUR), "It doesn't count: they still see it when they come to it");
            h.assertTrue(cage.getEntities(com.jayptucker.heroesevolved.registry.ModEntities.RIFT_WITHER.get(), e -> !e.isRemoved()).isEmpty(), "No Wither is left there");
        } finally {
            Cutscenes.stop(p);
            clean(server, p);
        }
        h.succeed();
    }

    /** The lettering lies on bare floor, the lens touches nothing and nobody, and it sees Claire and then the Wither. */
    private static void clear(GameTestHelper h, ServerLevel cage, ServerPlayer p) {
        Vec3 middle = ChapterFourGeometry.move(1).letters;
        // (Its up is east: it is as wide as it is along z.)
        double wide = VolumeGeometry.WIDTH * ChapterFourGeometry.SIZE / 2, high = VolumeGeometry.HEIGHT * ChapterFourGeometry.SIZE / 2;
        for (double z = -wide * .92; z < wide * .92; z += .8) for (int i = -3; i <= 3; i++) {
            // From the foot of the lower line to the top of the upper. (The name under VOLUME ONE is little more than half as wide.)
            double x = high * .2 * i;
            if (i < 0 && Math.abs(z) > wide * .6) continue;
            BlockPos on = BlockPos.containing(middle.add(x, .01, z));
            h.assertTrue(cage.getBlockState(on).getShape(cage, on).isEmpty(), "Bare floor under the lettering at " + on + ": " + cage.getBlockState(on));
            h.assertTrue(!cage.getBlockState(on.below()).isAir(), "and floor it is, at " + on.below());
        }
        Vec3 her = WitherGeometry.claireChest();
        for (int count = 1; count <= 7; count++) {
            TitleMove move = ChapterFourGeometry.move(count);
            h.assertTrue(TitleReads.lettering(move) >= 60, "VOLUME ONE can be read for three seconds with " + count + ": " + TitleReads.lettering(move) + " ticks");
            h.assertTrue(TitleReads.quickest(move) < 50, "It glides, and never swings, with " + count + ": " + TitleReads.quickest(move) + " degrees a second");
            for (float t = 0; t <= move.end; t++) {
                Vec3 at = move.at(t);
                BlockPos lens = BlockPos.containing(at);
                h.assertTrue(cage.getBlockState(lens).getShape(cage, lens).isEmpty(), "The lens is in the open at " + t + " with " + count + ": " + at);
                for (int i = 0; i < count; i++) {
                    Vec3 them = ChapterFourGeometry.stands(i);
                    h.assertTrue(at.y > them.y + 2.6 || Math.hypot(at.x - them.x, at.z - them.z) > .8, "and past them, not through them, at " + t + " with " + count + ": " + at);
                }
                if (t > 0) h.assertTrue(at.distanceTo(move.at(t - 1)) < .4 && Math.abs(net.minecraft.util.Mth.wrapDegrees(move.yaw(t) - move.yaw(t - 1))) < 2.5
                        && Math.abs(move.pitch(t) - move.pitch(t - 1)) < 3, "It glides, and never jumps, at " + t + " with " + count);
                if (t >= ChapterFourGeometry.HER) h.assertTrue(open(cage, p, at, her), "It can see Claire at " + t + " with " + count);
                if (t >= ChapterFourGeometry.LANDS) h.assertTrue(open(cage, p, at, WitherGeometry.floor().add(0, 5, 0)), "and the Wither at " + t + " with " + count);
            }
            for (float t : new float[]{ChapterFourGeometry.HER, ChapterFourGeometry.HER_TO - 6}) {
                Vec3 look = Vec3.directionFromRotation(move.pitch(t), move.yaw(t)), way = her.subtract(move.at(t)).normalize();
                h.assertTrue(look.dot(way) > Math.cos(Math.toRadians(3)), "It looks squarely at her at " + t + " with " + count + ": " + Math.toDegrees(Math.acos(look.dot(way))));
            }
            // At the end she is still over the card, inside the letterbox (11% top and bottom).
            Vec3 top = WitherGeometry.claireCage().add(0, WitherGeometry.CLAIRE_CAGE_HEIGHT, 0).subtract(move.at(move.end));
            double up = Math.toDegrees(Math.atan2(top.y, top.horizontalDistance())) + move.pitch(move.end);
            h.assertTrue(Math.tan(Math.toRadians(up)) < Math.tan(Math.toRadians(move.lens(move.end) / 2)) * .78, "The whole of her cage is still in the picture at the end with " + count + ": " + up);
        }
    }

    private static boolean open(ServerLevel cage, ServerPlayer p, Vec3 from, Vec3 to) {
        return cage.clip(new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS;
    }
}
