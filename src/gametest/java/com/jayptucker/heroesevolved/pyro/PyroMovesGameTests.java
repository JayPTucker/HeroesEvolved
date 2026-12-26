package com.jayptucker.heroesevolved.pyro;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.pyro.PyroMoves.Move;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.jayptucker.heroesevolved.newpower.NewHero.hurt;

/** Fire needs air: what breathing in takes, what letting the air back does, and Pyrokinesis's five moves each way they are pressed. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class PyroMovesGameTests {
    static final String SPEAR = Move.SPEAR.key, BREATH = Move.BREATH.key, STORM = Move.STORM.key, FLIGHT = Move.FLIGHT.key, SUN = Move.SUN.key;

    /** A pyrokinetic at {@code level} who has learned {@code nodes} (each as the tree names it, without the power). */
    static NewHero hero(GameTestHelper h, int level, String... nodes) {
        h.getLevel().setWeatherParameters(6000, 0, false, false);
        String[] ids = new String[nodes.length];
        for (int i = 0; i < nodes.length; i++) ids[i] = "pyrokinesis_" + nodes[i];
        return new NewHero(h, ModAbilities.PYROKINESIS_ID, level, ids);
    }
    static void tap(NewHero hero, String key) { hold(hero, key); hero.release(key); }
    static void hold(NewHero hero, String key) {
        hero.ready();
        var result = hero.press(key);
        hero.ok(result == com.jayptucker.heroesevolved.ability.AbilityUseResult.SUCCESS, key + " was refused (" + result + "): " + hero.told);
    }
    static void sneak(NewHero hero, boolean on) { hero.p.setShiftKeyDown(on); }
    static void light(NewHero hero, LivingEntity... foes) { for (LivingEntity t : foes) t.setRemainingFireTicks(120); }
    /** Lit and then starved: dark, and held by the hero. */
    static void dark(NewHero hero, LivingEntity... foes) {
        light(hero, foes);
        for (LivingEntity t : foes) hero.ok(Embers.starve(hero.p, t), "It goes dark");
    }
    static void near(NewHero hero, double is, double should, String what) { hero.ok(Math.abs(is - should) < .06 * should + .05, what + ": " + is + ", not " + should); }
    static double grown(int level) { return NewPowers.grown(level); }

    // ---- The rule

    @GameTest(template = "rewind_empty", batch = "pyro.rule.in", timeoutTicks = 60)
    public static void breathingInTakesTheFireOffEveryoneInFront(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager one = hero.foe(-1, 4, true), two = hero.foe(1, 6, true), cold = hero.foe(0, 5, true), behind = hero.foe(0, -4, true);
        double speed = one.getAttributeValue(Attributes.MOVEMENT_SPEED);
        hero.check(() -> { light(hero, one, two, behind); sneak(hero, true); hold(hero, BREATH); });
        hero.finish(PyroGeometry.INHALE_TICKS + 3, () -> {
            hero.ok(Embers.dark(hero.p, one) && Embers.dark(hero.p, two) && !one.isOnFire(), "Both go dark, and aren't on fire");
            hero.ok(Embers.dark(cold) == null && Embers.dark(behind) == null && behind.isOnFire(), "Nothing to take from the one that wasn't burning, and nothing from behind");
            hero.ok(hurt(one) < 3, "Breathing in doesn't hurt: " + hurt(one));
            near(hero, one.getAttributeValue(Attributes.MOVEMENT_SPEED), speed * .8, "It drags its feet");
            hero.ok(Embers.breaths(hero.p) == 2 && Math.round(Breaths.BREATHS.of(hero.p)) == 2, "Two bars of the ribs: " + Breaths.BREATHS.of(hero.p));
        });
    }

    @GameTest(template = "rewind_empty", batch = "pyro.rule.out", timeoutTicks = 60)
    public static void aPuffOpensThemAndTheChainRunsOn(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        // The puff reaches the first; its burst finds the second; the third is only burning, and is drawn in.
        Pillager first = hero.foe(0, 4.5, true), second = hero.foe(0, 8.5, true), burning = hero.foe(4, 5.5, true), far = hero.foe(-9, 8, true);
        hero.check(() -> { dark(hero, first, second); light(hero, burning, far); tap(hero, BREATH); });
        hero.after(8, () -> {
            hero.ok(Embers.dark(first) == null && hurt(first) >= PyroGeometry.burst(120) * grown(12) * .95, "The first bursts: " + hurt(first));
            hero.ok(hurt(second) == 0 && Embers.dark(second) != null, "The second hasn't had the air yet");
            hero.ok(Embers.dark(hero.p, burning) && !burning.isOnFire(), "The burst takes the air from whatever burns near it");
            hero.ok(far.isOnFire(), "and not from what is too far off");
        });
        hero.finish(8 + PyroGeometry.LINK, () -> {
            hero.ok(hurt(second) >= PyroGeometry.burst(120) * grown(12) * .95, "Then the second: " + hurt(second));
            hero.ok(Embers.dark(hero.p, burning), "The one it drew in waits for the next breath");
        });
    }

    @GameTest(template = "rewind_empty", batch = "pyro.rule.blue")
    public static void theLongerItIsHeldTheBluerUntilItIsOut(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager early = hero.foe(-6, 4, true), late = hero.foe(0, 4, true), out = hero.foe(6, 4, true);
        hero.check(() -> {
            dark(hero, early, late, out);
            Embers.dark(late).age = PyroGeometry.BLUE;
            Embers.dark(out).age = PyroGeometry.OUT - 1;
            Embers.open(hero.p, early); Embers.open(hero.p, late);
            near(hero, hurt(early), PyroGeometry.burst(120) * grown(12), "Orange");
            near(hero, hurt(late), PyroGeometry.burst(120) * grown(12) * 1.5, "Blue is half as strong again");
        });
        hero.finish(3, () -> hero.ok(Embers.dark(out) == null && hurt(out) == 0 && !out.isOnFire(), "Held too long, it is simply out"));
    }

    @GameTest(template = "rewind_empty", batch = "pyro.rule.room", timeoutTicks = 60)
    public static void onlySoManyBreathsAndWaterPutsThemOut(GameTestHelper h) {
        NewHero hero = hero(h, 1);
        Pillager[] foes = new Pillager[4];
        for (int i = 0; i < 4; i++) foes[i] = hero.foe(-6 + 4 * i, 6, true);
        BlockPos pool = foes[3].blockPosition();
        hero.check(() -> {
            dark(hero, foes);
            hero.ok(Embers.breaths(hero.p) == 3 && Embers.dark(foes[0]) == null && !foes[0].isOnFire(), "Three breaths at first: a fourth lets the oldest go out");
            h.getLevel().setBlockAndUpdate(pool, Blocks.WATER.defaultBlockState());
        });
        hero.finish(5, () -> { h.getLevel().setBlockAndUpdate(pool, Blocks.AIR.defaultBlockState()); hero.ok(Embers.dark(foes[3]) == null && hurt(foes[3]) == 0 && Embers.dark(foes[2]) != null, "Water puts one out for nothing"); });
    }

    @GameTest(template = "rewind_empty", batch = "pyro.rule.ride", timeoutTicks = 40)
    public static void aBurstThrowsYouAndNeverHurtsYou(GameTestHelper h) {
        NewHero rider = hero(h, 12), braced = hero(h, 12);
        braced.p.setPos(rider.p.position().add(6, 0, 0));
        Pillager by = rider.foe(0, 2.5, true), other = braced.foe(0, 2.5, true);
        rider.finish(1, () -> {
            float full = rider.p.getHealth();
            dark(rider, by); dark(braced, other); sneak(braced, true);
            Embers.open(rider.p, by); Embers.open(braced.p, other);
            rider.ok(rider.p.getDeltaMovement().y > .6 && rider.p.getDeltaMovement().z < 0, "Thrown up and away: " + rider.p.getDeltaMovement());
            rider.ok(rider.p.getHealth() == full, "unhurt");
            rider.ok(braced.p.getDeltaMovement().y < .1, "Sneaking, they stay where they are: " + braced.p.getDeltaMovement());
            braced.clean();
        });
    }

    // ---- Cinder Spear

    @GameTest(template = "rewind_empty", batch = "pyro.spear.tap", timeoutTicks = 60)
    public static void theSpearLightsAndHeldGoesThroughThree(GameTestHelper h) {
        NewHero tap = hero(h, 12), held = hero(h, 12);
        held.p.setPos(tap.p.position().add(5, 0, 0));
        Pillager one = tap.foe(0, 4, true), behind = tap.foe(0, 6, true);
        Pillager[] row = {held.foe(0, 3, true), held.foe(0, 5, true), held.foe(0, 7, true), held.foe(0, 9, true)};
        tap.check(() -> { tap(tap, SPEAR); hold(held, SPEAR); });
        tap.after(6, () -> {
            near(tap, hurt(one), 4 * grown(12), "One blow");
            tap.ok(one.isOnFire() && hurt(behind) == 0, "It lights the first and stops there");
            tap.ok(hurt(row[0]) == 0, "The other is still growing");
        });
        tap.finish(PyroGeometry.FORGE + 8, () -> {
            near(tap, hurt(row[0]), 8 * grown(12), "Full grown it is twice the blow");
            tap.ok(row[2].isOnFire() && hurt(row[3]) == 0, "Through three, and no more");
            held.clean();
        });
    }

    @GameTest(template = "rewind_empty", batch = "pyro.spear.snatch", timeoutTicks = 60)
    public static void snatchingTakesTheirFireForTheNextSpear(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 5, true);
        hero.check(() -> { sneak(hero, true); hero.ok(hero.press(SPEAR) != com.jayptucker.heroesevolved.ability.AbilityUseResult.SUCCESS, "Nothing is alight: refused"); light(hero, foe); tap(hero, SPEAR); });
        hero.after(6, () -> {
            hero.ok(Embers.dark(hero.p, foe) && PyroMoves.flagged(hero.p, PyroMoves.SNATCHED), "It goes dark, and the fist is full");
            Embers.out(hero.p); sneak(hero, false); tap(hero, SPEAR);
        });
        hero.finish(14, () -> { hero.ok(hurt(foe) >= 4 * 1.5 * grown(12) - .1 && hurt(foe) < 4 * 1.5 * grown(12) + 1.5, "Half as hard again: " + hurt(foe)); hero.ok(!PyroMoves.flagged(hero.p, PyroMoves.SNATCHED), "and spent"); });
    }

    @GameTest(template = "rewind_empty", batch = "pyro.spear.dodge", timeoutTicks = 60)
    public static void afterADodgeTheSpearLightsAndStarvesInOne(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 3, true);
        hero.check(() -> { Press.dodge(hero.p, foe); tap(hero, SPEAR); });
        hero.finish(8, () -> hero.ok(hurt(foe) > 0 && Embers.dark(hero.p, foe), "Hit, lit and dark: " + hurt(foe)));
    }

    // ---- Dragon's Breath

    @GameTest(template = "rewind_empty", batch = "pyro.breath", timeoutTicks = 80)
    public static void heldItIsAConeAndInTheAirItThrowsYouBack(GameTestHelper h) {
        NewHero hero = hero(h, 12), air = hero(h, 12);
        air.p.setPos(hero.p.position().add(5, 0, 0));
        Pillager foe = hero.foe(0, 4, true), side = hero.foe(-5, 1, true);
        hero.check(() -> { hold(hero, BREATH); air.lift(3); tap(air, BREATH); hero.ok(air.p.getDeltaMovement().z < -.5, "One great breath throws them back: " + air.p.getDeltaMovement()); air.clean(); });
        hero.after(20, () -> { hero.ok(foe.isOnFire() && hurt(foe) > 1.4 * grown(12) && hurt(side) == 0, "Whoever is in the cone burns: " + hurt(foe)); hero.release(BREATH); });
        hero.finish(24, () -> hero.ok(Casts.running(hero.p, PyroMoves.Busy.class) == null, "Let go, it stops"));
    }

    // ---- Firestorm

    @GameTest(template = "rewind_empty", batch = "pyro.storm.lid", timeoutTicks = 80)
    public static void theRingBurnsAndTheLidDarkensEveryoneInside(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager middle = hero.foe(0, 4, true), edge = hero.foe(1.6, 4, true), outside = hero.foe(6, 4, true);
        Entity[] shot = new Entity[1];
        hero.check(() -> { sneak(hero, true); hero.ok(hero.press(STORM) != com.jayptucker.heroesevolved.ability.AbilityUseResult.SUCCESS, "No ring to shut yet"); sneak(hero, false); hero.look(middle.position()); tap(hero, STORM); });
        hero.after(PyroGeometry.STORM_WARNING - 2, () -> { hero.ok(hurt(edge) == 0, "Marked before it burns"); shot[0] = hero.arrow(outside, new Vec3(.5, 1, 3.5), Vec3.ZERO); });
        hero.after(PyroGeometry.STORM_WARNING + 8, () -> {
            hero.ok(edge.isOnFire() && hurt(edge) > 0, "Crossing the ring burns: " + hurt(edge));
            hero.ok(shot[0].isRemoved(), "Shots burn up in it");
            hero.ready(); sneak(hero, true); tap(hero, STORM);
        });
        hero.finish(PyroGeometry.STORM_WARNING + PyroGeometry.LID + 12, () -> {
            hero.ok(Embers.dark(hero.p, middle) && Embers.dark(hero.p, edge) && Embers.dark(outside) == null, "The lid leaves everybody in it dark");
            hero.ok(Storms.standing(hero.p) == null, "and there is no ring any more");
        });
    }

    @GameTest(template = "rewind_empty", batch = "pyro.storm.walls", timeoutTicks = 120)
    public static void heldItsWallsKeepThemInUntilTheyRunOutOfAir(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 5, true);
        hero.check(() -> { hero.look(foe.position()); hold(hero, STORM); });
        hero.after(PyroGeometry.STORM_WARNING + 6, () -> { hero.ok(Storms.standing(hero.p) != null && Storms.standing(hero.p).walls(), "Walls"); light(hero, foe); foe.setRemainingFireTicks(400); });
        hero.finish(PyroGeometry.STORM_WARNING + PyroGeometry.AIRLESS + 14, () -> hero.ok(Embers.dark(hero.p, foe), "Two seconds shut in and it is out of air"));
    }

    // ---- Flame Flight

    @GameTest(template = "rewind_empty", batch = "pyro.flight.key", timeoutTicks = 60)
    public static void theFlightKeyTakesOffGoesDarkAndLands(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        hero.finish(1, () -> {
            tap(hero, FLIGHT);
            hero.ok(PyroFlightService.isFlying(hero.p) && !PyroFlightService.isDark(hero.p), "Up on the jets");
            hero.lift(2); hero.ready(); sneak(hero, true); hero.press(FLIGHT); hero.release(FLIGHT);
            hero.ok(PyroFlightService.isDark(hero.p) && PyroMoves.flagged(hero.p, PyroMoves.DARK_JETS), "Sneaking puts them out: a glide");
            sneak(hero, false); hero.ready(); hero.press(FLIGHT); hero.release(FLIGHT);
            hero.ok(!PyroFlightService.isFlying(hero.p), "Near the ground the key lands");
        });
    }

    @GameTest(template = "rewind_empty", batch = "pyro.flight.sideways", timeoutTicks = 60)
    public static void afterADodgeTheJetsBurnWhereYouWere(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 1.6, true);
        hero.check(() -> { Press.dodge(hero.p, foe); tap(hero, FLIGHT); hero.ok(Math.abs(hero.p.getDeltaMovement().x) > 1, "Sideways: " + hero.p.getDeltaMovement()); });
        hero.finish(4, () -> hero.ok(foe.isOnFire() && hurt(foe) > 0, "and whoever was on them burns"));
    }

    // ---- Sunfall

    @GameTest(template = "rewind_empty", batch = "pyro.sun", timeoutTicks = 100)
    public static void theSunGrowsOnEveryFireItDrinks(GameTestHelper h) {
        NewHero small = hero(h, 12);
        Pillager foe = small.foe(0, 6, true), burning = small.foe(-6, 7, true);
        float[] quick = new float[1];
        small.check(() -> { small.look(foe.position()); tap(small, SUN); });
        small.after(PyroGeometry.SUN_FLIGHT - 3, () -> small.ok(hurt(foe) == 0, "Seen coming"));
        small.after(PyroGeometry.SUN_FLIGHT + 5, () -> {
            quick[0] = hurt(foe);
            near(small, quick[0], 9 * grown(12), "A small one");
            foe.setHealth(foe.getMaxHealth()); foe.invulnerableTime = 0; foe.setDeltaMovement(Vec3.ZERO); foe.setPos(small.p.position().add(0, 0, 6)); light(small, burning);
            small.look(foe.position()); hold(small, SUN);
        });
        small.after(PyroGeometry.SUN_FLIGHT + 5 + PyroGeometry.SUN_CHARGE, () -> small.ok(!burning.isOnFire(), "It drinks whatever burns near it"));
        small.finish(2 * PyroGeometry.SUN_FLIGHT + 12 + PyroGeometry.SUN_CHARGE, () -> small.ok(hurt(foe) > quick[0] * 1.5, "and lands harder for it: " + hurt(foe)));
    }

    @GameTest(template = "rewind_empty", batch = "pyro.sun.black", timeoutTicks = 80)
    public static void theBlackSunDarkensThemAndFallsAsABurst(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 6, true);
        hero.check(() -> { light(hero, foe); foe.setRemainingFireTicks(400); hero.look(foe.position()); sneak(hero, true); hold(hero, SUN); });
        hero.after(20, () -> {
            hero.ok(Embers.dark(hero.p, foe) && foe.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN), "No air under it");
            hero.release(SUN);
        });
        hero.finish(24 + PyroGeometry.SUN_FLIGHT, () -> hero.ok(Embers.dark(foe) == null && hurt(foe) > 12 * grown(12), "Let go, it lands, and the dark one opens: " + hurt(foe)));
    }

    // ---- Runaway

    @GameTest(template = "rewind_empty", batch = "pyro.runaway", timeoutTicks = 120)
    public static void runawayOpensEverythingByItselfThenLeavesThemBent(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 5, true);
        hero.check(() -> {
            Breaths.BREATHS.glow(hero.p, 1);
            hero.ok(Breaths.BREATHS.ready(hero.p), "Every bar lit once: ready");
            hold(hero, BREATH); hero.press(SPEAR); hero.release(SPEAR); hero.release(BREATH);
            hero.ok(Breaths.BREATHS.surging(hero.p) && PyroService.isBlue(hero.p), "Both keys together: Runaway, and their fire is blue");
        });
        hero.after(3, () -> { light(hero, foe); PyroService.burn(hero.p, foe, 1, 5); });
        hero.after(24, () -> {
            hero.ok(hurt(foe) > PyroGeometry.burst(100) * grown(12), "Nothing waits: lit, dark and open by itself: " + hurt(foe));
            Breaths.BREATHS.endSurge(hero.p);
            hero.ok(Breaths.BREATHS.spent(hero.p) && !PyroMoves.free(hero.p), "Then no breath to do anything with");
            hero.ready();
            hero.ok(hero.press(SPEAR) != com.jayptucker.heroesevolved.ability.AbilityUseResult.SUCCESS, "and no spear");
        });
        hero.finish(24 + PyroGeometry.PUFFED + 6, () -> hero.ok(!Breaths.BREATHS.spent(hero.p) && PyroMoves.free(hero.p), "Until they have it back"));
    }
}
