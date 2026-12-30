package com.jayptucker.heroesevolved.hydro;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.hydro.HydroMoves.Move;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.jayptucker.heroesevolved.newpower.NewHero.hurt;

/** One body of water, and it is always somewhere: where a move leaves it, what calling it home does, and the five moves. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class HydroMovesGameTests {
    static final String WHIP = Move.WHIP.key, CALL = Move.CALL.key, WAVE = Move.WAVE.key, ARMS = Move.OCTOPUS.key, WHIRL = Move.WHIRL.key;

    /** A hydrokinetic at {@code level} with a cow of water who has learned {@code nodes} (each as the tree names it, without the power). */
    static NewHero hero(GameTestHelper h, int level, String... nodes) {
        h.getLevel().setWeatherParameters(6000, 0, false, false);
        String[] ids = new String[nodes.length];
        for (int i = 0; i < nodes.length; i++) ids[i] = "hydrokinesis_" + nodes[i];
        NewHero hero = new NewHero(h, ModAbilities.HYDROKINESIS_ID, level, ids);
        HydroFixtures.cow(hero.p);
        return hero;
    }
    static void hold(NewHero hero, String key) {
        hero.ready();
        AbilityUseResult result = hero.press(key);
        hero.ok(result == AbilityUseResult.SUCCESS, key + " was refused (" + result + "): " + hero.told);
    }
    static void tap(NewHero hero, String key) { hold(hero, key); hero.release(key); }
    static void sneak(NewHero hero, boolean on) { hero.p.setShiftKeyDown(on); }
    static Waters.Body lay(NewHero hero, double x, double z) { return HydroFixtures.lay(hero.p, hero.p.position().add(x, 0, z)); }
    static Waters.Body water(NewHero hero) { return Waters.of(hero.p).getFirst(); }
    static boolean at(Waters.Body b, Vec3 place, double within) { return b.at.subtract(place).horizontalDistance() < within; }
    static float blow(NewHero hero, double base) { return (float) (base * NewPowers.grown(12)); }
    static void near(NewHero hero, double is, double should, String what) { hero.ok(Math.abs(is - should) < .06 * should + .05, what + ": " + is + ", not " + should); }

    // ---- The rule

    @GameTest(template = "rewind_empty", batch = "hydro.rule.stays", timeoutTicks = 60)
    public static void whatTheWhipCracksItLiesUnder(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 6, true);
        hero.check(() -> { hero.ok(Waters.home(hero.p), "It starts round the waist"); hero.look(Casts.centre(foe)); tap(hero, WHIP); });
        hero.finish(12, () -> {
            near(hero, hurt(foe), blow(hero, 5), "One crack");
            hero.ok(HydroService.soaked(foe), "It drenches");
            hero.ok(!Waters.home(hero.p) && water(hero).shape == Waters.Shape.LYING && at(water(hero), foe.position(), 1.5), "And the water stays there: " + water(hero).shape);
        });
    }

    @GameTest(template = "rewind_empty", batch = "hydro.rule.from", timeoutTicks = 60)
    public static void theNextMoveStartsWhereItLies(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        // Dried, a whip reaches six blocks from the waist: they stand at eight, and three from where the water is.
        Pillager foe = hero.foe(0, 8, true);
        hero.check(() -> {
            Waters.dry(hero.p);
            hero.ok(Waters.size(hero.p) == HydroGeometry.DOG && Whips.reach(hero.p) < 7, "A dog of it doesn't reach that far");
            hero.look(Casts.centre(foe)); lay(hero, 0, 5); tap(hero, WHIP);
        });
        hero.finish(10, () -> near(hero, hurt(foe), blow(hero, 5) * HydroGeometry.force(HydroGeometry.DOG), "It cracks out of the puddle"));
    }

    @GameTest(template = "rewind_empty", batch = "hydro.rule.home", timeoutTicks = 80)
    public static void calledHomeItHitsEveryoneInBetweenOnce(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager one = hero.foe(0, 6, true), two = hero.foe(0, 3, true), aside = hero.foe(4, 4, true), beyond = hero.foe(0, 12, true);
        hero.check(() -> { lay(hero, 0, 8.5); tap(hero, CALL); });
        hero.after(HydroGeometry.WARNING - 2, () -> hero.ok(hurt(one) + hurt(two) == 0, "The ground goes dark first, for half a second"));
        hero.finish(34, () -> {
            near(hero, hurt(one), blow(hero, Homeward.BLOW), "The first on the way");
            near(hero, hurt(two), blow(hero, Homeward.BLOW), "And the second, once");
            hero.ok(HydroService.soaked(one) && hurt(aside) == 0 && hurt(beyond) == 0, "Nobody off the line, and nobody behind it");
            hero.ok(Waters.home(hero.p), "And it is round the waist again: " + water(hero).shape);
        });
    }

    @GameTest(template = "rewind_empty", batch = "hydro.rule.nothing")
    public static void thereIsNothingToCallWhileItIsHome(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        hero.check(() -> {
            hero.ready();
            hero.ok(hero.press(CALL) != AbilityUseResult.SUCCESS && !hero.told.equals("nothing"), "Refused, and they are told why");
        });
        hero.clean(); h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "hydro.rule.size")
    public static void fireDriesItByOneSizeAndABucketBringsItBack(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        hero.check(() -> {
            hero.ok(Waters.size(hero.p) == HydroGeometry.COW, "A cow of it: " + Waters.size(hero.p));
            float full = HydroMoves.damage(hero.p, 10);
            Waters.dry(hero.p);
            hero.ok(Waters.size(hero.p) == HydroGeometry.DOG, "Dried, a dog");
            near(hero, HydroMoves.damage(hero.p, 10), full * .67, "Which hits a third less hard");
            hero.p.getInventory().setItem(3, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.WATER_BUCKET));
            hero.ok(Waters.pour(hero.p) && Waters.size(hero.p) == HydroGeometry.COW, "A bucket brings it back");
            hero.ok(hero.p.getInventory().getItem(3).is(net.minecraft.world.item.Items.BUCKET), "And is left empty");
        });
        hero.clean(); h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "hydro.rule.ice", timeoutTicks = 80)
    public static void iceHoldsItWhereItIsUntilItIsCalled(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        hero.check(() -> {
            Waters.Body b = lay(hero, 0, 6);
            hero.ok(Waters.freeze(b, HydroGeometry.FROZEN), "Ice takes it");
            hero.ready();
            hero.ok(hero.press(WHIP) != AbilityUseResult.SUCCESS, "Nothing else can have it");
            tap(hero, CALL);
        });
        hero.finish(30, () -> hero.ok(Waters.home(hero.p), "Called, the ice breaks and it comes: " + water(hero).shape));
    }

    @GameTest(template = "rewind_empty", batch = "hydro.rule.skin")
    public static void onlyWaterAtTheWaistFights(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 3, true);
        hero.check(() -> {
            hero.look(Casts.centre(foe));
            lay(hero, 0, 14);
            hero.ok(HydroCombat.strike(hero.p) == -1, "With the water far off there are only their hands");
        });
        hero.clean(); h.succeed();
    }

    // ---- Water Whip

    @GameTest(template = "rewind_empty", batch = "hydro.whip.held", timeoutTicks = 80)
    public static void heldTheWhipDragsThemBackWithIt(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 8, false);
        hero.check(() -> { hero.look(Casts.centre(foe)); hold(hero, WHIP); });
        hero.finish(40, () -> {
            hero.release(WHIP);
            hero.ok(foe.distanceTo(hero.p) < 4.5, "Hauled in: " + foe.distanceTo(hero.p));
            hero.ok(Waters.home(hero.p), "And the water with them");
        });
    }

    @GameTest(template = "rewind_empty", batch = "hydro.whip.trap", timeoutTicks = 60)
    public static void laidFlatItTripsTheNextOneInIt(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        hero.check(() -> { hero.look(hero.p.position().add(0, 0, 5)); sneak(hero, true); tap(hero, WHIP); sneak(hero, false); });
        Pillager[] foe = new Pillager[1];
        hero.after(8, () -> { hero.ok(water(hero).trap, "It lies in wait"); foe[0] = hero.foe(0, 5, true); });
        hero.finish(18, () -> { near(hero, hurt(foe[0]), blow(hero, 4), "Over they go"); hero.ok(!water(hero).trap, "Once"); });
    }

    @GameTest(template = "rewind_empty", batch = "hydro.whip.round", timeoutTicks = 40)
    public static void sprintingItGoesAllTheWayRound(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        // Room behind them, inside the test.
        hero.p.setPos(hero.p.position().add(0, 0, 3.5));
        Pillager left = hero.foe(-3, 0, true), behind = hero.foe(0, -3, true);
        hero.check(() -> { hero.p.setSprinting(true); tap(hero, WHIP); });
        hero.finish(14, () -> { near(hero, hurt(left), blow(hero, 4), "Beside"); near(hero, hurt(behind), blow(hero, 4), "Behind"); hero.ok(Waters.home(hero.p), "Back in at the waist"); });
    }

    // ---- Call the Tide's others

    @GameTest(template = "rewind_empty", batch = "hydro.call.friend", timeoutTicks = 60)
    public static void sentToAFriendItWashesThem(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        LivingEntity wolf = com.jayptucker.heroesevolved.newpower.NewPowerSweepGameTests.friend(hero, 0, 6);
        hero.check(() -> { wolf.setRemainingFireTicks(400); hero.look(Casts.centre(wolf)); sneak(hero, true); tap(hero, CALL); sneak(hero, false); });
        hero.finish(30, () -> hero.ok(!wolf.isOnFire() && !Waters.home(hero.p) && at(water(hero), wolf.position(), 2), "Out, and the water beside them: " + water(hero).shape));
    }

    @GameTest(template = "rewind_empty", batch = "hydro.call.ride", timeoutTicks = 60)
    public static void sprintingTheyRideItAndLeapOffTheCrest(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        hero.check(() -> { hero.p.setSprinting(true); tap(hero, CALL); });
        hero.after(3, () -> { hero.ok(Riding.riding(hero.p) && hero.p.getDeltaMovement().z > .5, "Riding: " + hero.p.getDeltaMovement()); hero.ready(); hero.press(CALL); });
        hero.finish(5, () -> hero.ok(HydroMoves.flagged(hero.p, HydroMoves.LEAPING), "The key again leaps"));
    }

    // ---- Crashing Wave

    @GameTest(template = "rewind_empty", batch = "hydro.wave.tap", timeoutTicks = 80)
    public static void aWaveRollsOverThemAndLiesWhereItBroke(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager one = hero.foe(-1, 4, true), two = hero.foe(1, 6, true);
        hero.check(() -> tap(hero, WAVE));
        hero.finish(40, () -> {
            near(hero, hurt(one), blow(hero, Swells.BLOW), "The first");
            near(hero, hurt(two), blow(hero, Swells.BLOW), "The second");
            hero.ok(water(hero).away() && water(hero).at.distanceTo(hero.p.position()) > 6, "It lies out there");
        });
    }

    @GameTest(template = "rewind_empty", batch = "hydro.wave.held", timeoutTicks = 80)
    public static void heldItClimbsAndHitsHarder(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 6, true);
        hero.check(() -> hold(hero, WAVE));
        hero.after(HydroGeometry.WARNING, () -> hero.ok(hurt(foe) == 0, "It climbs for as long as the key is down"));
        hero.finish(64, () -> { hero.release(WAVE); hero.ok(hurt(foe) > blow(hero, Swells.BLOW) * 1.4, "As tall as it gets: " + hurt(foe)); });
    }

    @GameTest(template = "rewind_empty", batch = "hydro.wave.wall", timeoutTicks = 60)
    public static void aWallOfItTakesInShots(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager archer = hero.foe(0, 9, true);
        net.minecraft.world.entity.projectile.Arrow[] arrow = new net.minecraft.world.entity.projectile.Arrow[1];
        hero.check(() -> { sneak(hero, true); tap(hero, WAVE); sneak(hero, false); hero.ok(water(hero).shape == Waters.Shape.WALL, "It stands"); });
        hero.after(6, () -> arrow[0] = hero.arrow(archer, new Vec3(0, 1.3, 8), new Vec3(0, 0, -1.5)));
        hero.finish(16, () -> hero.ok(arrow[0].isRemoved() && hero.p.getHealth() == hero.p.getMaxHealth(), "The arrow sinks in it"));
    }

    // ---- Octopus Form

    @GameTest(template = "rewind_empty", batch = "hydro.arms.stand", timeoutTicks = 60)
    public static void theArmsSwatWhoeverIsNearTheWater(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(2, 9, true), here = hero.foe(-2, 1, true);
        hero.check(() -> { lay(hero, 0, 9); hero.look(hero.p.position().add(5, 1, 0)); tap(hero, ARMS); });
        hero.finish(20, () -> hero.ok(hurt(foe) >= blow(hero, 2.4) * .95 && hurt(here) == 0, "Where it lies, and nowhere else: " + hurt(foe) + ", " + hurt(here)));
    }

    @GameTest(template = "rewind_empty", batch = "hydro.arms.worn", timeoutTicks = 60)
    public static void wornTheyTakeAThirdOffAndBurst(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        hero.check(() -> hold(hero, ARMS));
        Pillager[] foe = new Pillager[1];
        hero.after(Press.HOLD + 7, () -> {
            hero.release(ARMS);
            hero.ok(Arms.worn(hero.p), "Held, they are worn");
            near(hero, HydroNodes.shelter(hero.p, hero.p, 10), 6.5, "A third off");
            foe[0] = hero.foe(0, 3, true);
            hero.ready();
            hero.press(ARMS);
            near(hero, hurt(foe[0]), blow(hero, 7), "Every arm at once");
            hero.ok(!Arms.worn(hero.p) && Waters.home(hero.p), "And they are gone back in");
        });
        hero.finish(Press.HOLD + 9, () -> {});
    }

    // ---- Maelstrom

    @GameTest(template = "rewind_empty", batch = "hydro.whirl.pull", timeoutTicks = 80)
    public static void theWhirlpoolDragsThemIn(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(4.5, 7, false);
        Vec3 middle = hero.p.position().add(0, 0, 7);
        hero.check(() -> { lay(hero, 0, 7); hero.look(middle); tap(hero, WHIRL); });
        hero.finish(45, () -> hero.ok(foe.position().subtract(middle).horizontalDistance() < 3 && HydroService.soaked(foe), "In: " + foe.position().subtract(middle).horizontalDistance()));
    }

    @GameTest(template = "rewind_empty", batch = "hydro.whirl.spout", timeoutTicks = 80)
    public static void heldItStandsUpAndTheKeyAgainBringsItDown(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        hero.check(() -> { hero.look(hero.p.position().add(0, 0, 8)); hold(hero, WHIRL); });
        hero.after(Press.HOLD + 12, () -> {
            hero.release(WHIRL);
            hero.ok(HydroService.storming(hero.p), "The waterspout stands");
            hero.press(WHIRL);
            hero.ok(!HydroService.storming(hero.p) && water(hero).away(), "And comes down where it was");
        });
        hero.finish(Press.HOLD + 14, () -> {});
    }

    @GameTest(template = "rewind_empty", batch = "hydro.whirl.calm", timeoutTicks = 60)
    public static void lyingStillItMends(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        LivingEntity wolf = com.jayptucker.heroesevolved.newpower.NewPowerSweepGameTests.friend(hero, 1, 1);
        hero.check(() -> { wolf.setHealth(2); sneak(hero, true); tap(hero, WHIRL); sneak(hero, false); });
        hero.finish(45, () -> hero.ok(wolf.getHealth() >= 4.9, "Three health in two seconds: " + wolf.getHealth()));
    }

    // ---- High Tide

    @GameTest(template = "rewind_empty", batch = "hydro.tide", timeoutTicks = 60)
    public static void inHighTideTheGroundIsAllTheirsAndAfterItThereIsNone(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 5, true);
        hero.check(() -> {
            Tides.TIDES.glow(hero.p, 1);
            hold(hero, WHIP); hero.ready(); hero.press(CALL); hero.release(WHIP); hero.release(CALL);
            hero.ok(Tides.TIDES.surging(hero.p) && Waters.size(hero.p) == HydroGeometry.WHALE, "The two keys together");
            hero.look(Casts.centre(foe));
        });
        hero.after(3, () -> tap(hero, WHIP));
        hero.finish(14, () -> {
            hero.ok(hurt(foe) > blow(hero, 5) * 1.2, "It comes up behind them, wherever they are: " + hurt(foe));
            Tides.TIDES.endSurge(hero.p);
            hero.ready();
            hero.ok(Waters.gone(hero.p) && hero.press(WHIP) != AbilityUseResult.SUCCESS, "Then there is none");
            hero.ok(Tides.TIDES.topUp(hero.p) && Waters.home(hero.p), "Until a friend empties a bucket over them");
        });
    }
}
