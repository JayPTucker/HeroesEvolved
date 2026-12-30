package com.jayptucker.heroesevolved.flight;

import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.flight.FlightMoves.Move;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.entity.EntityCarryService;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.jayptucker.heroesevolved.flight.FlightFixtures.*;
import static com.jayptucker.heroesevolved.newpower.NewHero.hurt;

/** Flight's tree, its style and what's found by trying things. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class FlightTreeGameTests {
    @GameTest(template = "rewind_empty", batch = "flight.tree.ramair", timeoutTicks = 20)
    public static void ramAirIsFullSpeedAfterFourteen(GameTestHelper h) {
        NewHero hero = hero(h, 10, FlightNodes.RAM_AIR), plain = hero(h, 10);
        hero.check(() -> { up(hero, 4, 14, Vec3.ZERO); up(plain, 4, 14, Vec3.ZERO); hero.ok(Height.swift(hero.p) == 1 && Height.swift(plain.p) < .75, "Fourteen, not twenty"); });
        hero.finish(1, plain::clean);
    }

    @GameTest(template = "rewind_empty", batch = "flight.tree.loop", timeoutTicks = 60)
    public static void aLoopComesBackBehindWhoeverWasChasing(GameTestHelper h) {
        NewHero hero = hero(h, 10, FlightNodes.LOOP);
        Vec3[] at = new Vec3[1]; double[] top = {0};
        Pillager foe = hero.foe(0, 0, true);
        hero.check(() -> { up(hero, 8, 4, AHEAD); at[0] = hero.p.position(); foe.setNoGravity(true); foe.setPos(at[0].add(0, 0, -3)); hero.ok(FlightNodes.activate(hero.p, FlightNodes.LOOP), "Up"); });
        for (int i = 1; i < 20; i++) hero.after(i, () -> top[0] = Math.max(top[0], hero.p.getY() - at[0].y));
        hero.finish(26, () -> { hero.ok(top[0] > 6, "Over the top: " + top[0]); hero.ok(hero.p.position().distanceTo(at[0]) < 5, "And back: " + hero.p.position().subtract(at[0])); hero.ok(foe.getDeltaMovement().z > 0, "On it goes, underneath"); hero.ok(Height.blow(hero.p) >= 6, "The next one counts"); });
    }

    @GameTest(template = "rewind_empty", batch = "flight.tree.nofly", timeoutTicks = 60)
    public static void noFlyZoneBringsDownWhateverIsUpThere(GameTestHelper h) {
        NewHero hero = hero(h, 14, FlightNodes.NO_FLY);
        Pillager low = hero.foe(3, 3, true), high = hero.foe(-3, 4, false);
        high.setNoGravity(true); high.setPos(high.position().add(0, 9, 0)); high.setOnGround(false);
        var arrow = hero.arrow(low, new Vec3(0, 8, 6), new Vec3(0, .1, 0));
        hero.check(() -> hero.ok(FlightNodes.activate(hero.p, FlightNodes.NO_FLY), "Pulled"));
        hero.after(14, () -> hero.ok(!arrow.isAlive() || arrow.getDeltaMovement().y < -.5 || arrow.getY() < hero.p.getY() + 5, "The arrow's coming down"));
        hero.after(FlightGeometry.FLY_ZONE + 1, () -> high.setNoGravity(false));
        hero.finish(40, () -> { hero.ok(hurt(high) > 4 && high.getY() < hero.p.getY() + 6, "So is that one: " + hurt(high) + " at " + (high.getY() - hero.p.getY())); hero.ok(hurt(low) == 0, "Nobody on the ground's touched"); });
    }

    @GameTest(template = "rewind_empty", batch = "flight.tree.bloom", timeoutTicks = 100)
    public static void sonicBloomLandsTwice(GameTestHelper h) {
        NewHero hero = hero(h, 18, FlightNodes.BLOOM);
        Pillager foe = hero.foe(1.2, 0, true);
        float[] first = new float[1];
        hero.check(() -> { up(hero, 12, 0, Vec3.ZERO); press(hero, Move.DROP, Press.TAP); });
        for (int i = 8; i < 50; i++) hero.after(i, () -> { if (first[0] == 0) first[0] = hurt(foe); });
        hero.finish(70, () -> hero.ok(first[0] > 0 && hurt(foe) > first[0] * 1.35, "Half as much again, half a second later: " + first[0] + ", " + hurt(foe)));
    }

    @GameTest(template = "rewind_empty", batch = "flight.tree.trampoline", timeoutTicks = 100)
    public static void trampolinePutsThemBackUp(GameTestHelper h) {
        NewHero hero = hero(h, 10, FlightNodes.TRAMPOLINE);
        double floor = hero.p.getY(); double[] after = {0, 0};
        hero.check(() -> { up(hero, 16, 0, Vec3.ZERO); press(hero, Move.DROP, Press.TAP); });
        for (int i = 8; i < 60; i++) hero.after(i, () -> { if (hero.p.getY() < floor + 2) after[0] = 1; if (after[0] > 0) after[1] = Math.max(after[1], hero.p.getY() - floor); });
        hero.finish(60, () -> hero.ok(after[1] > 9 && after[1] < 15, "Three quarters of it: " + after[1]));
    }

    @GameTest(template = "rewind_empty", batch = "flight.tree.longlanding", timeoutTicks = 100)
    public static void longLandingGoesOnAlongTheGround(GameTestHelper h) {
        NewHero hero = hero(h, 10, FlightNodes.LONG_LANDING);
        Pillager far = hero.foe(0, 11, true);
        hero.check(() -> { up(hero, 14, 0, Vec3.ZERO); press(hero, Move.DROP, Press.TAP); });
        hero.finish(60, () -> hero.ok(hurt(far) > 4, "Eleven blocks off, and it got there: " + hurt(far)));
    }

    @GameTest(template = "rewind_empty", batch = "flight.tree.whipcrack", timeoutTicks = 60)
    public static void whipcrackThrowsTheAirOutBehind(GameTestHelper h) {
        NewHero hero = hero(h, 10, FlightNodes.WHIPCRACK);
        Pillager behind = hero.foe(0, -3, true), ahead = hero.foe(2.5, 3, true);
        hero.check(() -> { up(hero, .3, 8, Vec3.ZERO); hero.press("flight_launch"); hero.release("flight_launch"); });
        hero.finish(10, () -> { hero.ok(hurt(behind) > 2, "Behind them: " + hurt(behind)); hero.ok(hurt(ahead) == 0, "And not in front"); });
    }

    @GameTest(template = "rewind_empty", batch = "flight.tree.twohands", timeoutTicks = 60)
    public static void twoHandsBringsThemTogether(GameTestHelper h) {
        NewHero hero = real(h, 10, FlightNodes.TWO_HANDS);
        Pillager a = hero.foe(0, 2.5, true), b = hero.foe(2.5, 3, true);
        hero.check(() -> { hero.look(a.getBoundingBox().getCenter()); press(hero, Move.HOOK, Press.TAP); hero.ok(EntityCarryService.isCarrying(hero.p), "One"); });
        hero.after(4, () -> { hero.look(b.getBoundingBox().getCenter()); hero.ok(SkyhookLift.again(hero.p), "Two"); });
        hero.finish(8, () -> hero.ok(hurt(a) > 2 && hurt(b) > 2 && !EntityCarryService.isCarrying(hero.p), "Each was hit with the other: " + hurt(a) + ", " + hurt(b)));
    }

    @GameTest(template = "rewind_empty", batch = "flight.tree.twins", timeoutTicks = 60)
    public static void twinsSplitsAGreatOne(GameTestHelper h) {
        NewHero hero = hero(h, 14, FlightNodes.TWINS);
        hero.check(() -> Tempests.stand(hero.p, hero.p.position().add(0, 0, 6), 1));
        hero.after(15, () -> hero.ok(Tempests.again(hero.p), "The other way"));
        hero.finish(18, () -> hero.ok(Tempests.of(hero.p).size() == 2, "Two of them: " + Tempests.of(hero.p).size()));
    }

    @GameTest(template = "rewind_empty", batch = "flight.tree.kite", timeoutTicks = 80)
    public static void kiteComesAlong(GameTestHelper h) {
        NewHero hero = hero(h, 14, FlightNodes.KITE);
        hero.check(() -> Tempests.stand(hero.p, hero.p.position().add(0, 0, 3), 1));
        for (int i = 12; i < 40; i++) hero.after(i, () -> hero.p.setPos(hero.p.position().add(0, 0, .5)));
        hero.finish(56, () -> hero.ok(Tempests.of(hero.p).size() == 1 && Tempests.of(hero.p).getFirst().at.distanceTo(hero.p.position()) < 13, "Eight blocks behind: " + Tempests.of(hero.p).getFirst().at.distanceTo(hero.p.position())));
    }

    @GameTest(template = "rewind_empty", batch = "flight.tree.needle", timeoutTicks = 40)
    public static void aNarrowGapIsWorthTwelve(GameTestHelper h) {
        NewHero hero = hero(h, 14, FlightNodes.NEEDLE);
        for (int y = 5; y <= 9; y++) for (int z = 4; z <= 8; z++) { h.setBlock(4, y, z, Blocks.STONE); h.setBlock(6, y, z, Blocks.STONE); }
        hero.check(() -> up(hero, 4, 0, AHEAD));
        for (int i = 1; i <= 8; i++) hero.after(i, () -> { FlightService.setPlayerVelocity(hero.p, Vec3.ZERO); hero.p.setPos(hero.p.position().add(0, 0, 1)); });
        hero.finish(12, () -> { for (int y = 5; y <= 9; y++) for (int z = 4; z <= 8; z++) { h.setBlock(4, y, z, Blocks.AIR); h.setBlock(6, y, z, Blocks.AIR); } hero.ok(Height.fallen(hero.p) > 10, "Through, and as fast as twelve blocks: " + Height.fallen(hero.p)); });
    }

    @GameTest(template = "rewind_empty", batch = "flight.tree.echo", timeoutTicks = 60)
    public static void theLineTheyFlewCarriesWhoeverIsOnIt(GameTestHelper h) {
        NewHero hero = hero(h, 18, FlightNodes.ECHO);
        Pillager foe = hero.foe(0, 4, true);
        hero.check(() -> up(hero, .1, 10, AHEAD));
        for (int i = 1; i <= 12; i++) hero.after(i, () -> { FlightService.setPlayerVelocity(hero.p, Vec3.ZERO); hero.p.setPos(hero.p.position().add(0, 0, 1)); hero.p.setOnGround(false); });
        double[] most = {0};
        for (int i = 4; i <= 24; i++) hero.after(i, () -> most[0] = Math.max(most[0], foe.getDeltaMovement().z));
        hero.finish(24, () -> { hero.ok(FlightNodes.lines(hero.p) > 0, "It's still there"); hero.ok(most[0] > .4, "And so along it goes: " + most[0]); });
    }

    @GameTest(template = "rewind_empty", batch = "flight.tree.wings", timeoutTicks = 60)
    public static void borrowedWingsLetsThemGlide(GameTestHelper h) {
        NewHero hero = hero(h, 14, FlightNodes.WINGS), friend = new NewHero(h, ModAbilities.FLIGHT_ID, 5);
        friend.p.setPos(hero.p.position().add(2, 12, 0)); friend.p.setOnGround(false); friend.p.setDeltaMovement(0, -1, 0);
        hero.check(() -> FlightNodes.lendWings(hero.p, friend.p));
        hero.finish(10, () -> { Vec3 v = friend.p.getDeltaMovement(); friend.clean(); hero.ok(v.y >= -.25 && v.z > .2, "Along, and hardly down: " + v); });
    }

    // ---- Talon

    @GameTest(template = "rewind_empty", batch = "flight.style", timeoutTicks = 80)
    public static void talonLandsFromAboveAndLeavesThemHigher(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(0, 1.8, true);
        hero.check(() -> { hero.ok(FightingStyles.of(hero.p) == TalonStyle.STYLE, "It's got a style of its own"); hero.look(foe.getBoundingBox().getCenter()); FightingStyles.strikeInput(hero.p, foe.getId()); });
        hero.finish(8, () -> { hero.ok(hurt(foe) > .8 && hurt(foe) < 4, "A heel: " + hurt(foe)); hero.ok(hero.p.getDeltaMovement().y > .1, "And up off its shoulder: " + hero.p.getDeltaMovement()); });
    }

    // ---- Found by trying

    @GameTest(template = "rewind_empty", batch = "flight.hidden.blast", timeoutTicks = 40)
    public static void aBlastUnderThemThrowsThemUp(GameTestHelper h) {
        NewHero hero = real(h, 10);
        double y = hero.p.getY() + 4;
        hero.check(() -> { up(hero, 4, 0, Vec3.ZERO); h.getLevel().explode(null, hero.p.getX(), hero.p.getY() - 3, hero.p.getZ(), 3, net.minecraft.world.level.Level.ExplosionInteraction.NONE); });
        hero.finish(20, () -> { hero.ok(hero.p.getHealth() == hero.p.getMaxHealth(), "Not a scratch"); hero.ok(hero.p.getY() > y + 10 && Techniques.found(hero.p, ModAbilities.FLIGHT_ID, "ride_the_blast"), "Up they go: " + (hero.p.getY() - y)); });
    }

    @GameTest(template = "rewind_empty", batch = "flight.hidden.shave", timeoutTicks = 40)
    public static void aCloseShaveIsWorthEight(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        for (int y = 5; y <= 8; y++) for (int z = 2; z <= 14; z++) h.setBlock(6, y, z, Blocks.STONE);
        hero.check(() -> { up(hero, 4, 0, new Vec3(0, 0, 1.4)); hero.p.setPos(hero.p.position().add(-.05, 0, 0)); });
        for (int i = 1; i <= 8; i++) hero.after(i, () -> { FlightService.setPlayerVelocity(hero.p, Vec3.ZERO); hero.p.setPos(hero.p.position().add(0, 0, 1.4)); });
        hero.finish(12, () -> { for (int y = 5; y <= 8; y++) for (int z = 2; z <= 14; z++) h.setBlock(6, y, z, Blocks.AIR); hero.ok(Height.fallen(hero.p) > 6, "By the wall, and faster for it: " + Height.fallen(hero.p)); });
    }

    @GameTest(template = "rewind_empty", batch = "flight.hidden.mail", timeoutTicks = 40)
    public static void whatTheyDropInADiveKeepsTheirSpeed(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        hero.check(() -> {
            up(hero, 10, 8, new Vec3(0, -1.2, .2));
            var ball = EntityType.SNOWBALL.create(h.getLevel());
            ball.setOwner(hero.p); ball.setPos(hero.p.position()); ball.setDeltaMovement(0, 0, .5);
            hero.add(ball);
            hero.ok(ball.getDeltaMovement().y < -1, "It goes where they were going: " + ball.getDeltaMovement());
        });
        hero.finish(2, () -> { });
    }
}
