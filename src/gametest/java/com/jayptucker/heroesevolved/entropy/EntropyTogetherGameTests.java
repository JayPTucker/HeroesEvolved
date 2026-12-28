package com.jayptucker.heroesevolved.entropy;

import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.heavyweight.HeavyFixture;
import com.jayptucker.heroesevolved.heavyweight.Load;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.redshift.RedshiftFixture;
import com.jayptucker.heroesevolved.shade.ShadeFixture;
import com.jayptucker.heroesevolved.shade.Shadows;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashMap;
import java.util.Map;

import static com.jayptucker.heroesevolved.entropy.EntropyGeometry.*;
import static com.jayptucker.heroesevolved.newpower.NewHero.hurt;

/** What Entropy does with three of the others: Stripped ({@link Stripped}, Redshift), Tread Lightly ({@link TreadLightly}, Heavyweight) and Moth-Eaten ({@link MothEaten}, Shade), as friends and as foes. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class EntropyTogetherGameTests {
    private static final String PRINT = "entropy_handprint", STOP = "redshift_dead_stop", UNDER = "shade_go_under";
    private static final int EVENING_LIGHT = 11_500;

    private static NewHero hero(GameTestHelper h, boolean real) { NewHero hero = new NewHero(h, NewPowers.ENTROPY, 10, real); EntropyFixtures.rested(hero); return hero; }
    private static void tap(NewHero hero, String move) { hero.ready(); AbilityUseResult did = hero.press(move); hero.ok(did == AbilityUseResult.SUCCESS, move + " casts: " + did + ", told " + hero.told); hero.release(move); }
    private static String states(net.minecraft.world.entity.LivingEntity t) { Places.Body b = Places.of(t); return b == null ? "clean" : java.util.Arrays.toString(b.state); }

    // ---- Stripped

    /** Every image wears the hand on the runner's back: each that goes through a foe ages the next piece, and the last one knocks. */
    @GameTest(template = "rewind_empty", batch = "together.stripped", timeoutTicks = 160)
    public static void aPrintOnARunnerIsOnEveryImageOfThem(GameTestHelper h) {
        NewHero hero = hero(h, false), runner = new NewHero(h, NewPowers.REDSHIFT, 10, true);
        Pillager foe = hero.foe(1, 6, true);
        hero.check(() -> {
            hero.ally(runner);
            runner.p.setPos(hero.at(6, 2, 3.2));
            hero.look(runner.p.position().add(0, 1.2, 0));
            tap(hero, PRINT);
        });
        hero.after(PRINT_LANDS + 2, () -> {
            hero.ok(Stripped.on(runner.p), "The hand is on their back, told " + hero.told);
            runner.p.setPos(hero.at(6, 2, 2));
            // Four images past them, which is a piece each: what it holds, helmet, legs, chest.
            RedshiftFixture.ran(runner, 22);
            tap(runner, STOP);
        });
        hero.after(PRINT_LANDS + 60, () -> {
            Places.Body b = Places.of(foe);
            hero.ok(hurt(foe) > 0, "The light still hits");
            hero.ok(b != null && Places.gone(foe, Place.HOLDS) && Places.gone(foe, Place.HEAD), "and what it aged on the way through has gone: " + states(foe));
            hero.ok(!Stripped.on(runner.p), "One run, one print");
            runner.clean();
        });
        hero.finish(PRINT_LANDS + 64, () -> {});
    }

    /** As foes: a hand on any image, and the runner's own light brings it home to them. */
    @GameTest(template = "rewind_empty", batch = "together.stripped_foes", timeoutTicks = 160)
    public static void aRunnersOwnLightBringsTheRotHome(GameTestHelper h) {
        NewHero hero = hero(h, true), runner = new NewHero(h, NewPowers.REDSHIFT, 10, true);
        hero.check(() -> {
            hero.pvp();
            runner.p.setPos(hero.at(6, 2, 1));
            RedshiftFixture.ran(runner, 10);
            hero.p.setPos(hero.at(4.2, 2, 7));
            hero.look(hero.at(6, 3.1, 7));
            tap(hero, PRINT);
        });
        hero.after(PRINT_LANDS + 2, () -> { hero.ok(Stripped.on(runner.p) && !Places.any(runner.p), "On the light, and not on them yet, told " + hero.told); tap(runner, STOP); });
        hero.after(PRINT_LANDS + 50, () -> { hero.ok(Places.any(runner.p), "Home with the light"); runner.clean(); });
        hero.finish(PRINT_LANDS + 54, () -> {});
    }

    // ---- Tread Lightly

    /** Four weights walking past an old wall take down what is near, not what is far; with three they don't. It all comes back. */
    @GameTest(template = "rewind_empty", batch = "together.tread", timeoutTicks = 60 + WALL_BACK + 60)
    public static void aHeavyFootstepBreaksWhatIsOldRoundIt(GameTestHelper h) {
        NewHero hero = hero(h, true), heavy = HeavyFixture.hero(h, 20, true);
        hero.p.setPos(hero.at(10, 2, 1));
        heavy.p.setPos(hero.at(3, 2, 1.5));
        BlockPos near = BlockPos.containing(hero.at(3, 2.1, 6)), far = BlockPos.containing(hero.at(10, 2.1, 10));
        hero.check(() -> {
            hero.ally(heavy);
            Map<BlockPos, Integer> cells = new HashMap<>();
            for (int y = 0; y < 2; y++) { for (BlockPos foot : new BlockPos[]{near, far}) { h.getLevel().setBlockAndUpdate(foot.above(y), Blocks.STONE_BRICKS.defaultBlockState()); cells.put(foot.above(y), 0); } }
            hero.ok(Surfaces.lay(hero.p, hero.p.position(), cells, 400) != null, "Fixture: both posts are old");
            for (int i = 0; i < 3; i++) HeavyFixture.load(heavy.p, Blocks.STONE.defaultBlockState());
        });
        for (int i = 1; i <= 10; i++) hero.after(10 + i, () -> { heavy.p.setOnGround(true); heavy.p.setPos(heavy.p.position().add(0, 0, .22)); });
        hero.after(24, () -> { hero.ok(!h.getLevel().getBlockState(near).isAir(), "Three weights shake nothing down"); HeavyFixture.load(heavy.p, Blocks.STONE.defaultBlockState()); hero.ok(Load.lifted(heavy.p) == 4, "Fixture: four now"); });
        for (int i = 1; i <= 10; i++) hero.after(24 + i, () -> { heavy.p.setOnGround(true); heavy.p.setPos(heavy.p.position().add(0, 0, .22)); });
        hero.after(50, () -> {
            for (int y = 0; y < 2; y++) hero.ok(h.getLevel().getBlockState(near.above(y)).isAir(), "Four do: " + h.getLevel().getBlockState(near.above(y)));
            hero.ok(!h.getLevel().getBlockState(far).isAir(), "but not across the room");
            heavy.p.setPos(hero.at(7, 2, 2));
        });
        hero.after(50 + WALL_BACK + 30, () -> { hero.ok(h.getLevel().getBlockState(near).is(Blocks.STONE_BRICKS), "And it comes back: " + h.getLevel().getBlockState(near)); heavy.clean(); });
        hero.finish(50 + WALL_BACK + 34, () -> {});
    }

    /** As foes: a hand on what they hold up works down into their arms, and the next blow bursts it over them. */
    @GameTest(template = "rewind_empty", batch = "together.tread_foes", timeoutTicks = 160)
    public static void whatAFoeHoldsUpRotsAndBurstsOverThem(GameTestHelper h) {
        NewHero hero = hero(h, true), heavy = HeavyFixture.hero(h, 10, true);
        Pillager mob = hero.foe(4, 1, true);
        hero.check(() -> {
            hero.pvp();
            heavy.p.setPos(hero.at(5, 2, 4.4));
            HeavyFixture.load(heavy.p, Blocks.STONE.defaultBlockState());
        });
        hero.after(12, () -> { hero.look(Load.last(heavy.p).middle()); tap(hero, PRINT); });
        hero.after(12 + PRINT_LANDS + 10, () -> { hit(heavy, mob); hero.ok(!Load.empty(heavy.p), "Too soon, and nothing comes of it, told " + hero.told); });
        hero.after(12 + PRINT_LANDS + 48, () -> {
            hero.ok(Places.old(heavy.p, Place.HOLDS), "It is in their arms: " + states(heavy.p));
            float had = heavy.p.getHealth();
            hit(heavy, mob);
            hero.ok(Load.empty(heavy.p) && heavy.p.getHealth() < had, "It comes down on them: " + had + " to " + heavy.p.getHealth());
            heavy.clean();
        });
        hero.finish(12 + PRINT_LANDS + 52, () -> {});
    }
    private static void hit(NewHero who, Pillager by) { who.p.setHealth(who.p.getMaxHealth()); who.p.invulnerableTime = 0; who.p.hurt(who.p.damageSources().mobAttack(by), 1); }

    // ---- Moth-Eaten

    /** Along a friend's shadow, which it does no harm, into the foe's whose shadow it touches, and then into the foe. */
    @GameTest(template = "rewind_empty", batch = "together.moth", timeoutTicks = 260)
    public static void rotRunsAlongAShadowAndIntoWhoseItTouches(GameTestHelper h) {
        ShadeFixture.hour(h, EVENING_LIGHT);
        NewHero hero = hero(h, false), shade = new NewHero(h, NewPowers.SHADE, 10, true);
        Pillager[] foes = new Pillager[2];
        hero.check(() -> {
            hero.ally(shade);
            shade.p.setPos(hero.at(1.5, 2, 5));
            Shadows.Fall fall = Shadows.fall(shade.p);
            hero.ok(fall.lies() && fall.length() > 2.5, "Fixture: a long shadow: " + fall);
            Vec3 on = fall.foot().lerp(fall.tip(), .45);
            hero.p.setPos(on.add(0, 0, -1.7));
            foes[0] = hero.foe(0, 0, true); foes[0].setPos(fall.foot().lerp(fall.tip(), .95));
            foes[1] = hero.foe(0, 0, true); foes[1].setPos(hero.at(5, 2, 11));
            ShadeFixture.moved();
            hero.look(on);
            tap(hero, PRINT);
        });
        hero.after(70, () -> hero.ok(Places.old(foes[0], Place.LEGS), "Its shadow first, then its legs: " + states(foes[0]) + ", told " + hero.told));
        hero.after(150, () -> {
            for (Place at : Place.values()) hero.ok(Places.any(foes[0]) && (Places.old(foes[0], at) || Places.gone(foes[0], at)), "then all of it, " + at + ": " + states(foes[0]));
            hero.ok(!Places.any(shade.p), "Shade is none the worse");
            hero.ok(!Places.any(foes[1]), "Whoever's shadow lies apart is never reached");
            shade.clean();
        });
        hero.finish(154, () -> {});
    }

    /** As foes: a shadow full of holes hides nobody, for five seconds. */
    @GameTest(template = "rewind_empty", batch = "together.holed", timeoutTicks = 220)
    public static void aShadowFullOfHolesHidesNobody(GameTestHelper h) {
        ShadeFixture.hour(h, EVENING_LIGHT);
        NewHero hero = hero(h, true), shade = new NewHero(h, NewPowers.SHADE, 20, true);
        hero.check(() -> {
            hero.pvp();
            ShadeFixture.rested(shade);
            shade.p.setPos(hero.at(1.5, 2, 5));
            Shadows.Fall fall = Shadows.fall(shade.p);
            Vec3 on = fall.foot().lerp(fall.tip(), .5);
            hero.p.setPos(on.add(0, 0, -1.7));
            ShadeFixture.moved();
            hero.look(on);
            tap(hero, PRINT);
        });
        hero.after(PRINT_LANDS + 4, () -> {
            hero.ok(MothEaten.holed(shade.p), "Full of holes, told " + hero.told);
            shade.ready();
            hero.ok(shade.press(UNDER) != AbilityUseResult.SUCCESS, "There is nothing left of it to go into");
        });
        hero.after(PRINT_LANDS + MothEaten.HOLED + 4, () -> { hero.ok(!MothEaten.holed(shade.p), "It mends"); shade.clean(); });
        hero.finish(PRINT_LANDS + MothEaten.HOLED + 8, () -> {});
    }

    // ---- The three made before Entropy was

    /** A friend's sunlight dries an old foe right out: it crumbles without being struck. */
    @GameTest(template = "rewind_empty", batch = "together.bone_dry", timeoutTicks = 60)
    public static void sunlightCrumblesWhatIsOld(GameTestHelper h) {
        NewHero hero = hero(h, true), sun = new NewHero(h, NewPowers.SUNBORN, 10, true);
        Pillager foe = hero.foe(0, 5, true);
        hero.check(() -> {
            hero.ally(sun);
            sun.p.setPos(hero.at(3, 2, 2));
            com.jayptucker.heroesevolved.sunborn.Daylight.DAYLIGHT.fill(sun.p);
            EntropyFixtures.old(hero, foe, Place.CHEST);
            sun.look(foe.getBoundingBox().getCenter());
            sun.ok(sun.press("sunborn_sunshot") == AbilityUseResult.SUCCESS, "Sunshot, told " + sun.told);
            sun.release("sunborn_sunshot");
        });
        hero.finish(20, () -> {
            hero.bothTold(sun, "bone_dry");
            sun.clean();
            hero.ok(Places.gone(foe, Place.CHEST), "Its chest has gone to powder: " + states(foe));
        });
    }

    /** Back out of a Worldwalker's old land, with an Entropy beside them: years have gone by in there. */
    @GameTest(template = "rewind_empty", batch = "together.years", timeoutTicks = 60)
    public static void yearsGoByInTheOldLand(GameTestHelper h) {
        NewHero hero = hero(h, true), walker = new NewHero(h, NewPowers.WORLDWALKING, 10, true);
        Pillager foe = hero.foe(0, 5, true);
        hero.check(() -> {
            hero.ally(walker);
            walker.p.setPos(hero.at(3, 2, 2));
            Places.exiled(walker.p, foe);
            hero.ok(Places.any(foe), "It comes back old: " + states(foe));
            hero.bothTold(walker, "years_go_by");
            walker.clean();
        });
        hero.finish(4, () -> {});
    }

    /** Rusted through, a foe's iron comes off to a friend's Pull in flakes: twice as many Lodes. */
    @GameTest(template = "rewind_empty", batch = "together.rust_belt", timeoutTicks = 80)
    public static void rustedIronComesOffInFlakes(GameTestHelper h) {
        NewHero hero = hero(h, true), aurora = new NewHero(h, NewPowers.AURORA, 10, true);
        Pillager foe = hero.foe(0, 7, true);
        hero.check(() -> {
            hero.ally(aurora);
            aurora.p.setPos(hero.at(5, 2, 1));
            hero.p.setPos(hero.at(8, 2, 2));
            foe.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_CHESTPLATE));
            EntropyFixtures.old(hero, foe, Place.CHEST);
            hero.ok(Places.rusted(foe), "Fixture: the iron has rusted: " + states(foe));
            aurora.look(foe.getBoundingBox().getCenter());
            aurora.ok(aurora.press("aurora_pull") == AbilityUseResult.SUCCESS, "Pull, told " + aurora.told);
            aurora.release("aurora_pull");
        });
        hero.finish(30, () -> { try { hero.bothTold(aurora, "rust_belt"); } finally { aurora.clean(); } });
    }
}
