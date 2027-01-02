package com.jayptucker.heroesevolved.time.wayback;

import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.journal.Objectives;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.claire.ClaireData;
import com.jayptucker.heroesevolved.story.companion.CompanionEntity;
import com.jayptucker.heroesevolved.story.companion.PeterData;
import com.jayptucker.heroesevolved.story.companion.PeterHome;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.sylar.FrozenCityFight;
import com.jayptucker.heroesevolved.story.sylar.FrozenCityGameTests;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The way back's Peter scene (time/wayback/WayBackPeter): Sylar beaten folds away and the hold stops draining; Peter
 * lies in the road; only the holder's touch brings him in; he talks with the holder leading and takes their hand; and he
 * comes home following the Space-Time owner, however the trip ends. There is no choice in it.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class WayBackPeterGameTests {
    /** A check that also logs its failure: a sequence reports only its last one, and a failed step is retried. */
    private static void check(GameTestHelper h, boolean ok, String message) {
        if (!ok) com.jayptucker.heroesevolved.HeroesEvolved.LOGGER.warn("WayBackPeterGameTests: " + message);
        h.assertTrue(ok, message);
    }

    private static void use(ServerPlayer p, StoryActorEntity peter) {
        NeoForge.EVENT_BUS.post(new PlayerInteractEvent.EntityInteract(p, InteractionHand.MAIN_HAND, peter));
    }

    /** Clicks the talk on as its leader until his last question. */
    private static void toTheHand(GameTestHelper h, ServerPlayer lead) {
        for (int guard = 0; guard < 40; guard++) {
            Dialogue.Talk talk = Dialogue.of(lead);
            check(h, talk != null, "The talk is still going");
            if (talk.asking() && talk.line().startsWith("I still think")) return;
            if (talk.asking()) Dialogue.choose(lead, 0);
            else Dialogue.advance(lead);
        }
        throw new AssertionError("Never reached his last question");
    }

    /** Sylar beaten (the console pins him) and gone, and Peter in the road. */
    private static net.minecraft.gametest.framework.GameTestSequence toSylarsFall(GameTestHelper h, FakePlayer[] owner, FakePlayer[] friend,
                                                                           String name, int timeout) {
        MinecraftServer server = h.getLevel().getServer();
        return FrozenCityGameTests.toTheStab(h, owner, friend, name, timeout)
                .thenExecute(() -> {
                    PeterHome.reset(server);
                    check(h, FrozenCityFight.pinNow().startsWith("Sylar is down to one hit"), "The console pins him");
                })
                .thenWaitUntil(() -> check(h, WayBackPeter.running(), "Waiting for him to fold away"));
    }

    /** On from {@link #toSylarsFall}: the holder's touch, and his talk as far as his last question. */
    private static net.minecraft.gametest.framework.GameTestSequence toPeter(GameTestHelper h, FakePlayer[] owner, FakePlayer[] friend,
                                                                           String name, int timeout) {
        MinecraftServer server = h.getLevel().getServer();
        return toSylarsFall(h, owner, friend, name, timeout)
                .thenExecute(() -> {
                    StoryActorEntity peter = WayBackPeter.peter();
                    check(h, peter != null && peter.role() == StoryActorEntity.Role.PETER_WORN && peter.pose() == StoryActorEntity.Pose.DEAD,
                            "Peter lies in the road");
                    check(h, !FrozenCityFight.running() && FrozenCityFight.sylar() == null, "Sylar is gone");
                    check(h, WayBackHold.calmed() && WayBackHold.holding(owner[0]), "The holder still holds it, calm now");
                    check(h, peter.position().distanceTo(WayBackPeter.spot((net.minecraft.server.level.ServerLevel) peter.level())) < 0.1,
                            "Where the film had him");
                    check(h, WayBack.status(server).contains("going to Peter"), "The console says so: " + WayBack.status(server));
                    PlayerEnergyService.spend(owner[0], Math.max(0, PlayerEnergyService.getStamina(owner[0]) - PlayerEnergyService.getMaximumEnergy(owner[0]) / 2.0));
                })
                .thenIdle(30)
                .thenExecute(() -> {
                    double half = PlayerEnergyService.getMaximumEnergy(owner[0]) / 2;
                    check(h, Math.abs(PlayerEnergyService.getStamina(owner[0]) - half) < 0.5,
                            "Nothing drains, and nothing comes back until home: " + PlayerEnergyService.getStamina(owner[0]) + " of " + half * 2);
                    StoryActorEntity peter = WayBackPeter.peter();
                    friend[0].moveTo(peter.getX() + 1, peter.getY(), peter.getZ());
                    use(friend[0], peter);
                    check(h, WayBackPeter.stage() == WayBackPeter.Stage.GOING && Dialogue.of(friend[0]) == null,
                            "Only the holder's touch brings him in");
                    use(owner[0], peter);
                    Dialogue.Talk talk = WayBackPeter.talk();
                    check(h, talk != null && !talk.over(), "The touch starts the talk: stage " + WayBackPeter.stage() + ", owner " + owner[0].position()
                            + " (" + owner[0].distanceTo(peter) + " away), friend " + friend[0].distanceTo(peter) + " away, Peter " + peter.position()
                            + " in the dust: " + WayBackDust.inside(peter.position(), 0) + ", owner in the dust: " + WayBackDust.inside(owner[0].position(), 0));
                    check(h, WayBackPeter.stage() == WayBackPeter.Stage.TALKING && talk != null && talk.player == owner[0]
                            && talk.viewers.contains(friend[0]), "The holder's touch: he talks to both, and the holder leads");
                    check(h, peter.pose() == StoryActorEntity.Pose.KNEEL, "He's up on one knee");
                    check(h, owner[0].distanceTo(peter) <= WayBackPeter.GATHER + 0.5 && friend[0].distanceTo(peter) <= WayBackPeter.GATHER + 0.5,
                            "Everyone is drawn in round him to hear him");
                    check(h, !WayBackDust.inside(owner[0].position(), 0) && !WayBackDust.inside(friend[0].position(), 0),
                            "Nobody is set down in the burning dust");
                    check(h, !Dialogue.advance(friend[0]), "Only the holder goes on");
                    toTheHand(h, owner[0]);
                });
    }

    /** Clicks him through taking the holder's hand. */
    private static void takeHisHand(GameTestHelper h, FakePlayer owner) {
        Dialogue.Talk talk = WayBackPeter.talk();
        check(h, talk != null && talk.asking() && !talk.voting() && talk.line().startsWith("I still think you should leave me here"),
                "He asks to be left, and there is no vote: " + (talk == null ? "no talk; " + WayBackPeter.stage() + "; " + WayBack.status(owner.server) : talk.line()));
        check(h, !Dialogue.choose(owner, 1), "One answer: nobody leaves him here");
        check(h, Dialogue.choose(owner, 0) && talk.line().startsWith("...Okay."), "He takes the hand: " + talk.line());
        check(h, WayBackPeter.stage() == WayBackPeter.Stage.TAKEN, "Taken: " + WayBackPeter.stage());
    }

    /** Everyone is home with Peter, and the moment is finished; then the world as it was. */
    private static void homeWithPeter(GameTestHelper h, FakePlayer owner, FakePlayer friend) {
        MinecraftServer server = owner.server;
        check(h, !TimeIntroService.isCity(owner.level()) && !TimeIntroService.isCity(friend.level()), "Everyone is home");
        check(h, WayBackData.get(server).won(), "The moment is finished: nobody has to beat him again");
        CompanionEntity c = PeterHome.find(server);
        check(h, PeterData.get(server).fate() == PeterData.Fate.TAKEN && c != null, "Peter came home: " + PeterHome.status(server));
        check(h, c.distanceTo(owner) < 4, "Beside the Space-Time owner: " + c.distanceTo(owner));
        check(h, owner.getUUID().equals(c.leader()) && c.order() == CompanionEntity.Order.FOLLOW, "Following them first");
        check(h, c.savers().contains(owner.getUUID()) && c.savers().contains(friend.getUUID()), "Both took him");
        check(h, c.landing() > 0, "He goes down as they land");
        check(h, PeterHome.status(server).startsWith("Taken home"), "The console says so: " + PeterHome.status(server));
        check(h, Objectives.progress(owner).done().contains(Objectives.WAY_BACK) && Objectives.progress(friend).done().contains(Objectives.WAY_BACK),
                "Their objectives mark it for both");
        check(h, ClaireData.get(server).stage() == ClaireData.Stage.CALLING, "And Claire's call is on its way");
        FrozenCityGameTests.cleanUp(server, owner, friend);
    }

    @GameTest(template = "rewind_empty", batch = "wayback.peter.take", timeoutTicks = 2400)
    public static void takenPeterComesHomeFollowingTheSpaceTimeOwner(GameTestHelper h) {
        FakePlayer[] owner = new FakePlayer[1], friend = new FakePlayer[1];
        toPeter(h, owner, friend, "wp-take", 2400)
                .thenExecute(() -> {
                    takeHisHand(h, owner[0]);
                    Dialogue.finish(owner[0]);
                })
                .thenWaitUntil(() -> check(h, !WayBack.running(), "Waiting to go home"))
                .thenExecute(() -> homeWithPeter(h, owner[0], friend[0]))
                .thenSucceed();
    }

    /**
     * He goes home with them even if the box shuts before his last line runs out (December 2026 review: the ending ran
     * only on the last page, so the leader pressing Escape left the scene stuck, nothing draining and nobody able to
     * touch him).
     */
    @GameTest(template = "rewind_empty", batch = "wayback.peter.quit", timeoutTicks = 2400)
    public static void leavingTheBoxAfterTakingHisHandStillTakesPeterHome(GameTestHelper h) {
        FakePlayer[] owner = new FakePlayer[1], friend = new FakePlayer[1];
        toPeter(h, owner, friend, "wp-quit", 2400)
                .thenExecute(() -> {
                    takeHisHand(h, owner[0]);
                    Dialogue.Talk talk = WayBackPeter.talk();
                    check(h, Dialogue.quit(owner[0]) && talk.over(), "The leader shuts the box before he finishes");
                })
                .thenWaitUntil(() -> check(h, !WayBack.running(), "Waiting to go home"))
                .thenExecute(() -> homeWithPeter(h, owner[0], friend[0]))
                .thenSucceed();
    }

    /** Walked out of before he takes the hand, he waits on his knees, and the holder's touch starts the talk again. */
    @GameTest(template = "rewind_empty", batch = "wayback.peter.walkoff", timeoutTicks = 2400)
    public static void walkingOffBeforeHisHandHeWaitsToBeTalkedToAgain(GameTestHelper h) {
        FakePlayer[] owner = new FakePlayer[1], friend = new FakePlayer[1];
        toPeter(h, owner, friend, "wp-walkoff", 2400)
                .thenExecute(() -> {
                    // Both walk off past the talk's reach: the box breaks off for everyone.
                    StoryActorEntity peter = WayBackPeter.peter();
                    owner[0].moveTo(peter.getX() - 14, owner[0].getY(), peter.getZ() + 14);
                    friend[0].moveTo(peter.getX() - 15, friend[0].getY(), peter.getZ() + 15);
                })
                .thenWaitUntil(() -> check(h, WayBackPeter.stage() == WayBackPeter.Stage.GOING, "Waiting for the box to break off"))
                .thenExecute(() -> {
                    check(h, WayBack.running() && WayBackPeter.running(), "Nobody goes home without him");
                    check(h, WayBackPeter.touch(owner[0]), "He can be talked to again");
                    toTheHand(h, owner[0]);
                    takeHisHand(h, owner[0]);
                    Dialogue.finish(owner[0]);
                })
                .thenWaitUntil(() -> check(h, !WayBack.running(), "Waiting to go home"))
                .thenExecute(() -> homeWithPeter(h, owner[0], friend[0]))
                .thenSucceed();
    }

    /**
     * With Sylar beaten the trip is won, whoever has reached Peter (the user, December 23, 2026: "I want to make it to
     * where we save peter regardless after the first sylar fight"). The sword won't go home without him, the hold can't
     * be lost, and a trip cut short, as it is when the holder logs out or the server stops, brings him all the same: a
     * win used to be thrown away with Peter still in the road, and Sylar had to be beaten again.
     */
    @GameTest(template = "rewind_empty", batch = "wayback.peter.cutshort", timeoutTicks = 2400)
    public static void onceSylarIsBeatenPeterIsSavedHoweverTheTripEnds(GameTestHelper h) {
        FakePlayer[] owner = new FakePlayer[1], friend = new FakePlayer[1];
        toSylarsFall(h, owner, friend, "wp-cut", 2400)
                .thenExecute(() -> {
                    check(h, WayBackPeter.stage() == WayBackPeter.Stage.GOING && WayBackPeter.talk() == null, "Nobody has reached Peter");
                    check(h, WayBack.peterFirst(), "The sword won't take them home without him");
                    WayBackHold.lose(owner[0].server);
                    check(h, !WayBackHold.lost(), "Nothing loses the hold now");
                    check(h, WayBack.lose(owner[0].server).startsWith("Sylar is beaten"), "And the console says why");
                    WayBack.home(owner[0].server, false);
                    check(h, !WayBack.running() && !WayBackPeter.running(), "Everyone is home at once");
                    homeWithPeter(h, owner[0], friend[0]);
                })
                .thenSucceed();
    }
}
