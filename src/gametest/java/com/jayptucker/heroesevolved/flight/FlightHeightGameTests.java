package com.jayptucker.heroesevolved.flight;

import com.jayptucker.heroesevolved.cryo.Stills;
import com.jayptucker.heroesevolved.flight.FlightMoves.Move;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.entity.EntityCarryService;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.jayptucker.heroesevolved.flight.FlightFixtures.*;
import static com.jayptucker.heroesevolved.newpower.NewHero.hurt;

/** The rule of Flight (height is speed they haven't spent yet), and the five moves on it. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class FlightHeightGameTests {
    // ---- The rule

    @GameTest(template = "rewind_empty", batch = "flight.rule.worth", timeoutTicks = 40)
    public static void aBlowIsWorthWhatTheyFell(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        hero.check(() -> {
            hero.ok(FlightGeometry.blow(0, 10) == 3 && FlightGeometry.blow(16, 10) == 7, "Three, and one more for every four blocks");
            hero.ok(FlightGeometry.blow(300, 10) == 12 && FlightGeometry.blow(300, 20) == 17, "And a very tall tower is worth no more than their Level");
            up(hero, 6, 20, new Vec3(0, -1, 0));
            near(hero, Height.blow(hero.p), 8, "Twenty blocks of it");
            Height.spend(hero.p);
            near(hero, Height.fallen(hero.p), 10, "A blow costs them half");
        });
        hero.finish(2, () -> { });
    }

    @GameTest(template = "rewind_empty", batch = "flight.rule.save", timeoutTicks = 60)
    public static void fallingSavesAndClimbingSpends(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        hero.check(() -> { up(hero, 24, 0, Vec3.ZERO); hero.p.setPos(hero.p.position()); });
        for (int i = 1; i <= 10; i++) hero.after(i, () -> { hero.p.setPos(hero.p.position().add(0, -1, 0)); FlightService.setPlayerVelocity(hero.p, Vec3.ZERO); });
        hero.after(12, () -> hero.ok(Height.fallen(hero.p) > 8 && Height.fallen(hero.p) < 11.5, "Ten blocks down is ten in hand: " + Height.fallen(hero.p)));
        for (int i = 13; i <= 18; i++) hero.after(i, () -> { hero.p.setPos(hero.p.position().add(0, 1, 0)); FlightService.setPlayerVelocity(hero.p, Vec3.ZERO); });
        hero.finish(21, () -> hero.ok(Height.fallen(hero.p) < 6, "And six up costs six: " + Height.fallen(hero.p)));
    }

    @GameTest(template = "rewind_empty", batch = "flight.rule.stall", timeoutTicks = 100)
    public static void withNothingLeftInAFightTheyStallAndOtherwiseNever(GameTestHelper h) {
        NewHero hero = hero(h, 10), calm = hero(h, 10);
        calm.p.setPos(calm.p.position().add(3, 0, 0));
        hero.check(() -> { up(hero, 2, 0, Vec3.ZERO); up(calm, 2, 0, Vec3.ZERO); Height.fought(hero.p); });
        boolean[] stalled = new boolean[2];
        for (int i = 1; i <= 20; i++) hero.after(i, () -> {
            for (NewHero one : new NewHero[]{hero, calm}) if (!Height.stalled(one.p)) { one.p.setPos(one.p.position().add(0, .8, 0)); FlightService.setPlayerVelocity(one.p, Vec3.ZERO); }
            stalled[0] |= Height.stalled(hero.p); stalled[1] |= Height.stalled(calm.p);
        });
        hero.after(22, () -> { hero.ok(stalled[0], "Ten blocks up on nothing, in a fight"); hero.ok(!stalled[1], "Nobody's after the other one, so they can climb all day"); });
        hero.finish(50, () -> { calm.clean(); hero.ok(!Height.stalled(hero.p), "And it's over in a second"); });
    }

    @GameTest(template = "rewind_empty", batch = "flight.rule.land", timeoutTicks = 60)
    public static void standingOnTheGroundLosesIt(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        hero.check(() -> { going(hero, 20, Vec3.ZERO); hero.p.setOnGround(true); });
        for (int i = 1; i < 30; i++) hero.after(i, () -> hero.p.setOnGround(true));
        hero.after(4, () -> hero.ok(Height.fallen(hero.p) > 15, "A moment's grace for a kick straight off again"));
        hero.finish(30, () -> hero.ok(Height.fallen(hero.p) < 1, "Then it's gone: " + Height.fallen(hero.p)));
    }

    // ---- Free Flight

    @GameTest(template = "rewind_empty", batch = "flight.fly.beat", timeoutTicks = 60)
    public static void afterADodgeOneBeatPutsThemUpAndBlowsThemBack(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(0, 1.6, true);
        double y = hero.p.getY();
        hero.check(() -> hero.ok(press(hero, Move.FLY, Press.DODGE), "It answers"));
        hero.finish(12, () -> { hero.ok(hero.p.getY() > y + 2.8, "Four blocks up: " + (hero.p.getY() - y)); hero.ok(hurt(foe) > 0 && foe.getDeltaMovement().z > .3, "And they've been blown back: " + foe.getDeltaMovement()); });
    }

    @GameTest(template = "rewind_empty", batch = "flight.fly.hang", timeoutTicks = 60)
    public static void sneakingTheyHangStill(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Vec3[] at = new Vec3[1];
        hero.check(() -> { up(hero, 8, 6, new Vec3(0, 0, 1)); FlightService.setPlayerVelocity(hero.p, new Vec3(0, 0, 1)); at[0] = hero.p.position(); press(hero, Move.FLY, Press.SNEAK); });
        hero.finish(20, () -> hero.ok(hero.p.position().distanceTo(at[0]) < 1.2 && Wings.hanging(hero.p), "They haven't moved: " + hero.p.position().distanceTo(at[0])));
    }

    @GameTest(template = "rewind_empty", batch = "flight.fly.fold", timeoutTicks = 60)
    public static void foldingInADiveHitsWhoeverIsUnderneath(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(0, 0, true);
        foe.setNoGravity(true); foe.setPos(hero.p.position().add(0, 6, 0));
        hero.check(() -> { up(hero, 20, 12, new Vec3(0, -1.2, 0)); hero.ok(press(hero, Move.FLY, Press.AIR), "Folded"); });
        hero.finish(16, () -> hero.ok(hurt(foe) >= FlightGeometry.blow(12, 10) - .1, "All of it: " + hurt(foe)));
    }

    // ---- Skyburst

    @GameTest(template = "rewind_empty", batch = "flight.burst.pass", timeoutTicks = 60)
    public static void aLowPassTurnsThemRound(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(1.4, 6, true);
        hero.check(() -> { up(hero, 1, 4, new Vec3(0, 0, 1.2)); foe.setYRot(180); hero.ok(press(hero, Move.BURST, Press.SPRINT), "Away"); });
        hero.finish(16, () -> { hero.ok(hero.p.getZ() > foe.getZ() + 3, "They've gone by"); hero.ok(hurt(foe) > 0 && Math.abs(net.minecraft.util.Mth.wrapDegrees(foe.getYRot())) < 5, "It's facing the wrong way: " + foe.getYRot()); });
    }

    @GameTest(template = "rewind_empty", batch = "flight.burst.brake", timeoutTicks = 60)
    public static void theyStopAndTheAirDoesNot(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(0, 7, true);
        Vec3[] at = new Vec3[1];
        hero.check(() -> { up(hero, .3, 16, new Vec3(0, 0, 1.2)); FlightService.setPlayerVelocity(hero.p, new Vec3(0, 0, 1.2)); at[0] = hero.p.position(); press(hero, Move.BURST, Press.SNEAK); });
        hero.finish(12, () -> { hero.ok(hero.p.position().distanceTo(at[0]) < 1.6, "They've stopped"); near(hero, hurt(foe), 7 * .7, "And it gets there without them"); });
    }

    @GameTest(template = "rewind_empty", batch = "flight.burst.behind", timeoutTicks = 60)
    public static void afterADodgeTheyAreBehindThem(GameTestHelper h) {
        NewHero hero = real(h, 10);
        Pillager foe = hero.foe(0, 3, true);
        hero.check(() -> { foe.setYRot(180); hero.ok(press(hero, Move.BURST, Press.DODGE), "Gone"); hero.ok(hero.p.getZ() > foe.getZ(), "Behind it: " + hero.p.position().subtract(foe.position())); });
        hero.finish(4, () -> { });
    }

    // ---- Meteor Drop

    @GameTest(template = "rewind_empty", batch = "flight.drop.tap", timeoutTicks = 80)
    public static void itLandsAsHardAsTheyWereHighAndTheRingComesFirst(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(1.5, 0, true);
        hero.check(() -> { up(hero, 16, 0, Vec3.ZERO); hero.ok(press(hero, Move.DROP, Press.TAP), "It answers"); });
        hero.after(6, () -> hero.ok(hurt(foe) == 0 && !DiveBombService.isPlunging(hero.p) && hero.p.getY() > foe.getY() + 14, "The ring's down before they are"));
        hero.finish(50, () -> { hero.ok(hurt(foe) > 5 && hurt(foe) < 8.5, "Sixteen blocks of it: " + hurt(foe)); hero.ok(hero.p.getY() < foe.getY() + 4, "And they're down"); });
    }

    @GameTest(template = "rewind_empty", batch = "flight.drop.wall", timeoutTicks = 80)
    public static void aRoofStopsThem(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(0, 0, true);
        for (int x = 2; x <= 8; x++) for (int z = 0; z <= 6; z++) h.setBlock(x, 9, z, net.minecraft.world.level.block.Blocks.STONE);
        hero.check(() -> { up(hero, 18, 0, Vec3.ZERO); press(hero, Move.DROP, Press.TAP); });
        hero.finish(50, () -> { for (int x = 2; x <= 8; x++) for (int z = 0; z <= 6; z++) h.setBlock(x, 9, z, net.minecraft.world.level.block.Blocks.AIR); hero.ok(hurt(foe) == 0 && hero.p.getY() > foe.getY() + 6, "Nobody underneath it feels a thing"); });
    }

    @GameTest(template = "rewind_empty", batch = "flight.drop.line", timeoutTicks = 80)
    public static void inADiveItRunsThroughALineOfThem(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager a = hero.foe(0, 8, true), b = hero.foe(0, 11, true);
        hero.check(() -> { up(hero, 6, 12, new Vec3(0, -1, 0)); press(hero, Move.DROP, Press.AIR); });
        hero.finish(40, () -> { near(hero, hurt(a), 6, "The first"); near(hero, hurt(b), 6, "And the one behind it"); hero.ok(Height.fallen(hero.p) < 14, "For one price"); });
    }

    @GameTest(template = "rewind_empty", batch = "flight.drop.pull", timeoutTicks = 80)
    public static void pullingOutKnocksThemDownAndKeepsTheirSpeed(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(1.5, 4, true);
        double floor = hero.p.getY();
        hero.check(() -> { up(hero, 14, 10, new Vec3(0, -1, 0)); press(hero, Move.DROP, Press.SNEAK); });
        double[] low = {99, 0};
        for (int i = 1; i < 34; i++) hero.after(i, () -> { low[0] = Math.min(low[0], hero.p.getY() - floor); low[1] = Math.max(low[1], Height.fallen(hero.p)); });
        hero.finish(34, () -> { hero.ok(low[0] > .3 && low[0] < 3, "Out of it at the last moment: " + low[0]); hero.ok(hurt(foe) > 0 && foe.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN), "They're flat"); hero.ok(low[1] > 14, "And it's still theirs: " + low[1]); });
    }

    @GameTest(template = "rewind_empty", batch = "flight.drop.stamp", timeoutTicks = 60)
    public static void afterADodgeAStampPutsThemUpAgain(GameTestHelper h) {
        NewHero hero = real(h, 10);
        Pillager foe = hero.foe(0, 2.5, true);
        double y = hero.p.getY();
        hero.check(() -> hero.ok(press(hero, Move.DROP, Press.DODGE), "On its head"));
        hero.finish(14, () -> { hero.ok(hurt(foe) > 1, "It isn't much"); hero.ok(hero.p.getY() > y + 5, "But they're up: " + (hero.p.getY() - y)); });
    }

    // ---- Skyhook

    @GameTest(template = "rewind_empty", batch = "flight.hook.give", timeoutTicks = 100)
    public static void letGoOfInADiveTheyHaveTheSpeed(GameTestHelper h) {
        NewHero hero = real(h, 10);
        Pillager foe = hero.foe(0, 2.5, false);
        hero.check(() -> { hero.look(foe.getBoundingBox().getCenter()); hero.ok(press(hero, Move.HOOK, Press.TAP) && EntityCarryService.isCarrying(hero.p), "Taken"); });
        hero.after(4, () -> { up(hero, 12, 20, new Vec3(0, -1.4, .3)); hero.ok(press(hero, Move.HOOK, Press.AIR), "Let go"); hero.ok(Height.fallen(hero.p) == 0, "They've none now"); });
        hero.finish(40, () -> { hero.ok(!EntityCarryService.isCarrying(hero.p), "Empty hands"); hero.ok(hurt(foe) >= 7, "It landed for all of it: " + hurt(foe)); });
    }

    @GameTest(template = "rewind_empty", batch = "flight.hook.drop", timeoutTicks = 60)
    public static void aHardBlowMakesThemLetGo(GameTestHelper h) {
        NewHero hero = real(h, 10);
        Pillager foe = hero.foe(0, 2.5, true), other = hero.foe(3, 0, true);
        hero.check(() -> { hero.look(foe.getBoundingBox().getCenter()); press(hero, Move.HOOK, Press.TAP); });
        hero.after(4, () -> { hero.ok(EntityCarryService.isCarrying(hero.p), "Held"); hero.p.invulnerableTime = 0; hero.p.hurt(hero.p.damageSources().mobAttack(other), 5); });
        hero.finish(8, () -> hero.ok(!EntityCarryService.isCarrying(hero.p), "And dropped"));
    }

    @GameTest(template = "rewind_empty", batch = "flight.hook.ice", timeoutTicks = 100)
    public static void highDiveTakesAStillUpAndItAllComesOut(GameTestHelper h) {
        NewHero hero = hero(h, 10), friend = new NewHero(h, com.jayptucker.heroesevolved.ability.registry.ModAbilities.CRYOKINESIS_ID, 10);
        Pillager foe = hero.foe(0, 3, true);
        friend.p.setPos(friend.p.position().add(-3, 0, 0));
        hero.ally(friend);
        hero.check(() -> { hero.ok(Stills.foe(friend.p, foe) != null, "In the ice"); hero.look(foe.getBoundingBox().getCenter()); hero.ok(press(hero, Move.HOOK, Press.TAP), "Taken hold of"); });
        hero.after(9, () -> up(hero, 7, 0, Vec3.ZERO));
        hero.after(11, () -> up(hero, 7, 0, Vec3.ZERO));
        hero.after(14, () -> hero.ok(com.jayptucker.heroesevolved.flight.SkyhookLift.dropIce(hero.p), "Let go: " + Stills.foe(friend.p, foe) + ", " + com.jayptucker.heroesevolved.entity.EntityCarryService.isCarrying(hero.p) + ", " + (foe.getY() - hero.p.getY())));
        hero.finish(60, () -> { friend.clean(); hero.ok(hurt(foe) > 5, "The whole fall's in it: " + hurt(foe)); });
    }

    // ---- Tempest

    @GameTest(template = "rewind_empty", batch = "flight.tempest.turn", timeoutTicks = 120)
    public static void oneHardTurnLeavesOneStanding(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(0, 4, true);
        hero.check(() -> hero.ok(press(hero, Move.TEMPEST, Press.TAP), "Turned"));
        hero.after(12, () -> hero.ok(Tempests.of(hero.p).size() == 1 && hurt(foe) == 0, "It's there, and it hasn't hurt anybody yet"));
        hero.after(40, () -> hero.ok(hurt(foe) > 1, "Now it has: " + hurt(foe)));
        hero.finish(105, () -> hero.ok(Tempests.of(hero.p).isEmpty(), "And it's gone"));
    }

    @GameTest(template = "rewind_empty", batch = "flight.tempest.still", timeoutTicks = 60)
    public static void stillAirStopsAShot(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(0, 8, true);
        hero.check(() -> press(hero, Move.TEMPEST, Press.SNEAK));
        hero.after(4, () -> hero.arrow(foe, new Vec3(0, 1.2, 6), new Vec3(0, 0, -.9)));
        hero.finish(20, () -> hero.ok(hero.p.getHealth() == hero.p.getMaxHealth(), "It slid off"));
    }

    // ---- Terminal

    @GameTest(template = "rewind_empty", batch = "flight.terminal", timeoutTicks = 420)
    public static void terminalIsTheirHardestAndThenItAllGoesGrey(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        hero.check(() -> { up(hero, 20, 0, Vec3.ZERO); Height.HEIGHT.surge(hero.p, true); near(hero, Height.blow(hero.p), 12, "Every landing's their hardest"); });
        hero.after(60, () -> { Height.spend(hero.p); near(hero, Height.blow(hero.p), 12, "And it costs them nothing"); hero.ok(Height.HEIGHT.surging(hero.p), "Still going"); });
        hero.after(FlightGeometry.TERMINAL_TICKS + 10, () -> { Height.HEIGHT.endSurge(hero.p); hero.ok(Height.HEIGHT.spent(hero.p) && Height.limp(hero.p), "Out cold"); });
        hero.finish(FlightGeometry.TERMINAL_TICKS + 80, () -> hero.ok(!Height.HEIGHT.spent(hero.p), "And round again"));
    }
}
