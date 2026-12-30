package com.jayptucker.heroesevolved.phasing;

import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.village.PlayerBuilt;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.jayptucker.heroesevolved.newpower.NewHero.hurt;
import static com.jayptucker.heroesevolved.phasing.GeoFixtures.*;

/** The rule of Geokinesis (every stone that goes up leaves a hole its own shape, and the hole is yours too), and the five moves on it. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class GeoHolesGameTests {
    // ---- The rule

    @GameTest(template = "rewind_empty", batch = "geo.rule.lift", timeoutTicks = 60)
    public static void aStoneLiftedLeavesItsHoleAndHits(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 6, true);
        hero.check(() -> { hero.look(middle(foe)); tap(hero, ROCK); });
        hero.finish(20, () -> {
            near(hero, hurt(foe), blow(GeoGeometry.STONE, 12), "The stone");
            hero.ok(Pits.open(hero.p).size() == 1 && Pits.open(hero.p).getFirst().dug, "One hole, really dug");
            hero.ok(h.getLevel().getBlockState(under(hero.p, 0, 2)).isAir(), "Two ahead of them, where it was");
        });
    }

    @GameTest(template = "rewind_empty", batch = "geo.rule.shut", timeoutTicks = 100)
    public static void whoeverIsInAHoleIsStuckAndShuttingItHurtsThemAndPutsThemOut(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 4, true);
        double floor = foe.getY();
        hero.check(() -> pit(hero.p, 1, 0, 4));
        hero.after(4, () -> {
            hero.ok(DensityService.embedded(foe) && foe.getY() < floor - .5, "In it to the waist: " + (foe.getY() - floor));
            // Far off, so the stamp itself doesn't reach.
            tap(hero, STAMP);
        });
        hero.after(4 + GeoGeometry.WARN - 2, () -> hero.ok(hurt(foe) == 0, "The edge lights first, for half a second"));
        hero.finish(4 + GeoGeometry.WARN + 4, () -> {
            near(hero, hurt(foe), GeoGeometry.shut(12), "It shuts on them");
            hero.ok(!DensityService.embedded(foe) && foe.getY() >= floor - .01, "And they are out of it: " + (foe.getY() - floor));
            hero.ok(h.getLevel().getBlockState(under(hero.p, 0, 4)).is(Blocks.STONE) && Pits.open(hero.p).isEmpty(), "The ground is whole again");
        });
    }

    @GameTest(template = "rewind_empty", batch = "geo.rule.allowed", timeoutTicks = 60)
    public static void oneMoreThanTheyAreAllowedAndTheOldestShutsByItself(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(-3, 2, true);
        hero.check(() -> pit(hero.p, 1, -3, 2));
        hero.after(4, () -> { hero.ok(DensityService.embedded(foe), "Somebody is in the first"); pit(hero.p, 1, -1, 3); pit(hero.p, 1, 1, 3); pit(hero.p, 1, 3, 2); });
        hero.finish(10, () -> {
            hero.ok(Pits.open(hero.p).size() == GeoGeometry.allowed(5), "Three at a time at first: " + Pits.open(hero.p).size());
            hero.ok(hurt(foe) == 0 && !DensityService.embedded(foe), "Shut by itself, it hurts nobody: " + hurt(foe));
        });
    }

    @GameTest(template = "rewind_empty", batch = "geo.rule.built", timeoutTicks = 60)
    public static void groundSomebodyBuiltIsNeverDugAndWorksAllTheSame(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 4, true);
        double floor = foe.getY();
        BlockPos at = under(hero.p, 0, 4);
        PlayerBuilt.mark(h.getLevel(), at);
        hero.check(() -> pit(hero.p, 1, 0, 4));
        hero.after(4, () -> {
            hero.ok(h.getLevel().getBlockState(at).is(Blocks.STONE) && !Pits.open(hero.p).getFirst().dug, "Their floor is as it was");
            hero.ok(DensityService.embedded(foe) && foe.getY() < floor - .5, "And they are in it to the waist: " + (foe.getY() - floor));
            Pits.shut(Pits.open(hero.p).getFirst(), Pits.How.HARD, 1);
        });
        hero.finish(8, () -> near(hero, hurt(foe), GeoGeometry.shut(12), "It shuts on them as well"));
    }

    @GameTest(template = "rewind_empty", batch = "geo.rule.friend", timeoutTicks = 60)
    public static void aStepComesUpUnderAFriend(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        var wolf = friend(hero, 0, 4);
        double floor = wolf.getY();
        hero.check(() -> pit(hero.p, 1, 0, 4, 0, 7));
        hero.finish(8, () -> {
            hero.ok(!DensityService.embedded(wolf) && wolf.getY() >= floor - .01, "It never goes in: " + (wolf.getY() - floor));
            hero.ok(h.getLevel().getBlockState(under(hero.p, 0, 4)).is(Blocks.STONE) && h.getLevel().getBlockState(under(hero.p, 0, 7)).isAir(), "One step up, and the rest is still a hole");
        });
    }

    @GameTest(template = "rewind_empty", batch = "geo.rule.stuck", timeoutTicks = 60)
    public static void whatHitsThemInTheGroundHitsHalfAsHardAgain(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager in = hero.foe(0, 4, true), out = hero.foe(3, 4, true);
        hero.check(() -> pit(hero.p, 1, 0, 4));
        hero.finish(4, () -> {
            StyleHits.hurt(hero.p, in, 8); StyleHits.hurt(hero.p, out, 8);
            near(hero, hurt(in), hurt(out) * GeoGeometry.STUCK, "In the ground");
        });
    }

    @GameTest(template = "rewind_empty", batch = "geo.rule.safe", timeoutTicks = 60)
    public static void nobodyGoesStraightBackInAndABossOnlyStumbles(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(-2, 4, true);
        var boss = EntityType.WITHER.create(h.getLevel());
        boss.setNoAi(true); boss.setPos(hero.p.position().add(3, 0, 5)); boss.setOnGround(true);
        hero.add(boss);
        double floor = boss.getY();
        hero.check(() -> { pit(hero.p, 1, -2, 4); pit(hero.p, 1, 3, 5); });
        hero.after(4, () -> { hero.ok(DensityService.embedded(foe), "In"); DensityService.release(foe); Pits.safe(foe); });
        hero.finish(10, () -> {
            hero.ok(!DensityService.embedded(foe), "Not straight back in");
            hero.ok(!DensityService.embedded(boss) && boss.getY() >= floor - .01 && boss.getHealth() < boss.getMaxHealth(), "A boss is hurt by the step, and that is all");
        });
    }

    @GameTest(template = "rewind_empty", batch = "geo.rule.whole", timeoutTicks = 40)
    public static void whenTheyLeaveTheGroundIsWhole(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        hero.check(() -> pit(hero.p, 2, 0, 4, 1, 4));
        hero.finish(4, () -> {
            hero.ok(h.getLevel().getBlockState(under(hero.p, 0, 4).below()).isAir(), "Two deep");
            DensityService.forget(hero.p);
            hero.ok(h.getLevel().getBlockState(under(hero.p, 0, 4)).is(Blocks.STONE) && h.getLevel().getBlockState(under(hero.p, 1, 4).below()).is(Blocks.STONE), "All of it back");
        });
    }

    // ---- Rock Strike

    @GameTest(template = "rewind_empty", batch = "geo.rock.boulder", timeoutTicks = 80)
    public static void heldItGrowsToABoulderAndSoDoesTheHole(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 7, true);
        hero.check(() -> { hero.look(middle(foe)); hold(hero, ROCK); });
        hero.after(GeoGeometry.GROWN + 2, () -> hero.release(ROCK));
        hero.finish(GeoGeometry.GROWN + 20, () -> {
            near(hero, hurt(foe), blow(GeoGeometry.BOULDER, 12), "The boulder");
            Pits.Pit pit = Pits.open(hero.p).getFirst();
            hero.ok(pit.cells.size() == 4 && pit.depth == 2, "Two by two, and two deep: " + pit.cells.size());
        });
    }

    @GameTest(template = "rewind_empty", batch = "geo.rock.pebble", timeoutTicks = 40)
    public static void withNoEarthUnderfootItIsAPebble(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        ground(h, Blocks.OAK_PLANKS);
        Pillager foe = hero.foe(0, 6, true);
        hero.check(() -> { hero.look(middle(foe)); tap(hero, ROCK); });
        hero.finish(16, () -> {
            near(hero, hurt(foe), blow(GeoGeometry.STONE * GeoGeometry.PEBBLE, 12), "A pebble");
            hero.ok(Pits.of(hero.p).isEmpty(), "And no hole");
        });
    }

    @GameTest(template = "rewind_empty", batch = "geo.rock.under", timeoutTicks = 60)
    public static void sneakingItComesOutFromUnderThem(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 6, true);
        hero.check(() -> { hero.look(middle(foe)); hero.p.setShiftKeyDown(true); tap(hero, ROCK); });
        hero.finish(GeoGeometry.WARN + 3, () -> hero.ok(DensityService.embedded(foe), "And they are in the hole"));
    }

    @GameTest(template = "rewind_empty", batch = "geo.rock.between", timeoutTicks = 60)
    public static void afterADodgeTheirNextBlowLandsOnTheStone(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 3, true);
        hero.check(() -> { Press.dodge(hero.p, foe); hero.look(middle(foe)); tap(hero, ROCK); });
        hero.after(5, () -> hero.ok(Lifts.blocks(hero.p, hero.p.damageSources().mobAttack(foe)), "It lands on that"));
        hero.finish(20, () -> hero.ok(hurt(foe) > 0, "And then the stone goes to them"));
    }

    // ---- Earth Stamp

    @GameTest(template = "rewind_empty", batch = "geo.stamp.all", timeoutTicks = 80)
    public static void heldTheyAllShutOneAfterAnother(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager one = hero.foe(-2, 4, true), two = hero.foe(0, 5, true), three = hero.foe(2, 6, true);
        hero.check(() -> { pit(hero.p, 1, -2, 4); pit(hero.p, 1, 0, 5); pit(hero.p, 1, 2, 6); });
        hero.after(4, () -> hold(hero, STAMP));
        hero.after(4 + GeoGeometry.WARN + 3, () -> hero.ok(hurt(one) > 0 && hurt(three) == 0, "The nearest first"));
        hero.after(30, () -> hero.release(STAMP));
        hero.finish(42, () -> hero.ok(hurt(one) > 0 && hurt(two) > 0 && hurt(three) > 0 && Pits.open(hero.p).isEmpty(), "And then all of them"));
    }

    @GameTest(template = "rewind_empty", batch = "geo.stamp.gentle", timeoutTicks = 60)
    public static void sneakingItIsPutBackAndNobodyIsHurt(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 5, true);
        hero.check(() -> pit(hero.p, 1, 0, 5));
        hero.after(4, () -> { hero.p.setShiftKeyDown(true); hero.look(foe.position()); tap(hero, STAMP); });
        hero.finish(6 + GeoGeometry.WARN + 2, () -> hero.ok(hurt(foe) == 0 && !DensityService.embedded(foe) && h.getLevel().getBlockState(under(hero.p, 0, 5)).is(Blocks.STONE), "Whole, and so are they"));
    }

    @GameTest(template = "rewind_empty", batch = "geo.stamp.none")
    public static void sneakingWithNoneOpenIsRefusedAndTheyAreToldWhy(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        hero.check(() -> { hero.p.setShiftKeyDown(true); hero.ready(); hero.ok(hero.press(STAMP) != AbilityUseResult.SUCCESS && !hero.told.equals("nothing"), "Refused: " + hero.told); });
        hero.clean(); h.succeed();
    }

    // ---- Pillar

    @GameTest(template = "rewind_empty", batch = "geo.pillar.up", timeoutTicks = 60)
    public static void aColumnThrowsThemAndLeavesItsShaft(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 6, true);
        hero.check(() -> { hero.look(foe.position()); tap(hero, PILLAR); });
        hero.finish(20, () -> {
            hero.ok(hurt(foe) > 0, "It hits whoever is over it");
            var made = Earthworks.of(hero.p);
            hero.ok(made.size() == 1 && Earthworks.cells(made.getFirst()).size() == GeoGeometry.TALL, "Three high");
            hero.ok(Pits.open(hero.p).size() == 1 && Pits.open(hero.p).getFirst().depth == GeoGeometry.SHAFT, "Beside the shaft it came from, two deep");
        });
    }

    @GameTest(template = "rewind_empty", batch = "geo.pillar.wall", timeoutTicks = 60)
    public static void sneakingItIsAWallWithItsTrenchOnTheirSide(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        hero.check(() -> { hero.look(hero.p.position().add(0, 0, 4)); hero.p.setShiftKeyDown(true); tap(hero, PILLAR); });
        hero.finish(20, () -> {
            var wall = Earthworks.of(hero.p);
            hero.ok(wall.size() == 1 && Earthworks.shape(wall.getFirst()) == Earthworks.Shape.WALL, "A wall");
            double at = Earthworks.middle(wall.getFirst()).z;
            hero.ok(!Pits.open(hero.p).isEmpty() && Pits.open(hero.p).getFirst().middle().z > at, "And the trench is beyond it");
        });
    }

    // ---- Earth Shackle

    @GameTest(template = "rewind_empty", batch = "geo.shackle.knees", timeoutTicks = 60)
    public static void theGroundTakesTheirKneesAndHeldTheirChin(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager knees = hero.foe(0, 5, true);
        double floor = knees.getY();
        hero.check(() -> { hero.look(middle(knees)); hold(hero, SHACKLE); });
        hero.after(5, () -> hero.ok(DensityService.embedded(knees) && knees.getY() > floor - .9, "To the knees: " + (knees.getY() - floor)));
        hero.finish(24, () -> {
            hero.release(SHACKLE);
            hero.ok(knees.getY() < floor - 1.2, "Held, to the chin: " + (knees.getY() - floor));
        });
    }

    @GameTest(template = "rewind_empty", batch = "geo.shackle.tunnel", timeoutTicks = 60)
    public static void inTheAirTheyGoUnderAndAPressBringsThemUp(GameTestHelper h) {
        NewHero hero = hero(h, 12, true);
        double floor = hero.p.getY();
        hero.check(() -> { hero.lift(1.2); tap(hero, SHACKLE); });
        hero.after(16, () -> hero.ok(DensityService.sinking(hero.p) && hero.p.getY() < floor - .5, "Under: " + (hero.p.getY() - floor)));
        hero.after(20, () -> { tap(hero, STAMP); });
        hero.finish(26, () -> hero.ok(!DensityService.sinking(hero.p) && hero.p.getY() >= floor - 1.01, "Any of them brings them up: " + (hero.p.getY() - floor)));
    }

    @GameTest(template = "rewind_empty", batch = "geo.shackle.surf")
    public static void sprintingTheySurfAndEndingItLeavesTheirOwnSpeedAlone(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        hero.check(() -> {
            hero.p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED, 400, 1));
            double own = hero.p.getAttributeValue(Attributes.MOVEMENT_SPEED);
            hero.ok(GeoMoves.press(hero.p, GeoMoves.Move.SHACKLE, Press.SPRINT) && Earthworks.surfing(hero.p) && hero.p.getAttributeValue(Attributes.MOVEMENT_SPEED) > own, "The ground carries them");
            hero.ok(Earthworks.surf(hero.p, 3) && !Earthworks.surfing(hero.p) && Math.abs(hero.p.getAttributeValue(Attributes.MOVEMENT_SPEED) - own) < 1e-6, "And only the surf's speed goes");
        });
        hero.clean(); h.succeed();
    }

    // ---- Rising Mountain

    @GameTest(template = "rewind_empty", batch = "geo.mountain.up", timeoutTicks = 120, skyAccess = true)
    public static void aDiscTearsFreeWithEveryoneOnItAndGoesBackInItsOwnHole(GameTestHelper h) {
        NewHero hero = hero(h, 14);
        Pillager foe = hero.foe(1, 6, true);
        double floor = foe.getY();
        hero.check(() -> { hero.look(foe.position()); tap(hero, MOUNTAIN); });
        hero.after(GeoGeometry.MOUNTAIN_WARN - 2, () -> hero.ok(foe.getY() < floor + .3, "It warns them first"));
        hero.after(GeoGeometry.MOUNTAIN_WARN + GeoGeometry.RISES, () -> hero.ok(foe.getY() > floor + 2.5, "Up it goes, with them on it: " + (foe.getY() - floor)));
        hero.finish(80, () -> {
            near(hero, hurt(foe), blow(GeoGeometry.MOUNTAIN, 14), "And slams back");
            hero.ok(h.getLevel().getBlockState(under(hero.p, 1, 6)).is(Blocks.STONE), "Into its own hole: " + h.getLevel().getBlockState(under(hero.p, 1, 6)));
        });
    }

    @GameTest(template = "rewind_empty", batch = "geo.mountain.boss", timeoutTicks = 100, skyAccess = true)
    public static void aBossStaysOnTheGround(GameTestHelper h) {
        NewHero hero = hero(h, 14);
        var boss = EntityType.WITHER.create(h.getLevel());
        boss.setNoAi(true); boss.setPos(hero.p.position().add(0, 0, 6)); boss.setOnGround(true);
        hero.add(boss);
        double floor = boss.getY();
        hero.check(() -> { hero.look(boss.position()); tap(hero, MOUNTAIN); });
        hero.finish(GeoGeometry.MOUNTAIN_WARN + GeoGeometry.RISES, () -> hero.ok(boss.getY() < floor + .5 && boss.getHealth() < boss.getMaxHealth(), "Hurt, and not lifted: " + (boss.getY() - floor)));
    }

    @GameTest(template = "rewind_empty", batch = "geo.mountain.crack", timeoutTicks = 80)
    public static void sprintingACrackRunsAheadOpening(GameTestHelper h) {
        NewHero hero = hero(h, 14);
        Pillager foe = hero.foe(0, 6, true);
        hero.check(() -> { hero.p.setSprinting(true); hero.look(hero.p.position().add(0, 1.6, 8)); tap(hero, MOUNTAIN); });
        hero.finish(24, () -> hero.ok(hurt(foe) > 0 && !Pits.open(hero.p).isEmpty() && Pits.open(hero.p).getFirst().cells.size() >= 5, "A trench: " + Pits.of(hero.p).stream().map(k -> k.cells.size()).toList()));
    }

    // ---- The fist, and Planted

    @GameTest(template = "rewind_empty", batch = "geo.planted", timeoutTicks = 80)
    public static void standStillAndStoneClosesOverTheirBoots(GameTestHelper h) {
        NewHero hero = hero(h, 12), deep = new NewHero(h, com.jayptucker.heroesevolved.ability.registry.ModAbilities.PHASING_ID, 12, GeoNodes.SEI_PING_MA);
        deep.p.setPos(hero.p.position().add(3, 0, 0));
        DensityService.track(deep.p);
        hero.after(GeoGeometry.PLANTS / 2 + 4, () -> hero.ok(DensityService.fullRoot(deep.p) && !DensityService.fullRoot(hero.p), "Sei Ping Ma: twice as soon"));
        hero.finish(GeoGeometry.PLANTS + 4, () -> {
            boolean planted = DensityService.fullRoot(hero.p) && DensityService.anchored(hero.p);
            double hits = GeoMoves.strength(hero.p);
            deep.clean();
            hero.ok(planted && hits == GeoGeometry.PLANTED, "Planted, a quarter harder: " + hits);
        });
    }

    @GameTest(template = "rewind_empty", batch = "geo.broken", timeoutTicks = 120)
    public static void withEveryHoleOpenTheGroundComesApart(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(0, 6, true);
        hero.check(() -> { Plates.PLATES.pool(hero.p); pit(hero.p, 1, -3, 2); pit(hero.p, 1, 3, 2); pit(hero.p, 1, -3, 4); });
        // Each lights a plate as it opens.
        hero.after(30, () -> {
            hero.ready();
            hold(hero, ROCK);
            hero.ready();
            hero.press(STAMP);
            hero.ok(Plates.PLATES.surging(hero.p), "Both keys: " + Plates.PLATES.pool(hero.p).glow);
            hero.release(ROCK); hero.release(STAMP);
        });
        hero.after(34, () -> { hero.look(foe.position()); hero.ready(); hero.press(STAMP); hero.release(STAMP); });
        hero.after(42, () -> hero.ok(DensityService.embedded(foe), "A look, and the slab they stand on drops"));
        hero.after(50, () -> Plates.PLATES.endSurge(hero.p));
        hero.finish(56, () -> hero.ok(DensityService.embedded(hero.p) && Plates.PLATES.spent(hero.p) && hurt(foe) > 0, "It all drops level, with their own feet in it"));
    }
}
