package com.jayptucker.heroesevolved.pyro;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.Techniques;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.jayptucker.heroesevolved.newpower.NewHero.hurt;
import static com.jayptucker.heroesevolved.pyro.PyroMovesGameTests.*;

/** What each skill of Pyrokinesis's tree does, and its hidden techniques. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class PyroTreeGameTests {
    private static NewHero real(GameTestHelper h, int level, String... nodes) {
        h.getLevel().setWeatherParameters(6000, 0, false, false);
        String[] ids = new String[nodes.length];
        for (int i = 0; i < nodes.length; i++) ids[i] = "pyrokinesis_" + nodes[i];
        return new NewHero(h, ModAbilities.PYROKINESIS_ID, level, true, ids);
    }
    private static final String P = "pyrokinesis_";

    // ---- Kindler

    @GameTest(template = "rewind_empty", batch = "pyro.tree.kindling", timeoutTicks = 60)
    public static void kindlingSpreadsAndUpdraftDrawsFromFurther(GameTestHelper h) {
        NewHero hero = hero(h, 12, "0_0", "0_2");
        Pillager lit = hero.foe(0, 4, true), touching = hero.foe(.7, 4, true), clear = hero.foe(4, 4, true), far = hero.foe(-7, 4, true);
        hero.check(() -> PyroService.burn(hero.p, lit, 1, 6));
        hero.after(8, () -> {
            hero.ok(touching.isOnFire() && !clear.isOnFire(), "Whoever it touches catches, and nobody else");
            Embers.forget(hero.p); lit.clearFire(); touching.clearFire();
            dark(hero, lit); light(hero, far); Embers.open(hero.p, lit);
        });
        hero.finish(10, () -> hero.ok(Embers.dark(hero.p, far), "Seven blocks off, and drawn in"));
    }

    @GameTest(template = "rewind_empty", batch = "pyro.tree.lash", timeoutTicks = 60)
    public static void theLashBringsThemHereDark(GameTestHelper h) {
        NewHero hero = hero(h, 12, "0_1");
        Pillager foe = hero.foe(0, 8.5, true);
        foe.setNoAi(false);
        hero.check(() -> { hero.look(foe.getEyePosition()); tap(hero, P + "0_1"); });
        hero.finish(PyroNodes.LASH + 4, () -> hero.ok(foe.distanceTo(hero.p) < 6 && hurt(foe) > 0 && Embers.dark(hero.p, foe), "Reeled in, and out of air: " + foe.distanceTo(hero.p)));
    }

    @GameTest(template = "rewind_empty", batch = "pyro.tree.spears", timeoutTicks = 60)
    public static void sparksFlyAndTheSpearCanBeCalledHome(GameTestHelper h) {
        NewHero sparks = hero(h, 12, "sparks_fly"), pin = hero(h, 12, "pull_the_pin");
        pin.p.setPos(sparks.p.position().add(5, 0, 0));
        Pillager a = sparks.foe(0, 5, true), b = sparks.foe(-3, 6, true), c = sparks.foe(-2, 8, true), stuck = pin.foe(0, 6, true);
        sparks.check(() -> { tap(sparks, SPEAR); tap(pin, SPEAR); });
        sparks.after(16, () -> {
            sparks.ok(a.isOnFire() && b.isOnFire() && c.isOnFire(), "Three sparks, three more fires");
            pin.press(SPEAR); pin.release(SPEAR);
            sparks.ok(Embers.dark(pin.p, stuck), "The spear comes back, and their air with it");
        });
        sparks.finish(18, pin::clean);
    }

    @GameTest(template = "rewind_empty", batch = "pyro.tree.mine", timeoutTicks = 80)
    public static void anEmberInTheGroundWarnsThenGoes(GameTestHelper h) {
        NewHero hero = hero(h, 12, "ember_mine");
        Pillager foe = hero.foe(0, 4, true), leaves = hero.foe(1, 4, true);
        hero.check(() -> { hero.look(foe.position()); tap(hero, P + "ember_mine"); hero.ok(Mines.count(hero.p) == 1, "Planted"); });
        hero.after(Mines.ARMS - 2, () -> hero.ok(hurt(foe) == 0, "Not until it has bedded in"));
        hero.after(Mines.ARMS + 4, () -> { hero.ok(hurt(foe) == 0, "It warns first"); leaves.setPos(hero.p.position().add(-5, 0, 1)); });
        hero.finish(Mines.ARMS + PyroGeometry.MINE_WARNING + 5, () -> hero.ok(hurt(foe) > 6 && hurt(leaves) == 0 && Mines.count(hero.p) == 0, "Whoever stayed is hit, whoever left isn't: " + hurt(foe) + ", " + hurt(leaves) + ", " + Mines.count(hero.p)));
    }

    @GameTest(template = "rewind_empty", batch = "pyro.tree.flashover", timeoutTicks = 60)
    public static void flashoverDarkensAndOpensEveryFireInSight(GameTestHelper h) {
        NewHero hero = hero(h, 12, "flashover");
        Pillager one = hero.foe(-4, 6, true), two = hero.foe(4, 6, true), cold = hero.foe(0, 9, true);
        hero.check(() -> { hero.ok(hero.press(P + "flashover") != com.jayptucker.heroesevolved.ability.AbilityUseResult.SUCCESS, "Nothing burns: refused"); light(hero, one, two); tap(hero, P + "flashover"); });
        hero.after(PyroGeometry.FLASHOVER_WARNING - 3, () -> hero.ok(Embers.dark(one) != null && Embers.dark(two) != null && hurt(one) == 0, "Every one of them dark at once"));
        hero.finish(PyroGeometry.FLASHOVER_WARNING + 4, () -> hero.ok(hurt(one) > 6 && hurt(two) > 6 && hurt(cold) == 0, "and open at once: " + hurt(one) + ", " + hurt(two)));
    }

    @GameTest(template = "rewind_empty", batch = "pyro.tree.rings", timeoutTicks = 100)
    public static void theKilnHoldsThemForFreeAndTheLooseRingRolls(GameTestHelper h) {
        NewHero kiln = hero(h, 12, "kiln"), loose = hero(h, 12, "loose_ring");
        loose.p.setPos(kiln.p.position().add(5, 0, 0));
        Pillager a = kiln.foe(-1.2, 4, true), b = kiln.foe(-.2, 4, true);
        Vec3[] stood = new Vec3[1];
        kiln.check(() -> { kiln.look(a.position()); tap(kiln, STORM); loose.look(loose.p.position().add(0, 0, 3.5)); tap(loose, STORM); });
        kiln.after(PyroGeometry.STORM_WARNING + 4, () -> {
            kiln.ready(); sneak(kiln, true); tap(kiln, STORM);
            stood[0] = Storms.standing(loose.p).at;
            kiln.ok(Storms.kicked(loose.p, loose.p.position(), PyroGeometry.KICK_REACH), "A kick sets it going");
        });
        kiln.finish(PyroGeometry.STORM_WARNING + PyroGeometry.LID + 8, () -> {
            kiln.ok(Embers.dark(kiln.p, a) && Embers.dark(kiln.p, b) && Embers.breaths(kiln.p) == 0, "Two in the kiln, and no breath held: " + Embers.breaths(kiln.p));
            var ring = Storms.standing(loose.p);
            kiln.ok(ring == null || ring.at.z > stood[0].z + 1.5, "It rolls away from them");
            loose.clean();
        });
    }

    @GameTest(template = "rewind_empty", batch = "pyro.tree.wildfire", timeoutTicks = 60)
    public static void wildfireLightsWhoeverIsLeft(GameTestHelper h) {
        NewHero hero = hero(h, 30, "wildfire");
        Pillager one = hero.foe(0, 5, true), beside = hero.foe(1.4, 5, true);
        hero.check(() -> { dark(hero, one); Embers.open(hero.p, one); hero.ok(one.isOnFire() && beside.isOnFire(), "The end of the chain is the start of the next"); });
        hero.finish(2, () -> {});
    }

    /** Two side by side, one dark and one burning, once set each other off without end: the server ran out of stack. */
    @GameTest(template = "rewind_empty", batch = "pyro.tree.wildfire.once", timeoutTicks = 60)
    public static void wildfireLeavesWhoeverWentDarkForTheNextBreath(GameTestHelper h) {
        NewHero hero = hero(h, 30, "wildfire");
        Pillager one = hero.foe(0, 5, true), beside = hero.foe(1.4, 5, true), alone = hero.foe(-10, 5, true);
        hero.check(() -> {
            dark(hero, one, alone);
            light(hero, beside);
            Embers.open(hero.p, alone);
            Embers.open(hero.p, one);
            near(hero, hurt(one), hurt(alone), "It bursts once");
            hero.ok(one.isOnFire() && !Embers.dark(hero.p, one), "It is alight again");
            hero.ok(Embers.dark(hero.p, beside) && hurt(beside) < hurt(one), "The one it put out is waiting: " + hurt(beside) + " against " + hurt(one));
        });
        hero.finish(2, () -> {});
    }

    // ---- Blue Flame

    @GameTest(template = "rewind_empty", batch = "pyro.tree.stoke", timeoutTicks = 60)
    public static void stokingMakesItWorseAndTheyHitLess(GameTestHelper h) {
        NewHero hero = hero(h, 12, "1_0", "short_of_air");
        Pillager foe = hero.foe(0, 5, true), plain = hero.foe(6, 5, true);
        hero.check(() -> {
            dark(hero, foe, plain);
            foe.hurt(hero.p.damageSources().playerAttack(hero.p), 1);
            hero.ok(Embers.dark(foe).stoked == 1, "A blow that isn't fire stokes it");
            float full = hero.p.getHealth();
            hero.p.invulnerableTime = 0; hero.p.hurt(hero.p.damageSources().mobAttack(foe), 6);
            near(hero, full - hero.p.getHealth(), 4, "It hits a third less hard");
            float before = hurt(foe);
            foe.invulnerableTime = 0;
            Embers.open(hero.p, foe); Embers.open(hero.p, plain);
            near(hero, hurt(foe) - before, hurt(plain) * 1.25, "A quarter more for each");
        });
        hero.finish(2, () -> {});
    }

    @GameTest(template = "rewind_empty", batch = "pyro.tree.mantle", timeoutTicks = 80)
    public static void theMantleBurnsShotsAndBreathesThemOut(GameTestHelper h) {
        NewHero hero = hero(h, 12, "1_1");
        Pillager archer = hero.foe(0, 9, true);
        Entity[] shot = new Entity[1];
        hero.check(() -> { tap(hero, P + "1_1"); shot[0] = hero.arrow(archer, new Vec3(0, 1.4, 6), new Vec3(0, 0, -.8)); });
        hero.after(12, () -> {
            hero.ok(shot[0].isRemoved() && hero.p.getHealth() == hero.p.getMaxHealth(), "It burned up on the way in");
            hero.ok(Casts.running(hero.p, PyroNodes.Mantle.class).held == 1, "and is another breath");
            tap(hero, BREATH);
        });
        hero.finish(24, () -> hero.ok(archer.isOnFire() && hurt(archer) > 0, "It goes back to whoever is there"));
    }

    @GameTest(template = "rewind_empty", batch = "pyro.tree.breaths", timeoutTicks = 60)
    public static void aLongDraughtReachesAndFullLungsGoAllRound(GameTestHelper h) {
        NewHero far = hero(h, 12, "long_draught"), round = hero(h, 12, "full_lungs");
        round.p.setPos(far.p.position().add(6, 0, 3));
        Pillager away = far.foe(0, 9, true), behind = round.foe(0, -5, true);
        far.check(() -> { dark(far, away); far.look(away.getEyePosition()); tap(far, BREATH); light(round, behind); sneak(round, true); hold(round, BREATH); });
        far.finish(PyroGeometry.INHALE_TICKS + 4, () -> {
            far.ok(hurt(away) > 6, "Nine blocks off, and open: " + hurt(away));
            far.ok(Embers.dark(round.p, behind), "Behind them, and dark");
            round.clean();
        });
    }

    @GameTest(template = "rewind_empty", batch = "pyro.tree.heat")
    public static void whiteHeatIsSoonerLongerAndFuryIsEveryBreath(GameTestHelper h) {
        NewHero white = hero(h, 30, "white_heat"), fury = hero(h, 30, "flints_fury");
        fury.p.setPos(white.p.position().add(5, 0, 0));
        Pillager w = white.foe(-2, 5, true), f = fury.foe(2, 5, true);
        white.check(() -> {
            dark(white, w); dark(fury, f);
            white.ok(Embers.dark(w).blue() == PyroGeometry.WHITE_BLUE && Embers.dark(w).out() == PyroGeometry.WHITE_OUT, "Two seconds to blue, eight until it is out");
            Embers.open(fury.p, f);
            near(white, hurt(f), PyroGeometry.burst(120) * grown(PyroMoves.level(fury.p)) * (1 + .25 * (PyroGeometry.ribs(PyroMoves.level(fury.p)) - 1)), "Only one held: every breath is in it");
            fury.clean();
        });
        white.finish(1, () -> {});
    }

    @GameTest(template = "rewind_empty", batch = "pyro.tree.suns", timeoutTicks = 120)
    public static void twoSunsWaitForEachOther(GameTestHelper h) {
        NewHero hero = hero(h, 12, "two_suns", "heavy_air");
        Pillager foe = hero.foe(3, 6, false);
        hero.check(() -> { hero.look(hero.p.position().add(0, 0, 6)); sneak(hero, true); hold(hero, SUN); });
        hero.after(16, () -> { hero.ok(foe.distanceTo(hero.p) < 7.5, "Its weight draws them in"); hero.release(SUN); sneak(hero, false); });
        hero.after(26, () -> { hero.ok(Casts.running(hero.p, Suns.Black.class) != null, "Let go, the black one hangs there"); foe.setHealth(foe.getMaxHealth()); hero.look(hero.p.position().add(0, 0, 6)); tap(hero, SUN); });
        hero.finish(32 + PyroGeometry.SUN_FLIGHT, () -> hero.ok(Casts.running(hero.p, Suns.Black.class) == null && hurt(foe) > 9 * grown(12) * .6, "until the other comes down on it: " + hurt(foe)));
    }

    // ---- Phoenix

    @GameTest(template = "rewind_empty", batch = "pyro.tree.mend", timeoutTicks = 60)
    public static void theFlameThatMendsAndTheOneThatIsCalledIn(GameTestHelper h) {
        NewHero hero = real(h, 12, "2_1", "fire_shepherd"), friend = real(h, 12);
        friend.p.setPos(hero.p.position().add(0, 0, 3));
        hero.ally(friend);
        BlockPos fire = hero.p.blockPosition().offset(3, 0, 1);
        hero.check(() -> {
            friend.p.setHealth(6); friend.p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 200));
            Breaths.BREATHS.pool(friend.p).spentUntil = Breaths.now(friend.p) + 100;
            hero.look(friend.p.getEyePosition()); tap(hero, P + "2_1");
            hero.ok(friend.p.getHealth() > 11 && !friend.p.hasEffect(net.minecraft.world.effect.MobEffects.POISON), "A friend's wounds: " + friend.p.getHealth());
            hero.ok(!Breaths.BREATHS.spent(friend.p), "and their breath");
            h.getLevel().setBlockAndUpdate(fire.below(), Blocks.NETHERRACK.defaultBlockState()); h.getLevel().setBlockAndUpdate(fire, Blocks.FIRE.defaultBlockState());
            hero.p.setHealth(10);
            tap(hero, P + "fire_shepherd");
            hero.ok(!h.getLevel().getBlockState(fire).is(BlockTags.FIRE) && hero.p.getHealth() > 10, "Every fire near, and healed by it");
        });
        hero.finish(2, friend::clean);
    }

    @GameTest(template = "rewind_empty", batch = "pyro.tree.friends", timeoutTicks = 60)
    public static void hearthkeeperThrowsFriendsClearToo(GameTestHelper h) {
        NewHero hero = real(h, 12, "2_2"), friend = real(h, 12);
        friend.p.setPos(hero.p.position().add(2, 0, 4));
        hero.ally(friend);
        Pillager foe = hero.foe(0, 4, true);
        hero.check(() -> {
            float full = friend.p.getHealth();
            dark(hero, foe); Embers.open(hero.p, foe);
            hero.ok(friend.p.getHealth() == full && StyleMotion.cushioned(friend.p), "Thrown, unhurt, and it lands soft");
        });
        hero.finish(2, friend::clean);
    }

    @GameTest(template = "rewind_empty", batch = "pyro.tree.wingbeat", timeoutTicks = 60)
    public static void wingbeatThrowsYouUpAndBurstsTheGroundYouLeft(GameTestHelper h) {
        NewHero hero = hero(h, 12, "wingbeat");
        Pillager near = hero.foe(0, 2, true), far = hero.foe(0, 7, true);
        hero.check(() -> {
            tap(hero, P + "wingbeat");
            hero.ok(hero.p.getDeltaMovement().y > .9 && StyleMotion.cushioned(hero.p), "Up: " + hero.p.getDeltaMovement());
            hero.ok(hurt(near) == 0, "Nothing until the ring bursts");
        });
        hero.after(PyroGeometry.WING_WARNING + 3, () -> {
            hero.ok(near.isOnFire() && hurt(near) > 2 && hurt(far) == 0, "Whoever was under them burns: " + hurt(near));
            hero.lift(3); hero.p.setDeltaMovement(Vec3.ZERO);
            hero.press(P + "wingbeat"); hero.release(P + "wingbeat");
            hero.ok(hero.p.getDeltaMovement().y > .6, "Again in the air: " + hero.p.getDeltaMovement());
            hero.ok(!Wingbeat.again(hero.p), "only once");
        });
        hero.finish(PyroGeometry.WING_WARNING + 5, () -> {});
    }

    @GameTest(template = "rewind_empty", batch = "pyro.tree.contrail", timeoutTicks = 60)
    public static void theTrailHangsUntilFireFindsIt(GameTestHelper h) {
        NewHero hero = hero(h, 12, "contrail");
        Pillager far = hero.foe(0, 9, true);
        Vec3 from = hero.p.position().add(0, 1, 2);
        hero.check(() -> {
            for (int i = 0; i < 4; i++) Jets.trail(hero.p, from.add(0, 0, 2 * i), from.add(0, 0, 2 * i + 2));
            Jets.touched(hero.p, from, .5);
        });
        hero.after(3, () -> hero.ok(hurt(far) == 0, "It has to run along it"));
        hero.finish(12, () -> hero.ok(far.isOnFire() && hurt(far) > 0, "and the far end goes too"));
    }

    @GameTest(template = "rewind_empty", batch = "pyro.tree.pillar", timeoutTicks = 60)
    public static void fallingWithThreeBreathsHeldTheyGetUpAgain(GameTestHelper h) {
        NewHero hero = real(h, 30, "pillar_of_flame"), empty = real(h, 30, "pillar_of_flame");
        empty.p.setPos(hero.p.position().add(5, 0, 0));
        Pillager a = hero.foe(-1.5, 2.5, true), b = hero.foe(0, 4, true), c = hero.foe(2, 4, true);
        hero.check(() -> {
            dark(hero, a, b, c);
            hero.p.invulnerableTime = empty.p.invulnerableTime = 0;
            hero.p.hurt(hero.p.damageSources().generic(), 500); empty.p.hurt(empty.p.damageSources().generic(), 500);
            hero.ok(hero.p.isAlive() && hero.p.getHealth() == 8 && Embers.breaths(hero.p) == 0, "Down, out, and up, with every breath spent: " + hero.p.getHealth() + ", " + Embers.breaths(hero.p));
            hero.ok(!empty.p.isAlive(), "With none held there is nothing to come back on");
        });
        hero.finish(18, () -> { hero.ok(a.isOnFire(), "They come back burning"); empty.clean(); });
    }

    // ---- Friends, and the console

    @GameTest(template = "rewind_empty", batch = "pyro.fresh_air", timeoutTicks = 60)
    public static void aFriendWhoMovesTheAirOpensThem(GameTestHelper h) {
        NewHero hero = real(h, 12), flyer = new NewHero(h, ModAbilities.FLIGHT_ID, 5, true), other = new NewHero(h, ModAbilities.HYDROKINESIS_ID, 5, true);
        hero.ally(flyer); hero.ally(other);
        Pillager foe = hero.foe(0, 5, true);
        float[] was = new float[1];
        hero.check(() -> { dark(hero, foe); foe.invulnerableTime = 0; foe.hurt(other.p.damageSources().playerAttack(other.p), 1); });
        hero.after(4, () -> { hero.ok(Embers.dark(hero.p, foe), "Water's friend lets nothing in"); was[0] = hurt(foe); foe.invulnerableTime = 0; foe.hurt(flyer.p.damageSources().playerAttack(flyer.p), 1); });
        hero.finish(8, () -> { hero.ok(!Embers.dark(hero.p, foe) && hurt(foe) > was[0] + 3, "The wind of a flyer's blow does: " + (hurt(foe) - was[0])); flyer.clean(); other.clean(); });
    }

    @GameTest(template = "rewind_empty", batch = "pyro.admin", timeoutTicks = 60)
    public static void theConsoleHandsItOutAndPutsItOut(GameTestHelper h) {
        NewHero hero = real(h, 12);
        Pillager foe = hero.foe(0, 5, true);
        hero.check(() -> {
            var server = h.getLevel().getServer();
            hero.ok(com.jayptucker.heroesevolved.admin.AdminEvents.start(server, hero.p, "embers", 0).contains("1 foe") && Embers.dark(hero.p, foe), "It puts a foe out");
            hero.ok(com.jayptucker.heroesevolved.admin.AdminEvents.describe(server, hero.p).stream().anyMatch(e -> e.id().equals("embers") && e.active()), "The row says so");
            hero.ok(com.jayptucker.heroesevolved.admin.AdminEvents.start(server, hero.p, "embers", 1).contains("ready") && Breaths.BREATHS.ready(hero.p), "Runaway ready");
            hero.ok(com.jayptucker.heroesevolved.admin.AdminEvents.start(server, null, "embers", 2).contains("elect an online player"), "It needs a player");
            float before = hurt(foe);
            com.jayptucker.heroesevolved.admin.AdminEvents.cancel(server, hero.p, "embers");
            hero.ok(!Embers.dark(hero.p, foe) && hurt(foe) == before, "Cancel puts it out, with nobody burst");
        });
        hero.finish(2, () -> {});
    }

    // ---- What nobody tells you

    private static boolean found(NewHero hero, String technique) { return Techniques.found(hero.p, ModAbilities.PYROKINESIS_ID, technique); }

    @GameTest(template = "rewind_empty", batch = "pyro.tech.together", timeoutTicks = 60)
    public static void oneBreathesInAndTheOtherOut(GameTestHelper h) {
        NewHero in = real(h, 12), out = real(h, 12);
        out.p.setPos(in.p.position().add(3, 0, 0));
        in.ally(out);
        Pillager foe = in.foe(0, 6, true), wide = in.foe(3.4, 6, true);
        in.check(() -> { dark(in, foe); in.ok(Embers.open(out.p, foe) && hurt(foe) > 6 && hurt(wide) > 0, "Twice as wide: " + hurt(wide)); in.ok(found(in, "breathe_together") && found(out, "breathe_together"), "and both of them know it now"); });
        in.finish(2, out::clean);
    }

    @GameTest(template = "rewind_empty", batch = "pyro.tech.flue", timeoutTicks = 60)
    public static void aBurstInAShaftGoesUpIt(GameTestHelper h) {
        NewHero hero = real(h, 12);
        Pillager foe = hero.foe(0, 5, true);
        BlockPos foot = foe.blockPosition();
        java.util.List<BlockPos> walls = new java.util.ArrayList<>();
        for (int y = 0; y < 12; y++) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (x != 0 || z != 0) walls.add(foot.offset(x, y, z));
        java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> was = new java.util.HashMap<>();
        hero.check(() -> {
            for (BlockPos pos : walls) { was.put(pos, h.getLevel().getBlockState(pos)); h.getLevel().setBlock(pos, Blocks.STONE.defaultBlockState(), 2); }
            for (int y = 0; y < 34; y++) { BlockPos pos = foot.above(y); was.put(pos, h.getLevel().getBlockState(pos)); h.getLevel().setBlock(pos, Blocks.AIR.defaultBlockState(), 2); }
            try { dark(hero, foe); Embers.open(hero.p, foe); hero.ok(found(hero, "up_the_flue") && foe.getDeltaMovement().y > .8, "Up it goes: " + foe.getDeltaMovement()); }
            finally { was.forEach((pos, state) -> h.getLevel().setBlock(pos, state, 2)); }
        });
        hero.finish(2, () -> {});
    }

    @GameTest(template = "rewind_empty", batch = "pyro.tech.forge", timeoutTicks = 60)
    public static void aPuffOnAFurnaceFinishesIt(GameTestHelper h) {
        NewHero hero = real(h, 12);
        BlockPos pos = hero.p.blockPosition().offset(0, 1, 3);
        hero.check(() -> {
            h.getLevel().setBlockAndUpdate(pos, Blocks.FURNACE.defaultBlockState());
            var furnace = (net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity) h.getLevel().getBlockEntity(pos);
            furnace.setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.RAW_IRON, 8));
            furnace.setItem(1, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COAL, 1));
        });
        hero.after(4, () -> { hero.look(Vec3.atCenterOf(pos)); tap(hero, BREATH); });
        hero.finish(10, () -> {
            var furnace = (net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity) h.getLevel().getBlockEntity(pos);
            int done = furnace.getItem(2).getCount();
            h.getLevel().removeBlockEntity(pos); h.getLevel().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            hero.ok(done >= 7 && found(hero, "back_in_the_forge"), "One coal, all at once: " + done + " ingots");
        });
    }
}
