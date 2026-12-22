package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.story.claire.ClaireHome;
import com.jayptucker.heroesevolved.story.claire.ClaireStory;
import com.jayptucker.heroesevolved.story.companion.CompanionEntity;
import com.jayptucker.heroesevolved.story.companion.EndArrival;
import com.jayptucker.heroesevolved.story.companion.PeterHome;
import com.jayptucker.heroesevolved.time.wayback.WayBackData;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/**
 * Peter and Claire are always in the End's fight (story/companion/EndArrival; the user, December 21, 2026): from another
 * world and against their last orders, together by Peter's fold; Claire alone, for him, if he was left; back after they
 * leave it; there at Sylar's last hit; on open island ground wherever the one they come to is.
 */
@GameTestHolder("heroesevolved") @PrefixGameTestTemplate(false)
public final class EndArrivalGameTests {
    private static final String PETER = "You don't fight this without us", CLAIRE = "I'll get back up", FOR_PETER = "I'm doing it for him";

    /** The story as it was: no Peter, no Claire, the way back unwon, and the End's own cleaning. */
    private static void clean(GameTestHelper h, boolean wasWon) {
        MinecraftServer server = h.getLevel().getServer();
        EndBattleGameTests.clean(h);
        PeterHome.reset(server);
        ClaireStory.reset(server);
        if (!wasWon) WayBackData.get(server).reset();
    }

    /** Somebody back in the Overworld, on the test's own floor. */
    private static ServerPlayer atHome(GameTestHelper h) {
        BlockPos at = h.absolutePos(new BlockPos(3, 2, 3));
        h.getLevel().setBlock(at.below(), Blocks.STONE.defaultBlockState(), 3);
        FakePlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "ea-home"));
        p.moveTo(Vec3.atBottomCenterOf(at));
        return p;
    }

    private static boolean inFight(CompanionEntity c, ServerPlayer p) {
        return c != null && c.level().dimension().equals(Level.END) && c.order() == CompanionEntity.Order.FOLLOW && p.getUUID().equals(c.leader());
    }

    @GameTest(template = "rewind_empty", batch = "endgame_65", timeoutTicks = 900)
    public static void peterFoldsInWithClaireAndComesBack(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        boolean won = WayBackData.get(server).won();
        clean(h, won);
        h.runAtTickTime(898, () -> clean(h, won));
        ServerPlayer home = atHome(h);
        WayBackData.get(server).win();
        PeterHome.summon(home);
        ClaireStory.freeNow(home);
        // One told to wait, the other to go home.
        PeterHome.find(server).waitHere();
        ClaireHome.find(server).goHome();
        ServerPlayer p = EndBattleGameTests.player(h, 16);
        var e = EndBattleGameTests.fight(h, p);
        EndBattleGameTests.stand(e, p, 20.5, .5);
        float before = e.seal.partyWeight();
        h.startSequence()
                .thenExecuteAfter(EndArrival.FIRST - 10, () -> h.assertTrue(!inFight(PeterHome.find(server), p) && !inFight(ClaireHome.find(server), p), "Not yet: a few seconds in"))
                .thenExecuteAfter(10 + EndArrival.STEP_OUT + 4, () -> {
                    CompanionEntity peter = PeterHome.find(server), claire = ClaireHome.find(server);
                    h.assertTrue(inFight(peter, p) && inFight(claire, p), "Both are in the End, following the fighter: " + peter + ", " + claire);
                    h.assertTrue(peter.distanceTo(p) < 12 && claire.distanceTo(p) < 12, "Beside them (" + peter.distanceTo(p) + ", " + claire.distanceTo(p) + ")");
                    h.assertTrue(EndBattleGameTests.heard(p, PETER) == 1, "Peter says not to fight without them");
                    h.assertTrue(EndBattleGameTests.heard(p, "Peter Petrelli") == 1, "By name, in chat");
                    h.assertTrue(e.seal.partyWeight() > before, "They count toward the party (" + before + " to " + e.seal.partyWeight() + ")");
                })
                .thenExecuteAfter(EndArrival.ANSWER + 4, () -> {
                    h.assertTrue(EndBattleGameTests.heard(p, CLAIRE) == 1 && EndBattleGameTests.heard(p, FOR_PETER) == 0, "Claire answers him, and nobody mourns him");
                    PeterHome.sendHome(server);
                    h.assertTrue(!inFight(PeterHome.find(server), p), "He goes home");
                })
                .thenExecuteAfter(EndArrival.BACK - 20, () -> h.assertTrue(!inFight(PeterHome.find(server), p), "And stays there a while"))
                .thenExecuteAfter(20 + EndArrival.STEP_OUT + 6, () -> {
                    h.assertTrue(inFight(PeterHome.find(server), p) && inFight(ClaireHome.find(server), p), "Then he is back in it");
                    h.assertTrue(EndBattleGameTests.heard(p, PETER) == 1, "Without saying it all again");
                    clean(h, won);
                })
                .thenSucceed();
    }

    @GameTest(template = "rewind_empty", batch = "endgame_66", timeoutTicks = 500)
    public static void claireComesAloneForThePeterTheyLeft(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        boolean won = WayBackData.get(server).won();
        clean(h, won);
        h.runAtTickTime(498, () -> clean(h, won));
        ServerPlayer home = atHome(h);
        WayBackData.get(server).win();
        PeterHome.remember(server, home, false);
        ClaireStory.freeNow(home);
        // Somewhere nobody has loaded.
        ClaireHome.find(server).setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        h.assertTrue(ClaireHome.find(server) == null, "She is loaded nowhere");
        ServerPlayer p = EndBattleGameTests.player(h, 16);
        var e = EndBattleGameTests.fight(h, p);
        EndBattleGameTests.stand(e, p, 20.5, .5);
        h.startSequence()
                .thenExecuteAfter(EndArrival.FIRST + 6, () -> {
                    h.assertTrue(inFight(ClaireHome.find(server), p), "Claire has come: " + ClaireHome.find(server));
                    h.assertTrue(PeterHome.find(server) == null, "And no Peter");
                    h.assertTrue(EndBattleGameTests.heard(p, FOR_PETER) == 1 && EndBattleGameTests.heard(p, "Claire Bennet") == 1, "She says she is doing it for him");
                    // Sent home as Sylar is about to fall: she is there for it.
                    EndBattleGameTests.toSylar(e);
                    ClaireHome.sendHome(server);
                    h.assertTrue(!inFight(ClaireHome.find(server), p), "She is at home");
                    e.startVictory();
                    // (The ending's stand-in plays her from here: endgame/Reckoning.)
                    Reckoning ending = Reckoning.current();
                    h.assertTrue(ending != null && ending.cast == ReckoningGeometry.Cast.CLAIRE && ending.actor(ReckoningGeometry.Who.CLAIRE) != null
                            && ClaireHome.find(server) == null, "And there at his last hit, to face him");
                    clean(h, won);
                })
                .thenSucceed();
    }

    @GameTest(template = "rewind_empty", batch = "endgame_67", timeoutTicks = 500)
    public static void whoIsAlreadyThereIsNotBroughtAgain(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        boolean won = WayBackData.get(server).won();
        clean(h, won);
        h.runAtTickTime(498, () -> clean(h, won));
        // Nobody to come: nobody does.
        ServerPlayer p = EndBattleGameTests.player(h, 16);
        var e = EndBattleGameTests.fight(h, p);
        EndBattleGameTests.stand(e, p, 20.5, .5);
        CompanionEntity[] claire = new CompanionEntity[1];
        h.startSequence()
                .thenExecuteAfter(EndArrival.FIRST + EndArrival.STEP_OUT + 6, () -> {
                    h.assertTrue(PeterHome.find(server) == null && ClaireHome.find(server) == null
                            && EndBattleGameTests.heard(p, "Claire") + EndBattleGameTests.heard(p, "Peter") == 0, "Neither was ever met: neither comes");
                    clean(h, won);
                    // Claire walked in with the party, and Peter was left.
                    PeterHome.remember(server, p, false);
                    ServerPlayer again = EndBattleGameTests.player(h, 16);
                    ClaireStory.freeNow(atHome(h));
                    var second = EndBattleGameTests.fight(h, again);
                    EndBattleGameTests.stand(second, again, 20.5, .5);
                    claire[0] = ClaireHome.bring(again, again.position().add(2, 0, 0));
                })
                .thenExecuteAfter(EndArrival.FIRST + EndArrival.STEP_OUT + 6, () -> {
                    ServerPlayer again = EndBattle.current().party.values().iterator().next();
                    h.assertTrue(ClaireHome.find(server) == claire[0] && inFight(claire[0], again), "She is the Claire who came with them");
                    h.assertTrue(EndBattleGameTests.heard(again, FOR_PETER) == 1, "And she still says who it is for, once");
                    clean(h, won);
                })
                .thenSucceed();
    }

    /** The black hole keeps who it took: neither comes to a later fight, nor to its last hit, and the console says why. */
    @GameTest(template = "rewind_empty", batch = "endgame_69", timeoutTicks = 500)
    public static void whoTheHoleTookDoesNotComeToALaterFight(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        boolean won = WayBackData.get(server).won();
        clean(h, won);
        h.runAtTickTime(498, () -> clean(h, won));
        ServerPlayer home = atHome(h);
        WayBackData.get(server).win();
        PeterHome.summon(home);
        ClaireStory.freeNow(home);
        CompanionEntity peter = PeterHome.find(server), claire = ClaireHome.find(server);
        PeterHome.inScene(peter);
        ClaireHome.inScene(claire);
        PeterHome.crossed(server);
        ClaireHome.crossed(server);
        ServerPlayer p = EndBattleGameTests.player(h, 16);
        var e = EndBattleGameTests.fight(h, p);
        EndBattleGameTests.stand(e, p, 20.5, .5);
        h.startSequence()
                .thenExecuteAfter(EndArrival.FIRST + EndArrival.STEP_OUT + 6, () -> {
                    h.assertTrue(PeterHome.find(server) == null && ClaireHome.find(server) == null, "Neither steps in");
                    h.assertTrue(EndBattleGameTests.heard(p, PETER) + EndBattleGameTests.heard(p, CLAIRE) + EndBattleGameTests.heard(p, "Don't you dare") == 0, "Nor speaks");
                    h.assertTrue(EndArrival.status(server).contains("gone into the black hole"), "The console says why: " + EndArrival.status(server));
                    EndArrival.lastMoment(e);
                    h.assertTrue(PeterHome.find(server) == null && ClaireHome.find(server) == null, "Nor at his last hit");
                    clean(h, won);
                })
                .thenSucceed();
    }

    @GameTest(template = "rewind_empty", batch = "endgame_68", timeoutTicks = 200)
    public static void theyStepOutOnOpenIslandGround(GameTestHelper h) {
        EndBattleGameTests.clean(h);
        try {
            ServerPlayer p = EndBattleGameTests.player(h, 16);
            var e = EndBattleGameTests.fight(h, p);
            int looked = 0;
            // On the ground, high in the air, and on top of a tower, looking every way.
            for (Vec3 at : new Vec3[] {new Vec3(20.5, e.seal.ground(20.5, .5), .5), new Vec3(-14, 110, 9), new Vec3(42, EndGeometry.waveHeight(e.level, 42, 0, 90), 0)})
                for (int yaw = 0; yaw < 360; yaw += 30) {
                    p.moveTo(at.x, at.y, at.z, yaw, 0);
                    Vec3[] spots = EndArrival.spots(e, p, 2);
                    h.assertTrue(spots != null, "Somewhere to stand from " + at + " looking " + yaw);
                    for (Vec3 s : spots) {
                        var box = p.getBoundingBox().move(s.subtract(p.position()));
                        h.assertTrue(e.level.noCollision(p, box) && !e.level.noCollision(p, box.move(0, -.6, 0)), "On open ground: " + s);
                        h.assertTrue(Math.abs(s.y - e.data.floor) <= 9 && EndBattle.inArena(s), "The island's own, not a tower's top: " + s);
                    }
                    h.assertTrue(spots[0].distanceTo(spots[1]) >= 1.4, "Not inside each other");
                    looked++;
                }
            h.assertTrue(looked == 36, "All of them");
        } finally { EndBattleGameTests.clean(h); }
        h.succeed();
    }
}
