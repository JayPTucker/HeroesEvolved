package com.jayptucker.heroesevolved.cryo;

import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.Press;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.jayptucker.heroesevolved.cryo.CryoFixtures.*;
import static com.jayptucker.heroesevolved.newpower.NewHero.hurt;

/** The rule of Cryokinesis (ice keeps the moment: what is caught goes on with it when the ice breaks, the way it was turned), and the five moves on it. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class CryoStillsGameTests {
    // ---- The rule

    @GameTest(template = "rewind_empty", batch = "cryo.rule.arrow", timeoutTicks = 80)
    public static void anArrowStopsAndGoesOnTheWayItWasTurned(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(3, 5, true), shooter = hero.foe(-3, 6, true);
        Arrow[] arrow = new Arrow[1];
        hero.check(() -> { arrow[0] = hero.arrow(shooter, new Vec3(0, 1.4, 3), new Vec3(0, 0, -.8)); hero.ok(Stills.thing(hero.p, arrow[0]) != null, "It is caught"); });
        hero.after(10, () -> {
            Still s = Stills.holding(arrow[0]);
            hero.ok(s != null && arrow[0].position().distanceTo(s.at()) < .1 && hero.p.getHealth() == hero.p.getMaxHealth(), "It hangs there: " + arrow[0].position());
            hero.look(s.middle());
            hold(hero, PRISON);
        });
        hero.after(16, () -> hero.look(middle(foe)));
        hero.after(34, () -> hero.release(PRISON));
        hero.finish(50, () -> hero.ok(hurt(foe) > CryoMoves.level(hero.p) * .5 && Stills.of(hero.p).isEmpty(), "Turned to them, it is their arrow now: " + hurt(foe)));
    }

    @GameTest(template = "rewind_empty", batch = "cryo.rule.blow", timeoutTicks = 60)
    public static void aBlowIsWorthWhatItWasWorthAndHalfTheirLevel(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager swung = hero.foe(0, 2, true), foe = hero.foe(2.5, 2, true);
        hero.check(() -> { Still s = blow(hero, swung, 9, middle(foe)); Stills.crack(s, 1); });
        hero.finish(12, () -> { near(hero, hurt(foe), 9 + 6, "It lands on the other one"); hero.ok(hurt(swung) == 0, "And not on whoever swung it"); });
    }

    @GameTest(template = "rewind_empty", batch = "cryo.rule.cap", timeoutTicks = 60)
    public static void aBlowIsNeverWorthMoreThanTwenty(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager swung = hero.foe(0, 2, true), foe = hero.foe(2.5, 2, true);
        hero.check(() -> Stills.crack(blow(hero, swung, 80, middle(foe)), 1));
        hero.finish(12, () -> near(hero, hurt(foe), CryoGeometry.CAP + 6, "Capped"));
    }

    @GameTest(template = "rewind_empty", batch = "cryo.rule.clear", timeoutTicks = 60)
    public static void whoeverWasDoingNothingDoesNothing(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 4, true), other = hero.foe(0, 6, true);
        hero.check(() -> { foe.setTarget(null); foe.setDeltaMovement(Vec3.ZERO); Still s = Stills.foe(hero.p, foe); hero.ok(s != null && s.clear(), "Clear ice: " + (s == null ? null : s.act)); Stills.crack(s, 1); });
        hero.finish(20, () -> { near(hero, hurt(foe), CryoGeometry.CLEAR, "Three, and that is all"); hero.ok(hurt(other) == 0 && !CryoService.isFrozen(foe), "Nobody else, and it is out"); });
    }

    @GameTest(template = "rewind_empty", batch = "cryo.rule.runs", timeoutTicks = 80)
    public static void aRunnerRunsOnIntoWhoeverIsInTheWay(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        var husk = hero.add(EntityType.HUSK.create(h.getLevel()));
        husk.setPos(hero.at(5, 2, 6)); husk.setNoAi(false); husk.setTarget(hero.p);
        Pillager foe = hero.foe(3, 4, true);
        hero.check(() -> { Still s = Stills.foe(hero.p, husk); hero.ok(s != null && s.act == Still.Act.RUN, "It was running"); Stills.turn(s, foe.position().subtract(husk.position())); Stills.crack(s, 1); });
        hero.finish(24, () -> hero.ok(hurt(foe) > 6, "Into the other one: " + hurt(foe)));
    }

    @GameTest(template = "rewind_empty", batch = "cryo.rule.allowed", timeoutTicks = 40)
    public static void oneMoreThanTheyAreAllowedAndTheOldestMelts(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(0, 7, true);
        hero.check(() -> {
            Still first = null;
            for (int i = 0; i < 4; i++) { Still s = Stills.thing(hero.p, hero.arrow(foe, new Vec3(i - 2, 1.4, 4), new Vec3(0, 0, -.8))); if (first == null) first = s; }
            hero.ok(Stills.count(hero.p) == CryoGeometry.allowed(5) && !Stills.of(hero.p).contains(first), "Three at a time at first: " + Stills.count(hero.p));
        });
        hero.finish(20, () -> hero.ok(hero.p.getHealth() == hero.p.getMaxHealth() && hurt(foe) == 0, "The one that melted hurt nobody"));
    }

    @GameTest(template = "rewind_empty", batch = "cryo.rule.boss", timeoutTicks = 60)
    public static void aBossIsNeverHeldButItsBlowIs(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        var boss = EntityType.WITHER.create(h.getLevel());
        boss.setNoAi(true); boss.setPos(hero.at(5, 2, 7));
        hero.add(boss);
        hero.check(() -> {
            hero.ok(Stills.foe(hero.p, boss) == null && !CryoService.isFrozen(boss), "It shrugs that off");
            hero.ok(Stills.blow(hero.p, hero.p, boss, 9) != null, "The blow stays");
            hero.ok(Stills.blow(hero.p, hero.p, boss, 9) == null, "And one is all they get for eight seconds");
        });
        hero.finish(4, () -> { });
    }

    @GameTest(template = "rewind_empty", batch = "cryo.rule.melts", timeoutTicks = 40)
    public static void whenTheyLeaveItAllMelts(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 4, true);
        hero.check(() -> { Stills.foe(hero.p, foe); hero.ok(CryoService.isFrozen(foe), "Held"); CryoMoves.forget(hero.p); hero.ok(!CryoService.isFrozen(foe) && Stills.of(hero.p).isEmpty() && hurt(foe) == 0, "And let go, unhurt"); });
        hero.finish(4, () -> { });
    }

    @GameTest(template = "rewind_empty", batch = "cryo.rule.nudged", timeoutTicks = 60)
    public static void anyBlowOfTheirsOnAStillBreaksIt(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 4, true);
        hero.check(() -> { Stills.foe(hero.p, foe); StyleHits.hurt(hero.p, foe, 4); });
        hero.finish(10, () -> hero.ok(Stills.of(hero.p).isEmpty() && !CryoService.isFrozen(foe), "It broke"));
    }

    // ---- Ice Blast

    @GameTest(template = "rewind_empty", batch = "cryo.blast.arrow", timeoutTicks = 60)
    public static void oneBreathStopsAnArrow(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 9, true);
        Arrow[] arrow = new Arrow[1];
        hero.check(() -> { arrow[0] = hero.arrow(foe, new Vec3(0, 1.5, 6), new Vec3(0, 0, -.7)); hero.look(arrow[0].position()); tap(hero, BLAST); });
        hero.finish(16, () -> hero.ok(Stills.holding(arrow[0]) != null && hero.p.getHealth() == hero.p.getMaxHealth(), "In the ice, and nobody is hurt"));
    }

    @GameTest(template = "rewind_empty", batch = "cryo.blast.stream", timeoutTicks = 100)
    public static void heldTheStreamStopsThemInASecondAndAHalf(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 5, true);
        hero.check(() -> { foe.setTarget(hero.p); hero.look(middle(foe)); hold(hero, BLAST); });
        hero.after(20, () -> hero.ok(!CryoService.isFrozen(foe), "Not yet"));
        hero.finish(50, () -> { hero.release(BLAST); hero.ok(CryoService.isFrozen(foe) && Stills.holding(foe) != null, "And now they are: " + CryoService.frostAmount(foe)); });
    }

    @GameTest(template = "rewind_empty", batch = "cryo.blast.dodge", timeoutTicks = 40)
    public static void theBlowTheyDodgedHangsWhereTheyWere(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 2, true);
        hero.check(() -> { hero.ready(); Press.dodge(hero.p, foe); tap(hero, BLAST); });
        hero.finish(4, () -> hero.ok(Stills.of(hero.p).stream().anyMatch(s -> s.kind == Still.Kind.BLOW && s.source == foe), "Theirs now"));
    }

    @GameTest(template = "rewind_empty", batch = "cryo.blast.fan", timeoutTicks = 40)
    public static void sprintingItIsAFanAndStopsAllOfThem(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 9, true);
        hero.check(() -> { for (int i = -1; i <= 1; i++) hero.arrow(foe, new Vec3(i, 1.5, 5), new Vec3(0, 0, -.5)); hero.look(hero.p.getEyePosition().add(0, 0, 5)); hero.p.setSprinting(true); tap(hero, BLAST); });
        hero.finish(12, () -> hero.ok(Stills.count(hero.p) == 3, "Three: " + Stills.count(hero.p)));
    }

    // ---- Crystal Prison

    @GameTest(template = "rewind_empty", batch = "cryo.prison.none")
    public static void withNothingInTheIceItIsRefusedAndTheyAreToldWhy(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        hero.check(() -> { hero.ready(); hero.ok(hero.press(PRISON) != AbilityUseResult.SUCCESS && !hero.told.equals("nothing"), "Told: " + hero.told); });
        hero.clean(); h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "cryo.prison.melt", timeoutTicks = 40)
    public static void sneakingItMeltsAndNobodyIsHurt(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 4, true);
        hero.check(() -> { Stills.foe(hero.p, foe); hero.look(middle(foe)); hero.p.setShiftKeyDown(true); tap(hero, PRISON); hero.ok(Stills.of(hero.p).isEmpty() && !CryoService.isFrozen(foe) && hurt(foe) == 0, "Let go with care"); });
        hero.finish(4, () -> { });
    }

    @GameTest(template = "rewind_empty", batch = "cryo.prison.shove", timeoutTicks = 60)
    public static void sprintingItSlides(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 3, true);
        double was = foe.getZ();
        hero.check(() -> { Stills.foe(hero.p, foe); hero.look(middle(foe)); hero.p.setSprinting(true); tap(hero, PRISON); });
        hero.finish(16, () -> hero.ok(foe.getZ() - was > 2 && CryoService.isFrozen(foe), "Away over the floor, still in it: " + (foe.getZ() - was)));
    }

    @GameTest(template = "rewind_empty", batch = "cryo.prison.round", timeoutTicks = 60)
    public static void afterADodgeTheirBlowIsSwungRoundAndBrokenInTheirFace(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 2.4, true);
        hero.check(() -> { hero.ready(); Press.dodge(hero.p, foe); tap(hero, PRISON); });
        hero.finish(14, () -> hero.ok(hurt(foe) > 6, "Their own: " + hurt(foe)));
    }

    // ---- Glacial Sculpt

    @GameTest(template = "rewind_empty", batch = "cryo.sculpt.wall", timeoutTicks = 100)
    public static void aWallStopsWhatIsShotAtItAndGivesItBackWhenItBreaks(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 8, true);
        hero.check(() -> { hero.look(hero.at(5, 1.9, 5)); tap(hero, SCULPT); });
        hero.after(14, () -> { hero.ok(Sculpts.blocks(hero.p).size() >= 9, "Five wide and three high: " + Sculpts.blocks(hero.p).size()); hero.arrow(foe, new Vec3(0, 1.5, 6.5), new Vec3(0, 0, -.8)); });
        hero.after(24, () -> { hero.ok(Stills.count(hero.p) + Stills.of(hero.p).size() > 0, "It stuck"); hero.look(hero.at(5, 3.4, 5)); tap(hero, PRISON); });
        hero.finish(44, () -> hero.ok(Sculpts.blocks(hero.p).isEmpty() && hurt(foe) > 0, "Out of the front, and into them: " + hurt(foe)));
    }

    @GameTest(template = "rewind_empty", batch = "cryo.sculpt.restores", timeoutTicks = 60)
    public static void whenTheyLeaveThereIsNoIce(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        BlockPos[] one = new BlockPos[1];
        hero.check(() -> { hero.look(hero.at(5, 1.9, 5)); tap(hero, SCULPT); });
        hero.finish(20, () -> {
            one[0] = Sculpts.blocks(hero.p).getFirst();
            hero.ok(!h.getLevel().getBlockState(one[0]).isAir(), "It stands");
            CryoMoves.forget(hero.p);
            hero.ok(h.getLevel().getBlockState(one[0]).isAir(), "And it doesn't");
        });
    }

    // ---- Glacier Ride

    @GameTest(template = "rewind_empty", batch = "cryo.ride.glide", timeoutTicks = 60)
    public static void tappedItIsOneLongPush(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        double z = hero.p.getZ();
        hero.check(() -> { tap(hero, RIDE); hero.p.setDeltaMovement(Vec3.ZERO); });
        hero.after(3, () -> hero.ok(hero.p.getDeltaMovement().z > .5 && !CryoRideService.isRiding(hero.p), "On their way, and it is not the ride: " + hero.p.getDeltaMovement()));
        hero.finish(20, () -> { });
    }

    @GameTest(template = "rewind_empty", batch = "cryo.ride.speed", timeoutTicks = 60)
    public static void theirSpeedStaysWhereTheyStoppedAndWhoeverTouchesItHasIt(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        var wolf = com.jayptucker.heroesevolved.newpower.NewPowerSweepGameTests.friend(hero, -3, 2);
        hero.check(() -> { hero.p.setKnownMovement(new Vec3(0, 0, .5)); hero.p.setShiftKeyDown(true); tap(hero, RIDE); hero.ok(Stills.of(hero.p).size() == 1 && Stills.count(hero.p) == 0, "One, and it doesn't count: " + hero.told); });
        hero.after(26, () -> wolf.setPos(Stills.of(hero.p).getFirst().at()));
        hero.finish(30, () -> hero.ok(Stills.of(hero.p).isEmpty() && wolf.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED), "It is theirs now"));
    }

    // ---- Whiteout

    @GameTest(template = "rewind_empty", batch = "cryo.white.all", timeoutTicks = 60)
    public static void tappedEverythingBreaksAtOnce(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager swung = hero.foe(-3, 2, true), foe = hero.foe(0, 5, true);
        hero.check(() -> { for (int i = 0; i < 3; i++) blow(hero, swung, 5, middle(foe)).at = foe.position().add(i - 1, 0, -1.8); for (Still s : Stills.of(hero.p)) Stills.turn(s, middle(foe).subtract(s.middle())); tap(hero, WHITEOUT); });
        hero.finish(16, () -> { hero.ok(Stills.of(hero.p).isEmpty() && !Snows.snowing(hero.p), "All of it, and no snow"); hero.ok(hurt(foe) > 11, "And they are in the middle: " + hurt(foe)); });
    }

    @GameTest(template = "rewind_empty", batch = "cryo.white.snow", timeoutTicks = 100)
    public static void heldItSnowsAndStickingTakesAMoment(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 5, true);
        hero.check(() -> { foe.setTarget(hero.p); hero.look(hero.at(5, 2, 7)); hold(hero, WHITEOUT); });
        hero.after(12, () -> { hero.release(WHITEOUT); hero.ok(Snows.snowing(hero.p) && Stills.holding(foe) == null, "It snows, and nobody is stuck yet"); });
        hero.finish(12 + CryoGeometry.STICKS + 10, () -> hero.ok(Stills.holding(foe) != null, "And then they are"));
    }

    @GameTest(template = "rewind_empty", batch = "cryo.white.front", timeoutTicks = 60)
    public static void sprintingAFrontRollsOutAndSticksAsItGoes(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager near = hero.foe(0, 4, true), far = hero.foe(1, 8, true);
        hero.check(() -> { near.setTarget(hero.p); far.setTarget(hero.p); hero.p.setSprinting(true); tap(hero, WHITEOUT); });
        hero.after(6, () -> hero.ok(Stills.holding(near) != null && Stills.holding(far) == null, "One, and then the other"));
        hero.finish(14, () -> hero.ok(Stills.holding(far) != null, "The other"));
    }

    // ---- Dead Calm

    @GameTest(template = "rewind_empty", batch = "cryo.calm", timeoutTicks = 260)
    public static void withEveryStillTheyMayHaveItGoesDeadCalm(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 4, true), far = hero.foe(4, 9, true);
        hero.check(() -> {
            Bands.BANDS.pool(hero.p);
            for (int i = 0; i < CryoGeometry.allowed(12); i++) Stills.thing(hero.p, hero.arrow(far, new Vec3(i - 2, 1.4, 3), new Vec3(0, 0, .8)));
        });
        hero.after(4, () -> { hero.ready(); hero.press(BLAST); hero.press(PRISON); });
        hero.after(8, () -> { hero.ok(Bands.BANDS.surging(hero.p), "Dead calm: " + Stills.count(hero.p) + " " + Bands.BANDS.pool(hero.p).glow + " " + Bands.BANDS.ready(hero.p)); hero.ok(Stills.holding(foe) != null && Stills.holding(far) == null, "Whoever is near has stopped, past any limit"); hero.release(BLAST); hero.release(PRISON); });
        hero.finish(CryoGeometry.CALM_MOST + 10, () -> hero.ok(!Bands.BANDS.surging(hero.p), "It ends by itself"));
    }

    // ---- With others

    @GameTest(template = "rewind_empty", batch = "cryo.with.water", timeoutTicks = 100)
    public static void aFriendsWaveStopsAsItBreaksAndCrackedItGoesOn(GameTestHelper h) {
        NewHero hero = hero(h, 12), friend = new NewHero(h, com.jayptucker.heroesevolved.ability.registry.ModAbilities.HYDROKINESIS_ID, 12);
        Pillager foe = hero.foe(0, 9, true);
        hero.check(() -> { hero.ally(friend); friend.p.setPos(hero.at(5, 2, 2)); friend.look(hero.at(5, 3, 11)); friend.ready(); friend.press("hydro_crashing_wave"); friend.release("hydro_crashing_wave"); });
        hero.after(8, () -> { hero.look(hero.at(5, 3, 6)); hero.ok(com.jayptucker.heroesevolved.hydro.Waters.hold(hero.p, CryoGeometry.BREATH), "It stops"); });
        hero.after(40, () -> { hero.ok(hurt(foe) == 0, "And stays: " + hurt(foe)); hero.ready(); hero.press(PRISON); hero.release(PRISON); hero.look(hero.at(5, 3, 11)); });
        hero.finish(75, () -> { friend.clean(); hero.ok(hurt(foe) > 0, "And goes on breaking: " + hero.told); });
    }
}
