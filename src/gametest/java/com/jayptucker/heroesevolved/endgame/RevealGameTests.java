package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.cutscene.Cutscene;
import com.jayptucker.heroesevolved.cutscene.CutsceneGuard;
import com.jayptucker.heroesevolved.cutscene.CutsceneSettings;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.network.RevealPayload;
import com.jayptucker.heroesevolved.story.claire.ClaireHome;
import com.jayptucker.heroesevolved.story.claire.ClaireStory;
import com.jayptucker.heroesevolved.story.companion.CompanionEntity;
import com.jayptucker.heroesevolved.story.companion.PeterHome;
import com.jayptucker.heroesevolved.time.wayback.WayBackData;
import io.netty.buffer.Unpooled;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * Sylar's reveal is a cutscene for everybody there (endgame/Reveal; the user, December 28, 2026: "so peter and claire stop attacking
 * him during him speaking"): nobody moves, Peter and Claire hear him out, and he fights when he has said his last word and not before.
 */
@GameTestHolder("heroesevolved") @PrefixGameTestTemplate(false)
public final class RevealGameTests {
    private RevealGameTests() {}

    private static void clean(GameTestHelper h, boolean wasWon) {
        MinecraftServer server = h.getLevel().getServer();
        EndBattleGameTests.clean(h);
        PeterHome.reset(server);
        ClaireStory.reset(server);
        CutsceneSettings.set(Cutscene.REVEAL, true);
        if (!wasWon) WayBackData.get(server).reset();
    }
    private static void beaten(EndBattle.Encounter e, ServerPlayer p) { e.dragonDown(e.dragon.damageSources().playerAttack(p)); }

    /** Every beat of it comes after the one before, everyone in the line has room, and he never walks into them or jumps about. */
    @GameTest(template = "rewind_empty", batch = "reveal_path", timeoutTicks = 100)
    public static void hisWayAboutKeepsClearOfThem(GameTestHelper h) {
        int[] beats = {RevealGeometry.SEEN, RevealGeometry.LANDS, RevealGeometry.GLANCES, EndGeometry.LAUGH_AT, RevealGeometry.CHANGE, RevealGeometry.SWAP, RevealGeometry.BARE, RevealGeometry.FACES, RevealGeometry.MASK,
                RevealGeometry.REACHES, RevealGeometry.OFF, RevealGeometry.LETS_GO, RevealGeometry.DUST, RevealGeometry.LIGHT, RevealGeometry.WATCHED, RevealGeometry.OWN, RevealGeometry.CENTURIES, RevealGeometry.SECOND,
                RevealGeometry.MORE, RevealGeometry.AGAIN, RevealGeometry.TURN, RevealGeometry.ROUND, RevealGeometry.ONE, RevealGeometry.REST};
        for (int i = 1; i < beats.length; i++) h.assertTrue(beats[i] > beats[i - 1], "Beat " + i + " at " + beats[i] + " comes after the one before, at " + beats[i - 1]);
        Vec3 lay = new Vec3(100, 64, -30), to = new Vec3(Math.sin(1), 0, Math.cos(1));
        for (int count : new int[]{1, 2, 4, 6, 9, 14, 30}) {
            Vec3[] marks = new Vec3[count];
            for (int i = 0; i < count; i++) marks[i] = RevealGeometry.mark(lay, to, i, count);
            for (int i = 1; i < count; i++) h.assertTrue(marks[i].distanceTo(marks[i - 1]) > .8, count + " of them: room beside each other");
            Vec3 was = null;
            for (int t = RevealGeometry.SWAP; t < RevealGeometry.REST + 400; t++) {
                Vec3 at = RevealGeometry.him(lay, to, count, t);
                for (Vec3 mark : marks) h.assertTrue(at.distanceTo(mark) > 1.6, count + " of them, " + t + ": he is in somebody's face, not in them (" + at.distanceTo(mark) + ")");
                // (He is gone from where he was only as the picture cuts to each one's own eyes, and away from them.)
                boolean cut = t == RevealGeometry.OWN || t == RevealGeometry.CENTURIES;
                if (was != null && !cut) h.assertTrue(at.distanceTo(was) < .75, count + " of them, " + t + ": he walks (" + at.distanceTo(was) + " in a tick)");
                was = at;
            }
            for (int t = 0; t < 2 * RevealGeometry.REST; t++) h.assertTrue(RevealGeometry.crowd(t) <= RevealGeometry.CROWD, "No more of him than there are places for");
        }
        h.assertTrue(RevealGeometry.crowd(RevealGeometry.TURN) == RevealGeometry.CROWD && RevealGeometry.crowd(RevealGeometry.ONE) == 0, "All of him by the time they turn; and then one");
        for (int i = 0; i < RevealGeometry.CROWD; i++) h.assertTrue(RevealGeometry.crowd(RevealGeometry.came(i)) > i && RevealGeometry.crowd(RevealGeometry.came(i) - 1) <= i, "The " + i + "th of him comes when he is said to");
        h.succeed();
    }

    /** Peter at one end, Claire at the other, and nobody lifts a finger at him until his last word is out. */
    @GameTest(template = "rewind_empty", batch = "reveal_heard", timeoutTicks = 4000)
    public static void peterAndClaireHearHimOut(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        boolean won = WayBackData.get(server).won();
        clean(h, won);
        h.runAtTickTime(3990, () -> clean(h, won));
        ServerPlayer p = EndBattleGameTests.player(h, 16), q = EndBattleGameTests.player(h, 16);
        WayBackData.get(server).win();
        var e = EndBattleGameTests.fight(h, p);
        e.join(q);
        for (int x = -3; x <= 2; x++) for (int z = -3; z <= 2; z++) { e.level.setChunkForced(x, z, true); e.level.getChunk(x, z); }
        EndBattleGameTests.stand(e, p, 14.5, 17.5);
        EndBattleGameTests.stand(e, q, 17.5, 14.5);
        PeterHome.summon(p);
        ClaireStory.freeNow(p);
        ClaireHome.summon(p);
        CompanionEntity[] both = new CompanionEntity[2];
        Vec3[] stood = new Vec3[4];
        int[] spoke = {0};
        h.startSequence()
                .thenExecuteAfter(5, () -> {
                    both[0] = PeterHome.find(server);
                    both[1] = ClaireHome.find(server);
                    h.assertTrue(both[0] != null && both[1] != null && both[0].level() == e.level && both[1].level() == e.level, "Both are in the fight");
                    for (CompanionEntity c : both) { c.setTarget(e.dragon); h.assertTrue(c.getTarget() == e.dragon, "And after the Dragon"); }
                    beaten(e, p);
                    h.assertTrue(e.stage == EndBattle.FALL && e.scene != null && CutsceneGuard.watching(p) && CutsceneGuard.watching(q), "It falls, and they all watch it");
                })
                .thenExecuteAfter(12, () -> {
                    stood[0] = p.position(); stood[1] = q.position(); stood[2] = both[0].position(); stood[3] = both[1].position();
                    double far = stood[2].distanceTo(stood[3]);
                    for (Vec3 at : stood) {
                        h.assertTrue(Math.abs(at.distanceTo(e.scene.lay) - RevealGeometry.AWAY) < 3.5, "They stand before where it comes down (" + at.distanceTo(e.scene.lay) + ")");
                        h.assertTrue(at.distanceTo(stood[2]) <= far + .01 && at.distanceTo(stood[3]) <= far + .01, "Peter at one end of them and Claire at the other");
                    }
                })
                .thenWaitUntil(() -> {
                    if (e.stage != EndBattle.SYLAR) {
                        spoke[0]++;
                        for (int i = 0; i < 2; i++) {
                            CompanionEntity c = both[i];
                            var gift = GiftedMobs.of(c);
                            h.assertTrue(c.getTarget() == null && !(gift != null && gift.casting()), c.role() + " hears him out (" + EndBattle.status(server) + ")");
                            h.assertTrue(c.position().distanceTo(stood[2 + i]) < 1.2, c.role() + " stays where they are: " + c.position().distanceTo(stood[2 + i]));
                        }
                        h.assertTrue(p.position().distanceTo(stood[0]) < 1.2 && q.position().distanceTo(stood[1]) < 1.2, "So does everyone");
                        if (e.sylar != null) {
                            h.assertTrue(e.sylar.getHealth() == e.sylar.getMaxHealth(), "Nobody lays a hand on him");
                            both[0].setTarget(e.sylar);
                            h.assertTrue(both[0].getTarget() == null, "Nor can");
                        }
                        h.assertTrue(p.getHealth() == p.getMaxHealth() && q.getHealth() == q.getMaxHealth(), "Nor he on them");
                    }
                    h.assertTrue(e.stage == EndBattle.SYLAR, "Waiting for him to have said it all");
                })
                .thenExecute(() -> {
                    h.assertTrue(spoke[0] > RevealGeometry.REST, "All of it was played (" + spoke[0] + " ticks)");
                    h.assertTrue(e.scene == null && !CutsceneGuard.watching(p), "And they are free as he begins");
                    h.assertTrue(e.sylar.position().distanceTo(p.position()) > 8, "He is off from them, not in their faces");
                    both[0].setTarget(e.sylar);
                    h.assertTrue(both[0].getTarget() == e.sylar, "Now Peter goes for him");
                    for (int x = -3; x <= 2; x++) for (int z = -3; z <= 2; z++) e.level.setChunkForced(x, z, false);
                    clean(h, won);
                })
                .thenSucceed();
    }

    /** With the film switched off it all happens where it happened before; and still nobody fights until he has done. */
    @GameTest(template = "rewind_empty", batch = "reveal_off", timeoutTicks = 200)
    public static void withTheFilmOffHeStillFinishesFirst(GameTestHelper h) {
        clean(h, true);
        try {
            CutsceneSettings.set(Cutscene.REVEAL, false);
            ServerPlayer p = EndBattleGameTests.player(h, 16);
            var e = EndBattleGameTests.fight(h, p);
            EndBattleGameTests.stand(e, p, 14.5, 17.5);
            Vec3 at = p.position();
            beaten(e, p);
            int ticks = 0;
            while (e.stage != EndBattle.SYLAR && ticks++ < 3000) {
                h.assertTrue(e.scene == null && p.position().equals(at), "Nobody is moved");
                h.assertTrue(CutsceneGuard.watching(p), "And nothing touches them while he talks");
                e.tick();
            }
            h.assertTrue(ticks > RevealGeometry.REST + 60 && ticks < 3000, "He fights when he has said his last word (" + ticks + ")");
        } finally { clean(h, true); }
        h.succeed();
    }

    /** Skipped: he has had his say, and he fights from where he would have stood. */
    @GameTest(template = "rewind_empty", batch = "reveal_skip", timeoutTicks = 200)
    public static void seenEnoughOfItHeFights(GameTestHelper h) {
        clean(h, true);
        try {
            for (int in : new int[]{20, 400, 1200}) {
                EndBattleGameTests.clean(h);
                ServerPlayer p = EndBattleGameTests.player(h, 16, true);
                var e = EndBattleGameTests.fight(h, p);
                EndBattleGameTests.stand(e, p, 14.5, 17.5);
                beaten(e, p);
                h.assertTrue(e.scene != null, "It is a film for one, too");
                for (int t = 0; t < in; t++) e.tick();
                Vec3 end = e.scene.stood();
                h.assertTrue(e.stage != EndBattle.SYLAR, "He isn't done " + in + " ticks in");
                h.assertTrue(Reveal.seen(p), "They have seen enough");
                e.tick();
                h.assertTrue(e.stage == EndBattle.SYLAR && e.scene == null, "So he fights, " + in + " ticks in: " + EndBattle.status(e.level.getServer()));
                h.assertTrue(e.dragon.isRemoved() && e.sylar.position().distanceTo(end) < 1.5, "From where he would have been (" + e.sylar.position().distanceTo(end) + ")");
                h.assertTrue(!Reveal.seen(p), "There is no more of it to skip");
            }
        } finally { clean(h, true); }
        h.succeed();
    }

    /** It is played on ground that is as level as there is, near where it was beaten; and in one place or other for any number of them. */
    @GameTest(template = "rewind_empty", batch = "reveal_stage", timeoutTicks = 200)
    public static void itIsPlayedOnLevelGround(GameTestHelper h) {
        clean(h, true);
        try {
            ServerPlayer p = EndBattleGameTests.player(h, 16);
            var e = EndBattleGameTests.fight(h, p);
            for (int x = -5; x <= 4; x++) for (int z = -5; z <= 4; z++) e.level.getChunk(x, z);
            for (Vec3 near : List.of(new Vec3(.5, 90, .5), new Vec3(30, 70, -20), new Vec3(-60, 100, 40), new Vec3(0, 80, 75))) for (int count : new int[]{1, 6, 10}) {
                Vec3[] stage = Reveal.stage(e.level, near, e.data.floor, count);
                Vec3 lay = stage[0], to = stage[1];
                h.assertTrue(Math.abs(to.length() - 1) < 1e-6 && to.y == 0, "A flat way to them");
                h.assertTrue(lay.multiply(1, 0, 1).length() < 80, "On the island (" + lay + ")");
                for (int i = 0; i < count; i++) {
                    Vec3 mark = RevealGeometry.mark(lay, to, i, count);
                    int y = e.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, net.minecraft.util.Mth.floor(mark.x), net.minecraft.util.Mth.floor(mark.z));
                    h.assertTrue(Math.abs(y - lay.y) <= 3, count + " of them near " + near + ": ground under all of them (" + y + " against " + lay.y + ")");
                }
            }
        } finally { clean(h, true); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "reveal_packet", timeoutTicks = 100)
    public static void theServersWordComesThroughWhole(GameTestHelper h) {
        var word = new RevealPayload(8_400_123L, 3, new Vec3(1.5, 62, -8.25), new Vec3(.6, 0, .8), true, 4, List.of(12, 900), List.of(new Vec3(1, 2, 3), new Vec3(4, 5, 6)), List.of(77, 78),
                List.of(new Vec3(7, 8, 9), new Vec3(-1, -2, -3)), 1108, 1334, -1, 1400, 1510);
        for (RevealPayload p : List.of(word, RevealPayload.STOP)) {
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess());
            RevealPayload.STREAM_CODEC.encode(buffer, p);
            h.assertTrue(RevealPayload.STREAM_CODEC.decode(buffer).equals(p) && buffer.readableBytes() == 0, "It arrives as it was sent");
        }
        h.succeed();
    }
}
