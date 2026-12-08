package com.jayptucker.heroesevolved.story.sylar;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

import static com.jayptucker.heroesevolved.story.sylar.SylarCollectionGameTests.*;

/**
 * "Too fast" ({@link SylarDrain}): once a player first passes Power Level 6 he sets a time in their own active play,
 * waits until they are alone, lifts them, talks (naming the others), drains them back to 6, and never comes again.
 *
 * <p>Uses {@link SylarCollectionGameTests}' players and reset. One drain at a time server-wide, so each test has its
 * own batch.</p>
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class SylarDrainGameTests {
    private SylarDrainGameTests() {}

    private static void quietReset(GameTestHelper helper) {
        SylarDrain.clear();
        SylarSightings.reset();
        SylarDuel.reset();
        reset(helper);
    }

    /** At the keys and calm: what {@link SylarStalk#quiet} asks of a real player (a fake one is never ticked). */
    private static void calm(ServerPlayer p) {
        p.tickCount = 10_000;
        p.setOnGround(true);
    }

    @GameTest(template = "rewind_empty", batch = "sylar.drain", timeoutTicks = 600)
    public static void heWaitsForTheirTimeAndForThemToBeAloneThenDrainsThemToSixOnce(GameTestHelper helper) {
        quietReset(helper);
        ServerPlayer player = player(helper, ModAbilities.QUAKE_ID, 4, "drain-fast");
        ServerPlayer friend = player(helper, ModAbilities.PYROKINESIS_ID, 7, "drain-friend");
        var server = helper.getLevel().getServer();
        SylarData data;
        try {
            helper.assertTrue(helper.getLevel().dimension() == Level.OVERWORLD, "He only walks the Overworld: tests must run there");
            helper.assertTrue(SylarDrain.to() == 6, "The default: back down to Level 6");
            data = wake(helper, player);
            SylarStory.out(server);
            PlayerProgressionService.setPowerLevel(player, 9);
            PlayerProgressionService.setPowerLevel(friend, 5);
            calm(player); calm(friend);
            // Passing the Level sets a time in their own active play, not at once.
            SylarDrain.schedule(server, data);
            long active = PlayerProgressionService.getData(player).activeTicks();
            SylarData.Drain d = data.drainOrNull(player.getUUID());
            int min = HeroesEvolvedConfig.COMMON.sylarDrainMinMinutes.get(), max = HeroesEvolvedConfig.COMMON.sylarDrainMaxMinutes.get();
            helper.assertTrue(d != null && !d.done && d.due >= active + min * 1200L && d.due <= active + max * 1200L && !SylarDrain.running(),
                    "He comes " + min + " to " + max + " active minutes after they pass it: " + (d == null ? "no record" : (d.due - active) / 1200 + " minutes"));
            helper.assertTrue(data.drainOrNull(friend.getUUID()) == null, "Nobody at Level 6 or below is on his mind");
            // Due, but not alone: he waits.
            SylarDrain.dueNow(player);
            SylarDrain.schedule(server, data);
            helper.assertTrue(!SylarDrain.alone(player) && !SylarDrain.running(), "Someone within 64 blocks: he waits");
            // He names the others: the friend isn't there yet.
            helper.assertTrue(SylarDrain.others(server, player, 6).stream().anyMatch(l -> l.contains("drain-friend") && l.contains("not yet")),
                    "Below the Level: 'not yet': " + SylarDrain.others(server, player, 6));
            PlayerProgressionService.setPowerLevel(friend, 8);
            helper.assertTrue(SylarDrain.others(server, player, 6).stream().anyMatch(l -> l.contains("drain-friend") && l.contains("next")),
                    "Past the Level: 'next': " + SylarDrain.others(server, player, 6));
            PlayerProgressionService.setPowerLevel(friend, 5);
            remove(friend);
            // Alone now: he comes.
            SylarDrain.dueNow(player);
            SylarDrain.schedule(server, data);
            helper.assertTrue(SylarDrain.running() && SylarDrain.actor() != null && SylarDrain.actor().actor(), "Alone and due: he comes");
            helper.assertTrue(!SylarStalk.show(player, SylarStalk.Kind.WHISPER).startsWith("Started"), "Nothing else of his starts while he's here");
        } catch (RuntimeException | AssertionError error) { quietReset(helper); remove(player, friend); throw error; }
        SylarData d = data;
        helper.startSequence()
                .thenExecuteAfter(SylarGrip.ARRIVE + 4, guard(() -> {
                    helper.assertTrue(SylarDrain.held(player), "His hand comes up: they're held");
                    helper.assertTrue(!PowerRules.canAct(player), "Held, their powers don't answer");
                    helper.assertTrue(!player.hurt(player.damageSources().generic(), 5), "Nothing hurts them while he holds them");
                }))
                .thenExecuteAfter(SylarDrain.TALK_AT - SylarGrip.ARRIVE, guard(() -> {
                    Dialogue.Talk talk = Dialogue.of(player);
                    helper.assertTrue(talk != null && talk.line().startsWith("Shh"), "He talks, face to face: " + (talk == null ? "no talk" : talk.line()));
                    helper.assertTrue(PlayerProgressionService.getPowerLevel(player) == 9, "Nothing is taken while he talks");
                    // Click through it: the first reply, then "This should slow you down" starts the drain.
                    Dialogue.finish(player);
                    helper.assertTrue(SylarDrain.describe().endsWith("(draining)"), "The drain begins: " + SylarDrain.describe());
                }))
                .thenExecuteAfter(SylarGrip.DRAIN + 4, guard(() -> {
                    SylarData.Drain r = d.drainOrNull(player.getUUID());
                    helper.assertTrue(PlayerProgressionService.getPowerLevel(player) == 6, "Back to Level 6: " + PlayerProgressionService.getPowerLevel(player));
                    helper.assertTrue(r != null && r.done && r.from == 9, "Recorded once, from Level 9");
                    helper.assertTrue(!SylarDrain.held(player), "He lets go");
                }))
                .thenExecuteAfter(40, guard(() -> {
                    try {
                        helper.assertTrue(!SylarDrain.running(), "He folds away");
                        // Climb back past it: he never comes again.
                        PlayerProgressionService.setPowerLevel(player, 9);
                        SylarDrain.schedule(server, d);
                        helper.assertTrue(!SylarDrain.running() && SylarDrain.status(player).contains("won't come again"),
                                "Once only: " + SylarDrain.status(player));
                        helper.assertTrue(SylarDrain.others(server, player, 6).size() == 1, "With nobody else about, just them");
                        helper.succeed();
                    } finally { quietReset(helper); remove(player); }
                }));
    }

    @GameTest(template = "rewind_empty", batch = "sylar.drain_off", timeoutTicks = 200)
    public static void callingItOffTakesNothingAndBeatenHeNeverComes(GameTestHelper helper) {
        quietReset(helper);
        ServerPlayer player = player(helper, ModAbilities.QUAKE_ID, 4, "drain-off");
        var server = helper.getLevel().getServer();
        try {
            SylarData data = wake(helper, player);
            SylarStory.out(server);
            PlayerProgressionService.setPowerLevel(player, 8);
            calm(player);
            helper.assertTrue(SylarDrain.begin(player, true).isEmpty() && SylarDrain.running(), "An operator brings him now");
            helper.assertTrue(SylarDrain.cancel(server) != null && !SylarDrain.running(), "Called off");
            SylarData.Drain d = data.drainOrNull(player.getUUID());
            helper.assertTrue(PlayerProgressionService.getPowerLevel(player) == 8 && d != null && !d.done, "Nothing was taken, and he'll come again");
            helper.assertTrue(SylarDrain.begin(player, true).isEmpty(), "Again");
            SylarStory.beaten(server);
            helper.assertTrue(!SylarDrain.able(server, data), "Beaten, he never comes");
            helper.assertTrue(SylarStalk.cancel(server) != null && !SylarDrain.running(), "The story's own call-off stops the drain too");
            SylarDrain.forget(player);
            helper.assertTrue(data.drainOrNull(player.getUUID()) == null, "Forget clears the record");
            PlayerProgressionService.setPowerLevel(player, 5);
            helper.assertTrue(!SylarDrain.begin(player, true).isEmpty(), "Never below the Level, even for an operator");
            helper.assertTrue(List.of("A", "A and B", "A, B and C", "A, B, C and the others").equals(List.of(
                    SylarDrain.names(List.of("A")), SylarDrain.names(List.of("A", "B")), SylarDrain.names(List.of("A", "B", "C")),
                    SylarDrain.names(List.of("A", "B", "C", "D")))), "Names read naturally");
            helper.succeed();
        } finally { quietReset(helper); remove(player); }
    }
}
