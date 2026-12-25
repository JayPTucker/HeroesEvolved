package com.jayptucker.heroesevolved.story.dialogue;

import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Conversations in the dialogue box with several players: only the leader goes on and answers; the lead can be handed
 * over; anyone else can leave on their own (a chat line says so, and the rest go on); the leader leaving ends it for
 * everyone, so it can be started again. Alone, leaving just ends it, as it always has.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class DialogueGameTests {
    /** A test player who keeps the chat lines they're sent. */
    private static final class Listener extends FakePlayer {
        final List<Component> heard = new ArrayList<>();

        Listener(ServerLevel level, String name) { super(level, new GameProfile(UUID.randomUUID(), name)); }

        @Override public void sendSystemMessage(Component message) { if (!fromTheTestRunner()) heard.add(message); }
        @Override public void sendSystemMessage(Component message, boolean overlay) { if (!overlay && !fromTheTestRunner()) heard.add(message); }

        /**
         * Vanilla tells every player in the level when any test passes or fails ("aloneleavingjustendsit passed! (0ms)"), and
         * these listeners are in the level. When another test in the batch finished during this one, "nothing is said in chat"
         * failed in full runs and passed alone. Only what the mod says counts.
         */
        private static boolean fromTheTestRunner() {
            return StackWalker.getInstance().walk(frames -> frames.anyMatch(f -> f.getClassName().equals(REPORTER)));
        }

        private static final String REPORTER = "net.minecraft.gametest.framework.ReportGameListener";

        /** Whether they were sent a line with this key that names {@code who}. */
        boolean heard(String key, String who) {
            for (Component c : heard)
                if (c.getContents() instanceof TranslatableContents t && t.getKey().equals(key))
                    for (Object arg : t.getArgs()) if (arg instanceof Component a && a.getString().equals(who) || who.equals(arg)) return true;
            return false;
        }

        boolean heardAny() { return !heard.isEmpty(); }

        /** What they were sent, for a failure message. */
        String said() { return heard.stream().map(c -> c.getContents() instanceof TranslatableContents t ? t.getKey() : c.getString()).toList().toString(); }
    }

    private static Listener player(GameTestHelper h, double x, String name) {
        Listener p = new Listener(h.getLevel(), name);
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(2, 2, 2))).add(x, 0, 0));
        p.setGameMode(GameType.SURVIVAL);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty());
        h.getLevel().addNewPlayer(p);
        return p;
    }

    private static Entity speaker(GameTestHelper h) {
        ArmorStand stand = h.spawn(EntityType.ARMOR_STAND, new BlockPos(4, 2, 4));
        stand.setNoGravity(true);
        return stand;
    }

    /** Three lines, a question with two replies, and a last line. */
    private static Dialogue.Script script() {
        return new Dialogue.Script()
                .say("One.")
                .say("Two.")
                .ask("Which?", null, Dialogue.option("This one.", s -> s.say("Good.")), Dialogue.option("That one.", s -> s.say("Fine.")))
                .say("The end.");
    }

    private static void cleanup(GameTestHelper h, Entity speaker, ServerPlayer... players) {
        for (ServerPlayer p : players) {
            Dialogue.Talk talk = Dialogue.of(p);
            if (talk != null) Dialogue.end(talk);
            if (!p.isRemoved()) p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
        }
        if (speaker != null && !speaker.isRemoved()) speaker.discard();
    }

    private static void guarded(GameTestHelper h, Entity speaker, ServerPlayer[] players, Runnable body) {
        try {
            body.run();
        } catch (RuntimeException | AssertionError e) {
            cleanup(h, speaker, players);
            throw e;
        }
    }

    /** Two people talking in one box: the face, the name and the voice change with whoever is speaking, and it still belongs to the first. */
    @GameTest(template = "rewind_empty", batch = "dialogue.voices")
    public static void theBoxShowsWhoeverIsTalking(GameTestHelper h) {
        Entity s = speaker(h);
        ArmorStand t = h.spawn(EntityType.ARMOR_STAND, new BlockPos(5, 2, 4));
        t.setNoGravity(true);
        Listener a = player(h, 0, "Ana");
        guarded(h, s, new ServerPlayer[] {a}, () -> {
            Dialogue.Talk talk = Dialogue.start(a, s, Component.literal("First"), 80, new Dialogue.Script().say("One.")
                    .by(t, Component.literal("Second"), 120).say("Two.").narrate(Component.literal("Nobody says this.")).by(s, Component.literal("First"), 80).say("Three."), null);
            h.assertTrue(DialogueTestSupport.speaking(talk).equals("First/" + s.getId() + "/80") && talk.line().equals("One."), "It begins with who started it");
            h.assertTrue(Dialogue.advance(a) && talk.line().equals("Two.") && DialogueTestSupport.speaking(talk).equals("Second/" + t.getId() + "/120"), "Then somebody else: " + DialogueTestSupport.speaking(talk));
            h.assertTrue(talk.speaker == s && Dialogue.with(s) == talk, "It is still the first one's conversation");
            h.assertTrue(Dialogue.advance(a) && Dialogue.advance(a) && talk.line().equals("Three.") && DialogueTestSupport.speaking(talk).equals("First/" + s.getId() + "/80"), "and back");
        });
        t.discard();
        cleanup(h, s, a);
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "dialogue.lead")
    public static void onlyTheLeaderGoesOnAndAnswers(GameTestHelper h) {
        Entity s = speaker(h);
        Listener a = player(h, 0, "Ana"), b = player(h, 1, "Ben"), c = player(h, 2, "Cal");
        ServerPlayer[] all = {a, b, c};
        guarded(h, s, all, () -> {
            Dialogue.Talk talk = Dialogue.group(a, List.of(a, b, c), s, Component.literal("Speaker"), 0, script(), null);
            h.assertTrue(Dialogue.of(b) == talk && Dialogue.of(c) == talk && talk.player == a, "All three see one box, and Ana leads it");
            String first = talk.line();
            h.assertTrue(!Dialogue.advance(b) && !Dialogue.advance(c) && talk.line().equals(first), "Nobody else can go on");
            Dialogue.reply(b, talk.id, talk.page, Dialogue.CONTINUE);
            h.assertTrue(talk.line().equals(first), "...not from the box either");
            h.assertTrue(Dialogue.advance(a) && talk.line().equals("Two."), "The leader goes on: " + talk.line());
            h.assertTrue(Dialogue.advance(a) && talk.asking(), "...to the question");
            h.assertTrue(!Dialogue.choose(b, 1), "Only the leader picks a reply");
            Dialogue.reply(c, talk.id, talk.page, 1);
            h.assertTrue(talk.asking(), "...not from the box either");
            h.assertTrue(Dialogue.choose(a, 0) && talk.line().equals("Good."), "The leader's pick is answered: " + talk.line());
            h.assertTrue(!a.heardAny() && !b.heardAny() && !c.heardAny(), "Going on says nothing in chat");
            Dialogue.finish(b);
            h.assertTrue(talk.over() && !talk.abandoned() && Dialogue.of(a) == null && Dialogue.of(b) == null, "Clicked to the end, it shuts for all");
        });
        cleanup(h, s, all);
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "dialogue.lead")
    public static void theLeaderHandsTheLeadOver(GameTestHelper h) {
        Entity s = speaker(h);
        Listener a = player(h, 0, "Ana"), b = player(h, 1, "Ben"), c = player(h, 2, "Cal"), outsider = player(h, 3, "Dee");
        ServerPlayer[] all = {a, b, c, outsider};
        guarded(h, s, all, () -> {
            Dialogue.Talk talk = Dialogue.group(a, List.of(b, c), s, Component.literal("Speaker"), 0, script(), null);
            h.assertTrue(!Dialogue.handOff(b, c), "Only the leader can hand the lead over");
            h.assertTrue(!Dialogue.handOff(a, outsider), "...and only to someone in the conversation");
            h.assertTrue(!Dialogue.handOff(a, a), "...who isn't them");
            h.assertTrue(Dialogue.handOff(a, b) && talk.player == b, "Ana hands the lead to Ben");
            h.assertTrue(!Dialogue.advance(a), "Ana can't go on any more");
            h.assertTrue(Dialogue.advance(b) && talk.line().equals("Two."), "Ben can");
            // From the box: by id, for the conversation it's in.
            Dialogue.handOff(b, talk.id + 1, c.getUUID());
            h.assertTrue(talk.player == b, "A hand-over for another conversation is ignored");
            Dialogue.handOff(b, talk.id, c.getUUID());
            h.assertTrue(talk.player == c, "Ben hands it on to Cal from the box");
            Dialogue.advance(c);
            h.assertTrue(!Dialogue.choose(a, 0) && !Dialogue.choose(b, 0) && Dialogue.choose(c, 1), "Cal picks the reply now");
            h.assertTrue(talk.line().equals("Fine."), "...and it's answered: " + talk.line());
        });
        cleanup(h, s, all);
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "dialogue.lead", timeoutTicks = 40)
    public static void othersLeaveOnTheirOwnAndTheRestGoOn(GameTestHelper h) {
        Entity s = speaker(h);
        Listener a = player(h, 0, "Ana"), b = player(h, 1, "Ben"), c = player(h, 2, "Cal"), d = player(h, 3, "Dee");
        ServerPlayer[] all = {a, b, c, d};
        AtomicInteger ended = new AtomicInteger(), again = new AtomicInteger();
        Dialogue.Talk[] talk = new Dialogue.Talk[1];
        guarded(h, s, all, () -> {
            talk[0] = Dialogue.group(a, List.of(b, c, d), s, Component.literal("Speaker"), 0, script(), ended::incrementAndGet)
                    .again(() -> { again.incrementAndGet(); return true; });
            // Escape.
            h.assertTrue(Dialogue.quit(b), "Ben leaves the conversation");
            h.assertTrue(Dialogue.of(b) == null && !talk[0].viewers.contains(b), "...his box shuts");
            h.assertTrue(!talk[0].over() && Dialogue.of(a) == talk[0] && Dialogue.of(c) == talk[0], "...and the others go on");
            h.assertTrue(a.heard("dialogue.heroesevolved.left", "Ben") && c.heard("dialogue.heroesevolved.left", "Ben")
                    && d.heard("dialogue.heroesevolved.left", "Ben"), "A chat line tells everyone Ben left: " + a.heard);
            h.assertTrue(talk[0].notice() != null, "...the same line the box shows");
            h.assertTrue(Dialogue.advance(a), "Ana still leads it");
            // Dying.
            c.setHealth(0);
            // Logging out.
            NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(d));
            h.assertTrue(Dialogue.of(d) == null && a.heard("dialogue.heroesevolved.left", "Dee"), "Dee logs out: the same line");
        });
        h.runAfterDelay(3, () -> guarded(h, s, all, () -> {
            h.assertTrue(Dialogue.of(c) == null && a.heard("dialogue.heroesevolved.left", "Cal"), "Cal dies: out of it, with the same line");
            h.assertTrue(!talk[0].over() && Dialogue.of(a) == talk[0] && talk[0].viewers.size() == 1, "Ana is left in it, alone");
            h.assertTrue(ended.get() == 0 && again.get() == 0, "Nothing ended it");
            h.assertTrue(Dialogue.advance(a), "...and goes on with it");
            Dialogue.quit(a);
            h.assertTrue(talk[0].over() && !talk[0].abandoned() && ended.get() == 1 && again.get() == 0,
                    "Leaving alone just ends it: nobody's left to walk out on");
        }));
        h.runAfterDelay(4, () -> {
            cleanup(h, s, all);
            h.succeed();
        });
    }

    @GameTest(template = "rewind_empty", batch = "dialogue.lead")
    public static void theLeaderLeavingEndsItForEveryoneAndItStartsAgain(GameTestHelper h) {
        Entity s = speaker(h);
        Listener a = player(h, 0, "Ana"), b = player(h, 1, "Ben"), c = player(h, 2, "Cal");
        ServerPlayer[] all = {a, b, c};
        guarded(h, s, all, () -> {
            AtomicInteger ended = new AtomicInteger(), again = new AtomicInteger();
            boolean[] started = {false};
            Dialogue.Script script = new Dialogue.Script().then(() -> started[0] = true).say("One.").say("Two.");
            Dialogue.Talk talk = Dialogue.group(a, List.of(b, c), s, Component.literal("Speaker"), 0, script, ended::incrementAndGet)
                    .again(() -> {
                        // The story puts it back.
                        again.incrementAndGet();
                        started[0] = false;
                        return true;
                    });
            Dialogue.advance(a);
            h.assertTrue(Dialogue.quit(a), "Ana, leading, leaves");
            h.assertTrue(talk.over() && talk.abandoned() && talk.broken(), "It's over, walked out on");
            for (ServerPlayer p : all) h.assertTrue(Dialogue.of(p) == null, p.getGameProfile().getName() + "'s box shuts too");
            h.assertTrue(Dialogue.with(s) == null, "The speaker is free to talk again");
            h.assertTrue(ended.get() == 1 && again.get() == 1 && !started[0], "Its end ran, then the story put it back");
            for (Listener p : List.of(a, b, c))
                h.assertTrue(p.heard("dialogue.heroesevolved.ended_again", "Ana"), "One chat line tells everyone, and how to start over: " + p.heard);
            h.assertTrue(!b.heard("dialogue.heroesevolved.left", "Ana"), "...not a line about leaving as well");

            // Started again, by Ben this time: from the top.
            Dialogue.Talk second = Dialogue.group(b, List.of(a, c), s, Component.literal("Speaker"), 0,
                    new Dialogue.Script().then(() -> started[0] = true).say("One.").say("Two."), null);
            h.assertTrue(!second.over() && Dialogue.with(s) == second && second.player == b && started[0] && second.line().equals("One."),
                    "The group starts it again, from the beginning");

            // The new leader logging out ends it the same way, without promising a restart nobody set up.
            NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(b));
            h.assertTrue(second.over() && second.abandoned() && Dialogue.of(a) == null && Dialogue.of(c) == null,
                    "The leader logging out ends it for everyone");
            h.assertTrue(c.heard("dialogue.heroesevolved.ended", "Ben"), "...and the chat says so: " + c.heard);
        });
        cleanup(h, s, all);
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "dialogue.lead", timeoutTicks = 40)
    public static void theLeaderDyingEndsItForEveryone(GameTestHelper h) {
        Entity s = speaker(h);
        Listener a = player(h, 0, "Ana"), b = player(h, 1, "Ben");
        ServerPlayer[] all = {a, b};
        AtomicInteger again = new AtomicInteger();
        Dialogue.Talk[] talk = new Dialogue.Talk[1];
        guarded(h, s, all, () -> {
            talk[0] = Dialogue.group(a, List.of(b), s, Component.literal("Speaker"), 0, script(), null)
                    .again(() -> { again.incrementAndGet(); return true; });
            a.setHealth(0);
        });
        h.runAfterDelay(3, () -> guarded(h, s, all, () -> {
            h.assertTrue(talk[0].over() && talk[0].abandoned() && Dialogue.of(b) == null && again.get() == 1,
                    "The leader dies: it's over for everyone, to be started again");
            h.assertTrue(b.heard("dialogue.heroesevolved.ended_again", "Ana"), "...and the chat says so");
        }));
        h.runAfterDelay(4, () -> {
            cleanup(h, s, all);
            h.succeed();
        });
    }

    @GameTest(template = "rewind_empty", batch = "dialogue.lead", timeoutTicks = 40)
    public static void aSceneThatTakesEveryoneEndsItQuietly(GameTestHelper h) {
        Entity s = speaker(h);
        Listener a = player(h, 0, "Ana"), b = player(h, 1, "Ben");
        ServerPlayer[] all = {a, b};
        AtomicInteger again = new AtomicInteger();
        Dialogue.Talk[] talk = new Dialogue.Talk[1];
        guarded(h, s, all, () -> {
            talk[0] = Dialogue.group(a, List.of(b), s, Component.literal("Speaker"), 0, script(), null)
                    .again(() -> { again.incrementAndGet(); return true; });
            // Both thrown far off at once (the wave knocks everyone flat the same way).
            for (ServerPlayer p : all) p.setPos(p.position().add(0, 0, 30));
        });
        h.runAfterDelay(3, () -> guarded(h, s, all, () -> {
            h.assertTrue(talk[0].over() && !talk[0].abandoned() && again.get() == 0, "The scene ended it: nobody walked out");
            h.assertTrue(talk[0].broken(), "but nobody heard the end of it either");
            h.assertTrue(!a.heardAny() && !b.heardAny(), "...and nothing is said in chat: " + a.said() + " " + b.said());
        }));
        h.runAfterDelay(4, () -> {
            cleanup(h, s, all);
            h.succeed();
        });
    }

    /** A scene may begin one with somebody well back from who is speaking: they hear all of it, unless they walk off from there. */
    @GameTest(template = "rewind_empty", batch = "dialogue.lead", timeoutTicks = 40)
    public static void whoeverItBeginsWithHearsItFromWhereTheyStand(GameTestHelper h) {
        Entity s = speaker(h);
        Listener a = player(h, 0, "Ana"), b = player(h, 1, "Ben"), c = player(h, 1.5, "Cai");
        ServerPlayer[] all = {a, b, c};
        Dialogue.Talk[] talk = new Dialogue.Talk[1];
        guarded(h, s, all, () -> {
            for (ServerPlayer p : List.of(b, c)) p.setPos(p.position().add(0, 0, Dialogue.REACH + 5));
            talk[0] = Dialogue.group(a, List.of(b, c), s, Component.literal("Speaker"), 0, script(), null);
        });
        h.runAfterDelay(4, () -> guarded(h, s, all, () -> {
            h.assertTrue(talk[0].viewers.size() == 3 && !a.heardAny(), "Nobody drops out for standing where the scene put them: " + talk[0].viewers + a.said());
            c.setPos(c.position().add(0, 0, Dialogue.DRIFT + 3));
        }));
        h.runAfterDelay(8, () -> guarded(h, s, all, () -> h.assertTrue(talk[0].viewers.equals(List.of(a, b)) && !talk[0].over(), "Whoever walks off from there is out of it: " + talk[0].viewers)));
        h.runAfterDelay(9, () -> {
            cleanup(h, s, all);
            h.succeed();
        });
    }

    @GameTest(template = "rewind_empty", batch = "dialogue.lead")
    public static void aloneLeavingJustEndsIt(GameTestHelper h) {
        Entity s = speaker(h);
        Listener a = player(h, 0, "Ana");
        ServerPlayer[] all = {a};
        guarded(h, s, all, () -> {
            AtomicInteger ended = new AtomicInteger(), again = new AtomicInteger();
            Dialogue.Talk talk = Dialogue.start(a, s, Component.literal("Speaker"), 0, script(), ended::incrementAndGet)
                    .again(() -> { again.incrementAndGet(); return true; });
            h.assertTrue(talk.player == a && Dialogue.advance(a), "Alone, you lead it");
            Dialogue.quit(a);
            h.assertTrue(talk.over() && !talk.abandoned() && ended.get() == 1 && again.get() == 0, "Escape ends it, as it always has");
            h.assertTrue(!talk.broken(), "and that is their own choice: they have had it");
            h.assertTrue(!a.heardAny(), "...without a word in chat");
        });
        cleanup(h, s, all);
        h.succeed();
    }

    /** Alone, a conversation that something else ended was never heard to its end: a game that dropped, a death, a speaker gone, another voice. */
    @GameTest(template = "rewind_empty", batch = "dialogue.lead", timeoutTicks = 60)
    public static void aloneLosingItIsNotHavingHeardIt(GameTestHelper h) {
        Entity s = speaker(h), other = speaker(h);
        Listener a = player(h, 0, "Ana");
        ServerPlayer[] all = {a};
        Dialogue.Talk[] talk = new Dialogue.Talk[1];
        guarded(h, s, all, () -> {
            Dialogue.Talk out = Dialogue.start(a, s, Component.literal("Speaker"), 0, script(), null);
            NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(a));
            h.assertTrue(out.over() && out.broken() && !out.abandoned(), "Logged out in the middle of it");
            Dialogue.Talk first = Dialogue.start(a, s, Component.literal("Speaker"), 0, script(), null);
            talk[0] = Dialogue.start(a, other, Component.literal("Other"), 0, script(), null);
            h.assertTrue(first.over() && first.broken() && !talk[0].over(), "Somebody else began talking to them");
            other.discard();
        });
        h.runAfterDelay(3, () -> guarded(h, s, all, () -> {
            h.assertTrue(talk[0].over() && talk[0].broken(), "Whoever was speaking is gone");
            talk[0] = Dialogue.start(a, s, Component.literal("Speaker"), 0, script(), null);
            a.setHealth(0);
        }));
        h.runAfterDelay(6, () -> guarded(h, s, all, () -> {
            h.assertTrue(talk[0].over() && talk[0].broken() && !talk[0].abandoned(), "They died");
            a.setHealth(20);
            Dialogue.Talk whole = Dialogue.start(a, s, Component.literal("Speaker"), 0, new Dialogue.Script().say("One."), null);
            Dialogue.advance(a);
            h.assertTrue(whole.over() && !whole.broken(), "Heard to its end, it is heard");
        }));
        h.runAfterDelay(7, () -> {
            cleanup(h, s, all);
            h.succeed();
        });
    }

    /** A line, then a vote of two replies for {@code ticks}, each with its own answer. */
    private static Dialogue.Script vote(int ticks) {
        return new Dialogue.Script()
                .say("Listen.")
                .vote("Decide.", null, ticks, Dialogue.option("Leave.", t -> t.say("Left.")), Dialogue.option("Take.", t -> t.say("Taken.")));
    }

    @GameTest(template = "rewind_empty", batch = "dialogue.vote")
    public static void everyoneVotesMostVotesWinAndATieGoesToTheLeader(GameTestHelper h) {
        Entity s = speaker(h);
        Listener a = player(h, 0, "Ana"), b = player(h, 1, "Ben"), c = player(h, 2, "Cal");
        ServerPlayer[] all = {a, b, c};
        guarded(h, s, all, () -> {
            Dialogue.Talk talk = Dialogue.group(a, List.of(a, b, c), s, Component.literal("Speaker"), 0, vote(400), null);
            h.assertTrue(Dialogue.advance(a) && talk.voting(), "The leader goes on to the vote");
            h.assertTrue(!Dialogue.advance(a), "Nobody clicks past a vote");
            // Everyone votes, not only the leader; a vote can change until it's settled.
            h.assertTrue(Dialogue.choose(b, 0) && Dialogue.choose(b, 1) && talk.tally()[1] == 1 && talk.tally()[0] == 0,
                    "Ben votes, and changes his mind: " + java.util.Arrays.toString(talk.tally()));
            Dialogue.reply(c, talk.id, talk.page, 1);
            h.assertTrue(talk.voting() && talk.tally()[1] == 2, "Cal votes from the box, and it waits for Ana");
            h.assertTrue(Dialogue.choose(a, 0) && !talk.voting() && talk.decided() == 1 && talk.line().equals("Taken."),
                    "Two to one: most votes win, whatever the leader picked: " + talk.line());
            Dialogue.end(talk);

            Dialogue.Talk tie = Dialogue.group(a, List.of(a, b), s, Component.literal("Speaker"), 0, vote(400), null);
            Dialogue.advance(a);
            Dialogue.choose(b, 1);
            Dialogue.choose(a, 0);
            h.assertTrue(tie.decided() == 0 && tie.line().equals("Left."), "One each: the tie goes to the leader's pick: " + tie.line());
            Dialogue.end(tie);

            Dialogue.Talk left = Dialogue.group(a, List.of(a, b, c), s, Component.literal("Speaker"), 0, vote(400), null);
            Dialogue.advance(a);
            Dialogue.choose(a, 1);
            Dialogue.choose(b, 0);
            h.assertTrue(left.voting(), "Waiting for Cal");
            Dialogue.quit(c);
            h.assertTrue(!left.voting() && left.decided() == 1, "Cal walks out: the two left have voted, one each, and the leader's pick wins");
            h.assertTrue(!a.heard.stream().anyMatch(m -> m.getString().contains("vote")), "Voting says nothing in chat");
        });
        cleanup(h, s, all);
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "dialogue.vote", timeoutTicks = 80)
    public static void aVoteSettlesWhenItsTimeIsUp(GameTestHelper h) {
        Entity s = speaker(h);
        Listener a = player(h, 0, "Ana"), b = player(h, 1, "Ben");
        ServerPlayer[] all = {a, b};
        Dialogue.Talk[] talk = new Dialogue.Talk[1];
        guarded(h, s, all, () -> {
            talk[0] = Dialogue.group(a, List.of(a, b), s, Component.literal("Speaker"), 0, vote(20), null);
            Dialogue.advance(a);
            Dialogue.choose(b, 1);
            h.assertTrue(talk[0].voting(), "Ana hasn't voted");
        });
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(!talk[0].voting(), "Waiting for the time to run out"))
                .thenExecute(() -> {
                    h.assertTrue(talk[0].decided() == 1 && talk[0].line().equals("Taken."), "Time's up: Ben's one vote wins: " + talk[0].line());
                    cleanup(h, s, all);
                })
                .thenSucceed();
    }
}
