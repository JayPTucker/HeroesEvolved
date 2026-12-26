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
 * waits until they are home and alone, walks up as a Company agent, talks, drops the act, lifts them, talks (naming the
 * others), drains them back to 6, and never comes again; anyone who gets in his way is thrown back and gets it all back.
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

    @GameTest(template = "rewind_empty", batch = "sylar.drain", timeoutTicks = 1500)
    public static void heWaitsForTheirTimeAndForThemToBeAloneThenDrainsThemToSixOnce(GameTestHelper helper) {
        quietReset(helper);
        ServerPlayer player = player(helper, ModAbilities.PHASING_ID, 4, "drain-fast");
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
            // Alone now, but their bed is far off: he waits for them to be home (or long overdue).
            SylarDrain.dueNow(player);
            player.setRespawnPosition(Level.OVERWORLD, player.blockPosition().offset(200, 0, 0), 0, true, false);
            helper.assertTrue(!SylarDrain.placed(player, data.drainOrNull(player.getUUID())) && SylarDrain.status(player).contains("home"),
                    "Away from home: he waits: " + SylarDrain.status(player));
            player.setRespawnPosition(Level.OVERWORLD, player.blockPosition(), 0, true, false);
            helper.assertTrue(SylarDrain.placed(player, data.drainOrNull(player.getUUID())), "Home: his moment");
            // He comes: a Company agent walking up, notebook in hand.
            SylarDrain.schedule(server, data);
            SylarEntity sylar = SylarDrain.actor();
            helper.assertTrue(SylarDrain.running() && sylar != null && sylar.actor(), "Home, alone and due: he comes");
            helper.assertTrue(SylarDrain.disguised() && sylar.wearing() != null
                            && sylar.wearing().type() == com.jayptucker.heroesevolved.registry.ModEntities.COMPANY_AGENT.get(),
                    "As a Company agent: " + sylar.wearing());
            helper.assertTrue(sylar.distanceTo(player) > SylarDrain.TALK && !SylarDrain.talking() && !SylarDrain.held(player),
                    "He walks up from a way off: " + sylar.distanceTo(player));
            helper.assertTrue(!SylarStalk.show(player, SylarStalk.Kind.WHISPER).startsWith("Started"), "Nothing else of his starts while he's here");
        } catch (RuntimeException | AssertionError error) { quietReset(helper); remove(player, friend); throw error; }
        SylarData d = data;
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(SylarDrain.talking(), "Walking up: " + SylarDrain.describe()))
                .thenExecute(guard(() -> {
                    Dialogue.Talk talk = Dialogue.of(player);
                    helper.assertTrue(talk != null && talk.line().startsWith("Hello") && SylarDrain.disguised(),
                            "Face to face, the agent talks: " + (talk == null ? "no talk" : talk.line()));
                    helper.assertTrue(SylarDrain.actor().distanceTo(player) <= SylarDrain.TALK + 0.5, "He came right up to them");
                    helper.assertTrue(PowerRules.canAct(player), "Nothing holds them yet");
                    for (int i = 0; i < 8 && talk.asking() == false; i++) Dialogue.advance(player);
                    helper.assertTrue(talk.asking() && talk.line().contains("different about yourself"), "The question: " + talk.line());
                    helper.assertTrue(Dialogue.choose(player, 0), "They answer");
                    helper.assertTrue(talk.line().startsWith("Funny") && !SylarDrain.disguised() && SylarDrain.actor().wearing() == null,
                            "One line back as his face comes apart: " + talk.line());
                    helper.assertTrue(!SylarDrain.held(player), "Not held yet: the plates first");
                }))
                .thenExecuteAfter(SylarDrain.REVEAL + 2, guard(() -> {
                    Dialogue.Talk talk = Dialogue.of(player);
                    helper.assertTrue(talk != null && talk.line().startsWith("Shh"), "Then it's him, and his hand comes up: " + (talk == null ? "no talk" : talk.line()));
                    helper.assertTrue(SylarDrain.held(player), "They're held");
                    helper.assertTrue(!PowerRules.canAct(player), "Held, their powers don't answer");
                    helper.assertTrue(!player.hurt(player.damageSources().generic(), 5), "Nothing hurts them while he holds them");
                }))
                .thenExecuteAfter(SylarGrip.LIFT + 26, guard(() -> {
                    Dialogue.Talk talk = Dialogue.of(player);
                    helper.assertTrue(talk != null && talk.line().contains("Power Level 9"), "He talks, face to face: " + (talk == null ? "no talk" : talk.line()));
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
                    } finally { player.setRespawnPosition(Level.OVERWORLD, null, 0, false, false); quietReset(helper); remove(player); }
                }));
    }

    @GameTest(template = "rewind_empty", batch = "sylar.drain_meddle", timeoutTicks = 1200)
    public static void anyoneWhoGetsInHisWayIsThrownBackAndGetsItAllBack(GameTestHelper helper) {
        quietReset(helper);
        ServerPlayer player = player(helper, ModAbilities.PHASING_ID, 4, "drain-held");
        var server = helper.getLevel().getServer();
        ServerPlayer[] meddler = new ServerPlayer[1];
        SylarData data;
        try {
            data = wake(helper, player);
            SylarStory.out(server);
            PlayerProgressionService.setPowerLevel(player, 9);
            calm(player);
            helper.assertTrue(SylarDrain.begin(player, true).isEmpty() && SylarDrain.disguised(), "He comes, as an agent");
        } catch (RuntimeException | AssertionError error) { quietReset(helper); remove(player); throw error; }
        SylarData d = data;
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(SylarDrain.talking(), "Walking up: " + SylarDrain.describe()))
                .thenExecute(guard(() -> {
                    // A friend comes running mid-talk: the act drops at once.
                    meddler[0] = player(helper, ModAbilities.PYROKINESIS_ID, 4, "drain-meddler");
                    PlayerProgressionService.setPowerLevel(meddler[0], 8);
                    meddler[0].teleportTo(helper.getLevel(), player.getX() + 2, player.getY(), player.getZ(), 0, 0);
                    meddler[0].setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                }))
                .thenExecuteAfter(2, guard(() -> {
                    helper.assertTrue(!SylarDrain.disguised() && SylarDrain.actor().wearing() == null,
                            "Someone else came close: the act drops: " + SylarDrain.describe());
                }))
                .thenExecuteAfter(SylarDrain.REVEAL / 2 + 2, guard(() -> {
                    ServerPlayer o = meddler[0];
                    SylarEntity sylar = SylarDrain.actor();
                    helper.assertTrue(o.getDeltaMovement().horizontalDistance() > 1, "Thrown back by telekinesis: " + o.getDeltaMovement());
                    // A blow at him goes back at them; he takes nothing.
                    o.invulnerableTime = 0;
                    o.setHealth(20);
                    float his = sylar.getHealth();
                    helper.assertTrue(!sylar.hurt(sylar.damageSources().playerAttack(o), 6), "He can't be hurt");
                    helper.assertTrue(sylar.getHealth() == his && Math.abs(o.getHealth() - 14) < 0.01F, "Six back at them: " + o.getHealth());
                    // Never past the last of them.
                    o.invulnerableTime = 0;
                    o.setHealth(3);
                    sylar.hurt(sylar.damageSources().playerAttack(o), 10);
                    helper.assertTrue(o.isAlive() && o.getHealth() >= SylarDrain.SPARE - 0.01F, "Never below a heart: " + o.getHealth());
                    // A harmful effect meant for him lands on them.
                    helper.assertTrue(!sylar.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 100), o)
                            && !sylar.hasEffect(net.minecraft.world.effect.MobEffects.POISON)
                            && o.hasEffect(net.minecraft.world.effect.MobEffects.POISON), "Poison goes back to whoever cast it");
                    // Kept at it, they're next.
                    SylarData.Drain r = d.drainOrNull(o.getUUID());
                    helper.assertTrue(r != null && !r.done && r.due <= PlayerProgressionService.getData(o).activeTicks(),
                            "Kept getting in his way: they're next: " + SylarDrain.status(o));
                    helper.assertTrue(SylarDrain.running() && !SylarDrain.held(o), "He carries on with the one he came for");
                }))
                .thenExecute(guard(() -> {
                    try {
                        helper.assertTrue(SylarDrain.cancel(server) != null, "Called off");
                        helper.succeed();
                    } finally { quietReset(helper); remove(player); if (meddler[0] != null) remove(meddler[0]); }
                }));
    }

    @GameTest(template = "rewind_empty", batch = "sylar.drain_off", timeoutTicks = 200)
    public static void callingItOffTakesNothingAndBeatenHeNeverComes(GameTestHelper helper) {
        quietReset(helper);
        ServerPlayer player = player(helper, ModAbilities.PHASING_ID, 4, "drain-off");
        var server = helper.getLevel().getServer();
        try {
            SylarData data = wake(helper, player);
            SylarStory.out(server);
            PlayerProgressionService.setPowerLevel(player, 8);
            calm(player);
            // A power wiped before he came (the Asylum's light, the Shanti strain: the Mastery ledger his time is counted
            // in back to 0, Level 1): the time is forgotten, and set again from when they next pass the Level.
            int most = HeroesEvolvedConfig.COMMON.sylarDrainMaxMinutes.get();
            SylarDrain.schedule(server, data);
            SylarData.Drain w = data.drainOrNull(player.getUUID());
            helper.assertTrue(w != null && w.due >= 0, "Past the Level: a time is set");
            player.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.PLAYER_PROGRESSION,
                    com.jayptucker.heroesevolved.progression.PlayerProgressionData.empty());
            SylarDrain.schedule(server, data);
            helper.assertTrue(w.due < 0, "Wiped back to Level 1: forgotten");
            PlayerProgressionService.setPowerLevel(player, 8);
            SylarDrain.schedule(server, data);
            long active = PlayerProgressionService.getData(player).activeTicks();
            helper.assertTrue(w.due >= active && w.due <= active + most * 1200L, "Past it again: due within " + most + " active minutes: " + (w.due - active) / 1200);
            // Wiped while his story was off, then past the Level again: a time further off than any he sets is set again.
            w.due = active + 100L * most * 1200L;
            SylarDrain.schedule(server, data);
            helper.assertTrue(w.due >= active && w.due <= active + most * 1200L, "A time no roll could set is set again: " + (w.due - active) / 1200);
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
