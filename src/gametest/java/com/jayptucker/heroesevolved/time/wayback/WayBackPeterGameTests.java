package com.jayptucker.heroesevolved.time.wayback;

import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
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
 * lies in the road; only the holder's touch brings him in; he talks with the holder leading; everyone votes in the box;
 * taken, he comes home following the Space-Time owner; left (a tie goes to the holder), he gives his last words and the
 * dust sends everyone home.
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

    /** Clicks the talk on as its leader until the vote. */
    private static void toTheVote(GameTestHelper h, ServerPlayer lead) {
        for (int guard = 0; guard < 40; guard++) {
            Dialogue.Talk talk = Dialogue.of(lead);
            check(h, talk != null, "The talk is still going");
            if (talk.voting()) return;
            if (talk.asking()) Dialogue.choose(lead, 0);
            else Dialogue.advance(lead);
        }
        throw new AssertionError("Never reached the vote");
    }

    /** Sylar beaten (the console pins him), and the scene waiting for the holder's touch. */
    private static net.minecraft.gametest.framework.GameTestSequence toPeter(GameTestHelper h, FakePlayer[] owner, FakePlayer[] friend,
                                                                           String name, int timeout) {
        MinecraftServer server = h.getLevel().getServer();
        h.runAtTickTime(timeout - 3, () -> PeterHome.reset(server));
        return FrozenCityGameTests.toTheStab(h, owner, friend, name, timeout)
                .thenExecute(() -> {
                    PeterHome.reset(server);
                    check(h, FrozenCityFight.pinNow().startsWith("Sylar is down to one hit"), "The console pins him");
                })
                .thenWaitUntil(() -> check(h, WayBackPeter.running(), "Waiting for him to fold away"))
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
                    toTheVote(h, owner[0]);
                });
    }

    @GameTest(template = "rewind_empty", batch = "wayback.peter.take", timeoutTicks = 2400)
    public static void takenPeterComesHomeFollowingTheSpaceTimeOwner(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer[] owner = new FakePlayer[1], friend = new FakePlayer[1];
        toPeter(h, owner, friend, "wp-take", 2400)
                .thenExecute(() -> {
                    Dialogue.Talk talk = WayBackPeter.talk();
                    check(h, talk != null && talk.voting() && talk.line().startsWith("Then decide"), "Everyone votes: " + (talk == null ? "no talk; " + WayBackPeter.stage() + "; " + WayBack.status(server) : talk.line()));
                    check(h, Dialogue.choose(friend[0], 1) && talk.voting(), "The friend votes to take him; the holder hasn't voted");
                    check(h, Dialogue.choose(owner[0], 1) && talk.decided() == 1, "Both: Take Peter with you");
                    Dialogue.finish(owner[0]);
                })
                .thenWaitUntil(() -> check(h, !WayBack.running(), "Waiting to go home"))
                .thenExecute(() -> {
                    check(h, !TimeIntroService.isCity(owner[0].level()), "Home");
                    PeterData data = PeterData.get(server);
                    CompanionEntity c = PeterHome.find(server);
                    check(h, data.fate() == PeterData.Fate.TAKEN && c != null, "Peter came home");
                    check(h, c.distanceTo(owner[0]) < 4, "Beside the Space-Time owner: " + c.distanceTo(owner[0]));
                    check(h, owner[0].getUUID().equals(c.leader()) && c.order() == CompanionEntity.Order.FOLLOW, "Following them first");
                    check(h, c.savers().contains(owner[0].getUUID()) && c.savers().contains(friend[0].getUUID()), "Both took him");
                    check(h, c.landing() > 0, "He goes down as they land");
                    check(h, PeterHome.status(server).startsWith("Taken home"), "The console says so: " + PeterHome.status(server));
                    PeterHome.reset(server);
                    FrozenCityGameTests.cleanUp(server, owner[0], friend[0]);
                })
                .thenSucceed();
    }

    /**
     * The vote stands even if the box shuts before his last lines run out (December 2026 review: the ending ran only on
     * the last page, so the leader pressing Escape after the vote left the scene stuck, nothing draining and nobody able
     * to touch him). Taken: the leader leaves straight after the vote, and everyone still goes home with Peter.
     */
    @GameTest(template = "rewind_empty", batch = "wayback.peter.quit", timeoutTicks = 2400)
    public static void leavingTheBoxAfterTheVoteStillTakesPeterHome(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer[] owner = new FakePlayer[1], friend = new FakePlayer[1];
        toPeter(h, owner, friend, "wp-quit", 2400)
                .thenExecute(() -> {
                    Dialogue.Talk talk = WayBackPeter.talk();
                    check(h, talk != null && talk.voting(), "At the vote");
                    Dialogue.choose(friend[0], 1);
                    Dialogue.choose(owner[0], 1);
                    check(h, talk.decided() == 1 && WayBackPeter.stage() == WayBackPeter.Stage.DECIDED, "Taken, decided: " + talk.line());
                    check(h, Dialogue.quit(owner[0]) && talk.over(), "The leader shuts the box before he finishes");
                })
                .thenWaitUntil(() -> check(h, !WayBack.running(), "Waiting to go home"))
                .thenExecute(() -> {
                    check(h, !TimeIntroService.isCity(owner[0].level()) && !TimeIntroService.isCity(friend[0].level()), "Everyone is home");
                    check(h, PeterData.get(server).fate() == PeterData.Fate.TAKEN && PeterHome.find(server) != null, "Peter came home with them");
                    check(h, WayBackData.get(server).won(), "and the moment is finished");
                    PeterHome.reset(server);
                    WayBackData.get(server).reset();
                    FrozenCityGameTests.cleanUp(server, owner[0], friend[0]);
                })
                .thenSucceed();
    }

    /** As above, left: everyone walks out of the box during his last words, and the holder still lets go. */
    @GameTest(template = "rewind_empty", batch = "wayback.peter.walkoff", timeoutTicks = 2400)
    public static void walkingOffDuringHisLastWordsStillLetsHimGo(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer[] owner = new FakePlayer[1], friend = new FakePlayer[1];
        toPeter(h, owner, friend, "wp-walkoff", 2400)
                .thenExecute(() -> {
                    Dialogue.Talk talk = WayBackPeter.talk();
                    check(h, talk != null && talk.voting(), "At the vote");
                    Dialogue.choose(friend[0], 0);
                    Dialogue.choose(owner[0], 0);
                    check(h, talk.decided() == 0 && talk.line().startsWith("Okay. Okay."), "Left: " + talk.line());
                    // Both walk off past the talk's reach: the box breaks off for everyone.
                    StoryActorEntity peter = WayBackPeter.peter();
                    owner[0].moveTo(peter.getX() - 14, owner[0].getY(), peter.getZ() + 14);
                    friend[0].moveTo(peter.getX() - 15, friend[0].getY(), peter.getZ() + 15);
                })
                .thenWaitUntil(() -> check(h, WayBackPeter.talk() == null || WayBackPeter.talk().over(), "Waiting for the box to break off"))
                .thenExecute(() -> check(h, WayBackHold.status().startsWith("the hold is let go") || !WayBack.running(),
                        "The holder lets go anyway: " + WayBackHold.status()))
                .thenWaitUntil(() -> check(h, !WayBack.running(), "Waiting for the dust to send everyone home"))
                .thenExecute(() -> {
                    check(h, PeterData.get(server).fate() == PeterData.Fate.LEFT && PeterHome.find(server) == null, "He stayed, as he asked");
                    PeterHome.reset(server);
                    WayBackData.get(server).reset();
                    FrozenCityGameTests.cleanUp(server, owner[0], friend[0]);
                })
                .thenSucceed();
    }

    /**
     * The vote is in and the trip is cut short during his last words, as it is when the holder logs out or the server stops
     * ({@code WayBack.home(server, false)}): it was won all the same. The win used to be thrown away with Peter already left,
     * and Sylar had to be beaten again.
     */
    @GameTest(template = "rewind_empty", batch = "wayback.peter.cutshort", timeoutTicks = 2400)
    public static void aTripCutShortDuringHisLastWordsIsStillWon(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer[] owner = new FakePlayer[1], friend = new FakePlayer[1];
        toPeter(h, owner, friend, "wp-cut", 2400)
                .thenExecute(() -> {
                    Dialogue.Talk talk = WayBackPeter.talk();
                    check(h, talk != null && talk.voting() && WayBackPeter.settled() == null, "At the vote, and nothing is settled");
                    Dialogue.choose(friend[0], 0);
                    Dialogue.choose(owner[0], 0);
                    check(h, talk.decided() == 0 && WayBackPeter.stage() == WayBackPeter.Stage.DECIDED && !talk.over(), "Left, and he is still talking");
                    WayBack.home(server, false);
                    check(h, !WayBack.running() && !WayBackPeter.running(), "Everyone is home at once");
                    check(h, WayBackData.get(server).won(), "and the moment is finished: nobody has to beat him again");
                    check(h, PeterData.get(server).fate() == PeterData.Fate.LEFT && PeterHome.find(server) == null, "He stayed, as he asked");
                    PeterHome.reset(server);
                    WayBackData.get(server).reset();
                    FrozenCityGameTests.cleanUp(server, owner[0], friend[0]);
                })
                .thenSucceed();
    }

    @GameTest(template = "rewind_empty", batch = "wayback.peter.leave", timeoutTicks = 2400)
    public static void aTieGoesToTheHolderAndLeftPeterGivesHisLastWords(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        FakePlayer[] owner = new FakePlayer[1], friend = new FakePlayer[1];
        toPeter(h, owner, friend, "wp-leave", 2400)
                .thenExecute(() -> {
                    Dialogue.Talk talk = WayBackPeter.talk();
                    check(h, talk != null && talk.voting(), "At the vote");
                    Dialogue.choose(friend[0], 1);
                    Dialogue.choose(owner[0], 0);
                    check(h, talk.decided() == 0 && talk.line().startsWith("Okay. Okay."), "One each: the holder's pick, Let Peter die: " + talk.line());
                    boolean claire = false;
                    for (int guard = 0; guard < 12 && !talk.over(); guard++) {
                        if (talk.line().contains("room made of bones")) claire = true;
                        Dialogue.advance(owner[0]);
                    }
                    check(h, claire, "His last words tell them where Claire is");
                    check(h, WayBackHold.status().startsWith("the hold is let go"), "The holder lets go: " + WayBackHold.status());
                })
                .thenWaitUntil(() -> check(h, !WayBack.running(), "Waiting for the dust to send everyone home"))
                .thenExecute(() -> {
                    check(h, !TimeIntroService.isCity(owner[0].level()) && !TimeIntroService.isCity(friend[0].level()), "Everyone is home");
                    check(h, PeterData.get(server).fate() == PeterData.Fate.LEFT && PeterHome.find(server) == null, "He stayed, as he asked");
                    PeterHome.reset(server);
                    FrozenCityGameTests.cleanUp(server, owner[0], friend[0]);
                })
                .thenSucceed();
    }
}
