package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.endgame.SealGeometry.Move;
import com.jayptucker.heroesevolved.time.OwnClock;
import com.jayptucker.heroesevolved.time.TemporalMobTime;
import com.jayptucker.heroesevolved.time.TimeGeometry;
import com.jayptucker.heroesevolved.time.TimeSlowService;
import com.jayptucker.heroesevolved.time.TimeStopService;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * What the user met playing the End (December 21, 2026): stopped time held the picture of the Dragon and not its fight,
 * and it went on healing with every pylon broken. Stopped and slowed time hold the Dragon's whole fight, and have Sylar
 * for a second, until he steps into it ({@code time/OwnClock}); and nothing mends the Dragon once its crystals, or its knots, are all gone.
 */
@GameTestHolder("heroesevolved") @PrefixGameTestTemplate(false)
public final class SealTimeGameTests {
    private static void clean(GameTestHelper h, ServerPlayer p) {
        if (p != null) { TimeStopService.stop(p); TimeSlowService.stop(p); }
        EndBattleGameTests.clean(h);
    }

    @GameTest(template = "rewind_empty", batch = "endgame_58", timeoutTicks = 400)
    public static void stoppedTimeHoldsTheDragonsWholeFight(GameTestHelper h) {
        clean(h, null);
        ServerPlayer p = null;
        try {
            p = EndBattleGameTests.player(h, 16);
            var e = EndBattleGameTests.fight(h, p);
            EndBattleGameTests.stand(e, p, 12.5, .5);
            h.assertTrue(e.seal.start(Move.BREATH), "It winds up a breath run");
            e.seal.pool(e.seal.groundAt(p.position()), false);
            for (int i = 0; i < 3; i++) e.tick();
            float hp = p.getHealth();
            int clock = e.clock, now = e.now(), age = e.seal.view().age(), brood = e.seal.brood.nextSpew;
            Vec3 at = e.dragon.position();
            TimeStopService.start(p, 5);
            h.assertTrue(TimeStopService.isStopped(e.dragon), "The Dragon is in the stopped field");
            for (int i = 0; i < 120; i++) e.tick();
            h.assertTrue(e.clock == clock && e.now() == now + 120, "Its own time stands still while the server's runs (" + (e.clock - clock) + ", " + (e.now() - now) + ")");
            h.assertTrue(e.seal.casting == Move.BREATH && e.seal.view().age() == age, "Its windup holds where it was");
            h.assertTrue(e.dragon.position().equals(at), "It goes nowhere (" + at + " to " + e.dragon.position() + ")");
            h.assertTrue(p.getHealth() == hp, "Nothing hits you, not even the pool you stand in (" + hp + " to " + p.getHealth() + ")");
            TimeStopService.stop(p);
            for (int i = 0; i < e.seal.castTotal + SealGeometry.RUN_TICKS + 4; i++) e.tick();
            h.assertTrue(e.seal.casting == null && !e.dragon.position().equals(at), "Let go, it breathes its run and flies on");
            h.assertTrue(p.getHealth() < hp, "And the pool burns again");
            h.assertTrue(e.seal.brood.nextSpew == brood, "No cooldown ran out behind stopped time");
        } finally { clean(h, p); }
        h.succeed();
    }

    /** The user, December 24, 2026: "stopping time and slowing it won't work well" on him. It has him for a second. */
    @GameTest(template = "rewind_empty", batch = "endgame_59", timeoutTicks = 400)
    public static void stoppedTimeHasInheritanceSylarForASecondThenHeStepsIntoIt(GameTestHelper h) {
        clean(h, null);
        ServerPlayer p = EndBattleGameTests.player(h, 16);
        try {
            var e = EndBattleGameTests.fight(h, p);
            EndBattleGameTests.toSylar(e);
            EndBattleGameTests.stand(e, p, 20.5, .5);
            e.still(false); e.rest = 1000;
            e.duel.rest = 1000;
            EndBattleGameTests.stand(e, p, 14.5, 17.5);
            e.sylar.setPos(14.5, e.duel.stand(14.5, e.data.floor + 12, 9.5), 9.5);
            for (int i = 0; i < 5; i++) e.tick();
            h.assertTrue(e.sylar.getDeltaMovement().horizontalDistance() > .02, "He comes round them (" + e.sylar.position() + ", " + p.position() + ", " + e.sylar.getDeltaMovement() + ")");
            InheritanceMoves.begin(e.duel, p, InheritanceMoves.TALONS);
            Vec3 at = e.sylar.position();
            int winding = e.duel.castAge;
            float hp = p.getHealth();
            p.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.PLAYER_ABILITIES,
                    com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty().replaceWithUnlockedPower(com.jayptucker.heroesevolved.ability.registry.ModAbilities.TIME_MANIPULATION_ID));
            TimeStopService.start(p, 5);
            h.assertTrue(TimeStopService.isStopped(e.sylar), "Sylar is in the stopped field");
            for (int i = 0; i < 80; i++) e.tick();
            h.assertTrue(e.duel.casting == InheritanceMoves.TALONS && e.duel.castAge == winding && e.sylar.position().equals(at) && p.getHealth() == hp,
                    "While it has him he neither moves nor lands it (" + e.duel.castAge + " of " + winding + ", " + e.sylar.position() + ")");
            h.runAfterDelay(OwnClock.CATCH + 2, () -> {
                try {
                    h.assertTrue(TimeStopService.hasActiveField(p), "It is still stopped for everybody else");
                    h.assertTrue(!TimeStopService.isStopped(e.sylar) && TemporalMobTime.advances(e.sylar), "A second later he steps into it");
                    for (int i = 0; i < e.duel.castWindup + 2; i++) e.tick();
                    h.assertTrue(e.duel.casting == null, "and what he was winding up lands");
                    TimeStopService.stop(p);
                    TimeStopService.start(p, 5);
                    h.assertTrue(TimeStopService.hasActiveField(p) && !TimeStopService.isStopped(e.sylar), "Another straight after doesn't catch him at all");
                    h.succeed();
                } finally { clean(h, p); }
            });
        } catch (RuntimeException | AssertionError error) { clean(h, p); throw error; }
    }

    @GameTest(template = "rewind_empty", batch = "endgame_60", timeoutTicks = 200)
    public static void slowedTimeSlowsTheFightWithTheDragon(GameTestHelper h) {
        clean(h, null);
        ServerPlayer p = EndBattleGameTests.player(h, 16);
        var e = EndBattleGameTests.fight(h, p);
        EndBattleGameTests.stand(e, p, 12.5, .5);
        // A field ends the moment its owner no longer has the power.
        p.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.PLAYER_ABILITIES,
                com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty().replaceWithUnlockedPower(com.jayptucker.heroesevolved.ability.registry.ModAbilities.TIME_MANIPULATION_ID));
        TimeSlowService.start(p, 1);
        int every = TimeGeometry.interval(0), clock = e.clock, now = e.now();
        // Real server ticks: the fight ticks itself (EndEvents), one of its own to every few of the server's.
        h.runAfterDelay(every * 8, () -> {
            try {
                int own = e.clock - clock, server = e.now() - now;
                h.assertTrue(server >= every * 8 - 1, "The server's time runs on (" + server + ")");
                h.assertTrue(own >= 7 && own <= 9, "One of its own ticks to every " + every + " (" + own + " in " + server + ")");
            } finally { clean(h, p); }
            h.succeed();
        });
    }

    @GameTest(template = "rewind_empty", batch = "endgame_61", timeoutTicks = 400)
    public static void nothingMendsTheDragonOnceItsPylonsAreBroken(GameTestHelper h) {
        clean(h, null);
        try {
            ServerPlayer p = EndBattleGameTests.player(h, 16);
            var e = EndBattleGameTests.fight(h, p);
            EndBattleGameTests.stand(e, p, 20.5, .5);
            float max = e.dragon.getMaxHealth();
            e.dragon.setHealth(max * .8F);
            h.assertTrue(e.seal.mends(), "While its crystals stand it can mend");
            // Left alone, it recovers.
            e.lastHurt = -1000;
            p.setPos(e.data.refuge);
            h.assertTrue(e.fighters().isEmpty(), "Nobody is fighting");
            for (int i = 0; i < 21; i++) e.tick();
            float rested = e.dragon.getHealth();
            h.assertTrue(rested > max * .8F, "Left alone it recovers while they stand (" + rested / max + ")");
            EndBattleGameTests.stand(e, p, 20.5, .5);
            e.seal.brood.nextSpew = 0; e.seal.brood.spewNow();
            e.seal.spires.operatorBreak();
            h.assertTrue(e.seal.crystals() == 0 && !e.seal.mends(), "Every tower crystal is dark");
            float hp = max * .7F;
            e.dragon.setHealth(hp);
            e.seal.mendBy(max * .1F);
            h.assertTrue(e.dragon.getHealth() == hp, "Nothing mends it now");
            for (Riftwing w : e.seal.brood.wings()) {
                for (int i = 0; i < SealGeometry.LAUNCH_MOST + 1; i++) w.tick();
                w.age = SealGeometry.HOME_AFTER;
                w.tick();
                h.assertTrue(w.isRemoved(), "A wing whose time is up falls apart instead of flying home (" + w.state() + ")");
            }
            e.lastHurt = -1000;
            p.setPos(e.data.refuge);
            for (int i = 0; i < 41; i++) e.tick();
            h.assertTrue(e.dragon.getHealth() == hp, "Nor does being left alone (" + e.dragon.getHealth() / max + ")");
        } finally { clean(h, null); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "endgame_62", timeoutTicks = 400)
    public static void aShatteredSealStillMendsWhileACrystalStands(GameTestHelper h) {
        clean(h, null);
        try {
            ServerPlayer p = EndBattleGameTests.player(h, 16);
            var e = EndBattleGameTests.fight(h, p);
            for (SealKnot knot : e.seal.knots) while (!knot.isRemoved()) knot.hurt(knot.damageSources().playerAttack(p), 1000);
            float hp = e.dragon.getMaxHealth() * .8F;
            e.dragon.setHealth(hp);
            h.assertTrue(e.seal.shattered && e.seal.crystals() > 0 && e.seal.mends(), "Every knot is broken, and crystals stand");
            e.seal.mendBy(10);
            h.assertTrue(e.dragon.getHealth() == hp + 10, "It is the crystals that mend it: they have to be broken");
            e.seal.spires.operatorBreak();
            e.seal.mendBy(10);
            h.assertTrue(e.dragon.getHealth() == hp + 10, "And once they are, nothing does");
        } finally { clean(h, null); }
        h.succeed();
    }
}
