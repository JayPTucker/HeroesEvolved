package com.jayptucker.heroesevolved.story.dialogue;

import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * No character speaks in chat (the user, December 19, 2026; story/dialogue/Speech): a line said to a player comes in the
 * dialogue box and the box shuts by itself once read; the next line from the same speaker joins it once the first has
 * typed out; a line from someone else mid-conversation is overheard in chat rather than cutting it off; a line said in
 * the background stays in chat; a line outlives a speaker who folds away while it shows.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class SpeechGameTests {
    /** A test player who keeps the lines the mod sends to their chat (the test runner's own reports aside). */
    private static final class Listener extends FakePlayer {
        final List<Component> heard = new ArrayList<>();

        Listener(ServerLevel level, String name) { super(level, new GameProfile(UUID.randomUUID(), name)); }

        @Override public void sendSystemMessage(Component message) { if (mine()) heard.add(message); }
        @Override public void sendSystemMessage(Component message, boolean overlay) { if (!overlay && mine()) heard.add(message); }

        private static boolean mine() {
            return StackWalker.getInstance().walk(frames -> frames.noneMatch(f -> f.getClassName().equals("net.minecraft.gametest.framework.ReportGameListener")));
        }

        boolean heard(String text) { return heard.stream().anyMatch(c -> c.getString().equals(text)); }
    }

    private static Listener player(GameTestHelper h) {
        Listener p = new Listener(h.getLevel(), "Ana");
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(2, 2, 2))));
        p.setGameMode(GameType.SURVIVAL);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty());
        h.getLevel().addNewPlayer(p);
        return p;
    }

    private static Entity speaker(GameTestHelper h, int x) {
        ArmorStand stand = h.spawn(EntityType.ARMOR_STAND, new BlockPos(x, 2, 4));
        stand.setNoGravity(true);
        return stand;
    }

    private static void cleanup(ServerPlayer p, Entity... speakers) {
        Dialogue.Talk talk = Dialogue.of(p);
        if (talk != null) Dialogue.end(talk);
        if (!p.isRemoved()) p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
        for (Entity s : speakers) if (!s.isRemoved()) s.discard();
    }

    private static final Component NAME = Component.literal("Speaker");

    @GameTest(template = "rewind_empty", batch = "speech", timeoutTicks = 200)
    public static void aLineSaidToAPlayerComesInTheBoxAndShutsByItself(GameTestHelper h) {
        Entity s = speaker(h, 4);
        Listener a = player(h);
        String line = "Evening. Mind the step.";
        Speech.say(s, NAME, 90, line, false, List.of(a));
        Dialogue.Talk talk = Dialogue.of(a);
        h.assertTrue(talk != null && talk.line().equals(line) && a.heard.isEmpty(), "The line is in the box, not chat: " + a.heard);
        h.runAfterDelay(Speech.ticks(line) - 5, () -> h.assertTrue(Dialogue.of(a) == talk, "Still up while it's read"));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(Dialogue.of(a) == null, "Waiting for the box to shut by itself"))
                .thenExecute(() -> {
                    h.assertTrue(a.heard.isEmpty(), "Nothing went to chat: " + a.heard);
                    cleanup(a, s);
                })
                .thenSucceed();
    }

    @GameTest(template = "rewind_empty", batch = "speech", timeoutTicks = 200)
    public static void theNextLineJoinsTheBoxOnceTheFirstHasTypedOut(GameTestHelper h) {
        Entity s = speaker(h, 4);
        Listener a = player(h);
        String one = "First things first.", two = "Then the rest.";
        Speech.say(s, NAME, 90, one, false, List.of(a));
        Speech.say(s, NAME, 90, two, true, List.of(a));
        Dialogue.Talk talk = Dialogue.of(a);
        h.assertTrue(talk != null && talk.line().equals(one) && talk.waiting() == 1, "The second waits behind the first in the same box");
        h.runAfterDelay(DialogueTiming.ticks(one) + Speech.BREATH + 2, () -> {
            h.assertTrue(Dialogue.of(a) == talk && talk.line().equals(two) && talk.shown() == 2,
                    "Once the first has typed out, the second comes up, without waiting out the first's whole time: " + talk.line());
            h.assertTrue(a.heard.isEmpty(), "Nothing in chat");
            cleanup(a, s);
            h.succeed();
        });
    }

    @GameTest(template = "rewind_empty", batch = "speech")
    public static void someoneElseMidConversationIsOverheardInChatAndAnAsideStaysInChat(GameTestHelper h) {
        Entity s = speaker(h, 4), other = speaker(h, 5);
        Listener a = player(h);
        Dialogue.Talk talk = Dialogue.start(a, s, NAME, 90, new Dialogue.Script().say("Listen to me.").say("Carefully."), null);
        Speech.say(other, Component.literal("Other"), 90, "Psst.", false, List.of(a));
        h.assertTrue(Dialogue.of(a) == talk && talk.line().equals("Listen to me.") && talk.waiting() == 1,
                "The conversation goes on untouched: " + talk.line());
        h.assertTrue(a.heard("<Other> Psst."), "The other's line is overheard in chat: " + a.heard);
        Dialogue.end(talk);
        Speech.aside(NAME, "Behind you!", List.of(a));
        h.assertTrue(Dialogue.of(a) == null && a.heard("<Speaker> Behind you!"), "A line in the background stays in chat, with no box");
        cleanup(a, s, other);
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "speech", timeoutTicks = 300)
    public static void anotherSpeakersLineWaitsForTheBoxToBeFree(GameTestHelper h) {
        Entity s = speaker(h, 4), other = speaker(h, 5);
        Listener a = player(h);
        Speech.say(s, NAME, 90, "Mine first.", false, List.of(a));
        Speech.say(other, Component.literal("Other"), 90, "Then mine.", false, List.of(a));
        Dialogue.Talk first = Dialogue.of(a);
        h.assertTrue(first != null && first.line().equals("Mine first.") && Speech.waiting(a) == 1 && a.heard.isEmpty(),
                "The other's line waits its turn, not in chat");
        h.startSequence()
                .thenWaitUntil(() -> {
                    Dialogue.Talk now = Dialogue.of(a);
                    h.assertTrue(first.over() && now != null && now.line().equals("Then mine.") && now.speaker == other,
                            "Waiting for the first box to shut and the other's to open");
                })
                .thenExecute(() -> {
                    h.assertTrue(Speech.waiting(a) == 0 && a.heard.isEmpty(), "Nothing went to chat: " + a.heard);
                    cleanup(a, s, other);
                })
                .thenSucceed();
    }

    @GameTest(template = "rewind_empty", batch = "speech", timeoutTicks = 200)
    public static void aLineOutlivesASpeakerWhoFoldsAwayWhileItShows(GameTestHelper h) {
        Entity s = speaker(h, 4);
        Listener a = player(h);
        String line = "I won't be here when you turn round.";
        Speech.say(s, NAME, 90, line, false, List.of(a));
        Dialogue.Talk talk = Dialogue.of(a);
        s.discard();
        h.runAfterDelay(5, () -> h.assertTrue(Dialogue.of(a) == talk && !talk.over(), "The line stays up after its speaker has gone"));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(talk.over(), "Waiting for it to shut in its own time"))
                .thenExecute(() -> cleanup(a))
                .thenSucceed();
    }
}
