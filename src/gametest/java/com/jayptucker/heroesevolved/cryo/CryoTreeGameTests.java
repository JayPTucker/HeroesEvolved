package com.jayptucker.heroesevolved.cryo;

import com.jayptucker.heroesevolved.newpower.NewHero;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.jayptucker.heroesevolved.cryo.CryoFixtures.*;
import static com.jayptucker.heroesevolved.newpower.NewHero.hurt;

/** Cryokinesis's tree, what nobody tells them, and what its Ultimates keep. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class CryoTreeGameTests {
    /** A blow on the cryokinetic, through the ice's own hook: this server's difficulty scales a mob's blow on a player to nothing. */
    private static LivingIncomingDamageEvent swing(NewHero hero, net.minecraft.world.entity.LivingEntity by, float amount) {
        var event = new LivingIncomingDamageEvent(hero.p, new DamageContainer(hero.p.damageSources().mobAttack(by), amount));
        StillEvents.damage(event);
        return event;
    }
    private static Still arrow(NewHero hero, Pillager by, double x, double y, double z, Vec3 way) { Still s = Stills.thing(hero.p, hero.arrow(by, new Vec3(x, y, z), way)); hero.ok(s != null, "Fixture: an arrow in the ice"); return s; }

    // ---- Sculptor

    @GameTest(template = "rewind_empty", batch = "cryo.tree.lance", timeoutTicks = 80)
    public static void theLanceTakesThemAlong(GameTestHelper h) {
        NewHero hero = hero(h, 12, CryoNodes.LANCE);
        Pillager foe = hero.foe(0, 4, true);
        hero.check(() -> { hero.look(middle(foe)); tap(hero, CryoNodes.LANCE); });
        hero.finish(40, () -> hero.ok(hurt(foe) > 7, "It hits: " + hurt(foe)));
    }

    @GameTest(template = "rewind_empty", batch = "cryo.tree.fracture", timeoutTicks = 60)
    public static void aCrackRunsOnToTheNext(GameTestHelper h) {
        NewHero hero = hero(h, 12, CryoNodes.FRACTURE);
        Pillager foe = hero.foe(0, 9, true);
        Still[] s = new Still[3];
        hero.check(() -> { for (int i = 0; i < 3; i++) s[i] = arrow(hero, foe, -3 + i * 3, 1.4, 3, new Vec3(0, 0, -.8)); for (Still k : s) Stills.turn(k, new Vec3(0, 1, 0)); Stills.crack(s[0], 1); });
        hero.after(7, () -> hero.ok(Stills.of(hero.p).size() == 2, "The first: " + Stills.of(hero.p).size()));
        hero.finish(34, () -> hero.ok(Stills.of(hero.p).isEmpty(), "And then the rest, one by one"));
    }

    @GameTest(template = "rewind_empty", batch = "cryo.tree.blackice", timeoutTicks = 60)
    public static void onBlackIceItGoesOnSliding(GameTestHelper h) {
        NewHero hero = hero(h, 12, CryoNodes.BLACK_ICE);
        var husk = hero.add(EntityType.HUSK.create(h.getLevel()));
        husk.setPos(hero.at(5, 2, 9)); husk.setTarget(hero.p);
        double z = husk.getZ();
        hero.check(() -> hero.ok(Stills.foe(hero.p, husk) != null, "Caught"));
        hero.finish(16, () -> hero.ok(z - husk.getZ() > 1 && CryoService.isFrozen(husk), "The way it was going: " + (z - husk.getZ())));
    }

    @GameTest(template = "rewind_empty", batch = "cryo.tree.halfpipe", timeoutTicks = 80)
    public static void aHalfpipeSendsItBack(GameTestHelper h) {
        NewHero hero = hero(h, 14, CryoNodes.HALFPIPE);
        Pillager foe = hero.foe(0, 9, true);
        Arrow[] a = new Arrow[1];
        hero.check(() -> { hero.look(hero.at(5, 1.9, 5)); tap(hero, SCULPT); });
        hero.after(14, () -> a[0] = hero.arrow(foe, new Vec3(0, 1.5, 6), new Vec3(0, 0, -.8)));
        hero.finish(20, () -> hero.ok(Stills.of(hero.p).isEmpty() && a[0].getOwner() == hero.p, "Back the way it came, and theirs"));
    }

    @GameTest(template = "rewind_empty", batch = "cryo.tree.wheel", timeoutTicks = 100)
    public static void theWheelBringsEveryStillHome(GameTestHelper h) {
        NewHero hero = hero(h, 12, CryoNodes.WHEEL);
        Pillager foe = hero.foe(0, 7, true);
        hero.check(() -> { Stills.foe(hero.p, foe); hero.look(middle(foe)); tap(hero, CryoNodes.WHEEL); });
        hero.finish(62, () -> hero.ok(CryoService.isFrozen(foe) && foe.distanceTo(hero.p) < 5, "In front of them: " + foe.distanceTo(hero.p)));
    }

    // ---- Glacier

    @GameTest(template = "rewind_empty", batch = "cryo.tree.armor", timeoutTicks = 60)
    public static void sixPlatesTakeSixBlowsAndGiveThemBack(GameTestHelper h) {
        NewHero hero = hero(h, 12, CryoNodes.ARMOR);
        Pillager foe = hero.foe(0, 3, true);
        hero.check(() -> {
            tap(hero, CryoNodes.ARMOR);
            for (int i = 0; i < 6; i++) hero.ok(swing(hero, foe, 6).isCanceled(), "Plate " + i);
            hero.ok(!swing(hero, foe, 6).isCanceled() && CryoNodes.kept(hero.p) == 6, "And no seventh");
            hero.look(middle(foe));
            hero.press(CryoNodes.ARMOR);
        });
        hero.finish(16, () -> hero.ok(hurt(foe) > 6, "They have them back: " + hurt(foe)));
    }

    @GameTest(template = "rewind_empty", batch = "cryo.tree.storage")
    public static void aShoveGoesIntoTheBoxInstead(GameTestHelper h) {
        NewHero hero = hero(h, 12, CryoNodes.STORAGE);
        hero.check(() -> {
            hero.ok(CryoNodes.stores(hero.p, 1, new Vec3(0, 0, 1)) && Stills.count(hero.p) == 1, "In a block by their foot");
            hero.ok(!CryoNodes.stores(hero.p, 1, new Vec3(0, 0, 1)), "One every eight seconds");
        });
        hero.clean(); h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "cryo.tree.spring", timeoutTicks = 80)
    public static void theyComeOutWithTheHealthTheyWentInWith(GameTestHelper h) {
        NewHero hero = hero(h, 18, CryoNodes.COCOON, CryoNodes.SPRING);
        hero.check(() -> { hero.p.setHealth(10); tap(hero, CryoNodes.COCOON); hero.ok(CryoTechniqueService.preserved(hero.p), "Shut in"); hero.p.setHealth(4); });
        hero.finish(14, () -> { hero.press(CryoNodes.COCOON); near(hero, hero.p.getHealth(), 16, "What they had, and three hearts"); });
    }

    // ---- Winterbinder

    @GameTest(template = "rewind_empty", batch = "cryo.tree.icicles", timeoutTicks = 40)
    public static void theShardsGoWithIt(GameTestHelper h) {
        NewHero hero = hero(h, 12, CryoNodes.ICICLES);
        Pillager by = hero.foe(-3, 8, true), foe = hero.foe(1.5, 3, true);
        hero.check(() -> { Still s = arrow(hero, by, 0, 1.2, 3, new Vec3(0, 0, -.8)); Stills.turn(s, new Vec3(-1, 0, 0)); Stills.crack(s, 1); });
        hero.finish(8, () -> hero.ok(hurt(foe) > 1 && hurt(foe) < 6, "A scratch: " + hurt(foe)));
    }

    @GameTest(template = "rewind_empty", batch = "cryo.tree.stars", timeoutTicks = 60)
    public static void whatHappensToOneOfTheFourHappensToAll(GameTestHelper h) {
        NewHero hero = hero(h, 12, CryoNodes.STARS);
        Pillager one = hero.foe(0, 5, true), two = hero.foe(3, 5, true), three = hero.foe(-3, 6, true);
        hero.check(() -> { hero.look(middle(one)); tap(hero, CryoNodes.STARS); hero.ok(CryoNodes.sharing(hero.p) == 3, "Three share it: " + CryoNodes.sharing(hero.p)); one.setTarget(hero.p); Still s = Stills.foe(hero.p, one); Stills.crack(s, 1); });
        hero.finish(10, () -> hero.ok(hurt(two) > 5 && hurt(three) > 5, "Both of the others: " + hurt(two) + ", " + hurt(three)));
    }

    @GameTest(template = "rewind_empty", batch = "cryo.tree.ricochet", timeoutTicks = 40)
    public static void oneBreaksTheNext(GameTestHelper h) {
        NewHero hero = hero(h, 12, CryoNodes.RICOCHET);
        Pillager swung = hero.foe(0, 2, true);
        hero.check(() -> { Still a = blow(hero, swung, 5, hero.p.position().add(5, 1, 1)), b = blow(hero, swung, 5, hero.p.position().add(0, 1, 9)); Stills.put(a, hero.p.position().add(-3, 0, 6)); Stills.put(b, hero.p.position().add(-1, 0, 6)); Stills.turn(a, new Vec3(1, 0, 0)); Stills.crack(a, 1); });
        hero.finish(14, () -> hero.ok(Stills.of(hero.p).isEmpty(), "Both"));
    }

    @GameTest(template = "rewind_empty", batch = "cryo.tree.double", timeoutTicks = 60)
    public static void aDoubleTakeLandsAgainHalfAsHard(GameTestHelper h) {
        NewHero hero = hero(h, 12, CryoNodes.DOUBLE_TAKE);
        Pillager swung = hero.foe(0, 2, true), foe = hero.foe(2.5, 2, true);
        foe.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        hero.check(() -> Stills.crack(blow(hero, swung, 8, middle(foe)), 1));
        hero.finish(30, () -> hero.ok(hurt(foe) > 14 * 1.2, "Once and a half: " + hurt(foe)));
    }

    @GameTest(template = "rewind_empty", batch = "cryo.tree.fault", timeoutTicks = 40)
    public static void itStillCountsAsTheirs(GameTestHelper h) {
        NewHero hero = hero(h, 14, CryoNodes.FAULT);
        Pillager swung = hero.foe(0, 2, true), foe = hero.foe(2.5, 2, true);
        hero.check(() -> Stills.crack(blow(hero, swung, 8, middle(foe)), 1));
        hero.finish(10, () -> hero.ok(foe.getTarget() == swung, "They know who to blame: " + foe.getTarget()));
    }

    @GameTest(template = "rewind_empty", batch = "cryo.tree.zero", timeoutTicks = 100)
    public static void absoluteZeroKeepsWhatEachWasDoing(GameTestHelper h) {
        NewHero hero = hero(h, 20, CryoNodes.ZERO);
        Pillager one = hero.foe(-2, 5, true), two = hero.foe(2, 5, true);
        hero.check(() -> { one.setTarget(hero.p); two.setTarget(hero.p); tap(hero, CryoNodes.ZERO); });
        hero.finish(44, () -> hero.ok(Stills.holding(one) != null && Stills.holding(two) != null && Stills.count(hero.p) == 0, "Both, over any limit: " + Stills.of(hero.p).size()));
    }

    // ---- What nobody tells them

    @GameTest(template = "rewind_empty", batch = "cryo.hidden.sender", timeoutTicks = 60)
    public static void straightBackToWhoeverShotIt(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 7, true);
        hero.check(() -> { Still s = arrow(hero, foe, 0, 1.3, 3, new Vec3(0, 0, -1)); Stills.turn(s, middle(foe).subtract(s.at())); float worth = s.blow(); Stills.crack(s, 1); hero.ok(worth > 0, "Worth " + worth); });
        hero.finish(20, () -> hero.ok(hurt(foe) >= 10, "Twice as hard: " + hurt(foe)));
    }

    @GameTest(template = "rewind_empty", batch = "cryo.hidden.cradle", timeoutTicks = 40)
    public static void threeInALineAndOnlyTheLastOneGoes(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager swung = hero.foe(-3, 2, true), foe = hero.foe(0, 8, true);
        hero.check(() -> {
            Still first = null;
            for (int i = 0; i < 3; i++) { Still s = blow(hero, swung, 5, hero.p.position().add(0, 1, 20)); Stills.put(s, hero.p.position().add(0, 0, 3 + i * 1.3)); Stills.turn(s, new Vec3(0, 0, 1)); if (first == null) first = s; }
            Stills.crack(first, 1);
        });
        hero.finish(12, () -> { hero.ok(Stills.of(hero.p).isEmpty(), "All three"); near(hero, hurt(foe), 7.5 + CryoMoves.level(hero.p) * .5, "Out of the far end, with half as much again"); });
    }
}
