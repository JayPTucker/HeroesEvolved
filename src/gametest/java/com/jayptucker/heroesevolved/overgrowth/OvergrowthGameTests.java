package com.jayptucker.heroesevolved.overgrowth;

import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.Kind;
import com.jayptucker.heroesevolved.worldwalking.Seams;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

import static com.jayptucker.heroesevolved.newpower.NewHero.hurt;
import static com.jayptucker.heroesevolved.overgrowth.Bark.BARK;
import static com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.*;

/**
 * What Overgrowth does: a plant goes on growing until it is picked and strikes as hard as it is old; bark hurries it and is
 * how many can be kept; blossom mends until it is picked; hedges, trees, leashes and snares; wild, and the wood that closes;
 * what each skill adds, and what light, iron and a seam do to a garden.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class OvergrowthGameTests {
    private static final String BURR = "overgrowth_burr", TENDRIL = "overgrowth_tendril", SPRING = "overgrowth_spring", HEDGE = "overgrowth_hedge", TREE = "overgrowth_tree";

    private static NewHero hero(GameTestHelper h, int level, String... nodes) { return hero(h, level, false, nodes); }
    private static NewHero hero(GameTestHelper h, int level, boolean real, String... nodes) {
        String[] ids = new String[nodes.length];
        for (int i = 0; i < nodes.length; i++) ids[i] = "overgrowth_" + nodes[i];
        NewHero hero = new NewHero(h, NewPowers.OVERGROWTH, level, real, ids);
        BARK.fill(hero.p);
        return hero;
    }
    private static void tap(NewHero hero, String move) { hero.ready(); hero.ok(hero.press(move) == AbilityUseResult.SUCCESS, move + " casts"); hero.release(move); }
    private static void at(NewHero hero, LivingEntity t, String move) { hero.look(Casts.centre(t)); tap(hero, move); }
    private static Plant only(NewHero hero, Kind kind) {
        List<Plant> all = Garden.of(hero.p).stream().filter(g -> g.kind == kind).toList();
        hero.ok(all.size() == 1, "One " + kind + ": " + all.size());
        return all.getFirst();
    }
    /** As old as this, at once. */
    private static void old(Plant g, double growth) { while (g.stage() < stage(growth)) g.feed(); g.growth = growth; }
    private static boolean near(double a, double b, double by) { return Math.abs(a - b) <= by; }

    /** The flare's last days hurry a garden under the sun they are happening to: the new world's countdown there, and not the old Overworld. */
    @GameTest(template = "rewind_empty", batch = "flare.watch", timeoutTicks = 100)
    public static void theNewWorldsFlareHurriesAGardenThere(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var there = com.jayptucker.heroesevolved.newworld.NewWorld.world(server);
        h.assertTrue(there != null, "The new world is there");
        try {
            com.jayptucker.heroesevolved.flare.FlareWatch.clear(server);
            h.assertTrue(!Garden.flare(there), "Nothing hurries it while nobody knows");
            com.jayptucker.heroesevolved.flare.FlareWatch.hitsIn(server, 60 * 60 * 1000L);
            h.assertTrue(Garden.flare(there), "An hour before it hits, everything grows twice as fast");
            h.assertTrue(!Garden.flare(server.overworld()), "The old world's sun is well");
            com.jayptucker.heroesevolved.flare.FlareWatch.turn(server);
            h.assertTrue(!Garden.flare(there), "Turned aside, it is only the sun");
            h.succeed();
        } finally {
            com.jayptucker.heroesevolved.flare.FlareWatch.clear(server);
        }
    }

    // ---- The rule

    /** A burr sticks, drinks from them (twice as fast as in bare ground), and picked ripe bursts on everyone near with a new burr each. */
    @GameTest(template = "rewind_empty", batch = "overgrowth.burr", timeoutTicks = 200)
    public static void aBurrGrowsOnWhoeverWearsItUntilItIsPicked(GameTestHelper h) {
        NewHero hero = hero(h, 3);
        Pillager foe = hero.foe(0, 5, true), beside = hero.foe(1.8, 5, true), far = hero.foe(-4, 6, true);
        hero.check(() -> at(hero, foe, BURR));
        hero.after(20, () -> {
            Burr burr = Burr.on(hero.p, foe);
            hero.ok(burr != null && burr.stage() == 0, "It sticks, a sprout");
            hero.ok(near(burr.rate, 2 * soil(h.getLevel().getBlockState(below(foe.position()))).rate, .01), "Drinking from a foe, it grows twice as fast: " + burr.rate);
            hero.ok(BARK.of(hero.p) == 4, "Planting costs no bark");
        });
        hero.after(110, () -> hero.ok(Burr.on(hero.p, foe).stage() >= 1 && hurt(foe) > 0, "It pricks, and comes of age by itself"));
        hero.after(112, () -> { old(Burr.on(hero.p, foe), RIPE); foe.setHealth(foe.getMaxHealth()); tap(hero, SPRING); });
        hero.finish(122, () -> {
            hero.ok(hurt(foe) >= BURST * .9 && hurt(foe) < BURST * 1.8, "The pod bursts on them: " + hurt(foe));
            hero.ok(hurt(beside) > 0 && hurt(beside) < hurt(foe) && Burr.on(hero.p, beside) != null, "and on whoever is near, with a new burr: " + hurt(beside));
            hero.ok(hurt(far) == 0, "and no further");
            hero.ok(Burr.on(hero.p, foe) == null, "What was picked is gone");
        });
    }

    /** The same plant picked young and old: it strikes as hard as it is old, and only a ripe one gives back a ring. */
    @GameTest(template = "rewind_empty", batch = "overgrowth.age", timeoutTicks = 80)
    public static void aPlantStrikesAsHardAsItIsOld(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager young = hero.foe(-3, 4, true), old = hero.foe(3, 4, true);
        hero.check(() -> {
            hero.ok(strikes(0) < strikes(GROWN - 1) && strikes(GROWN - 1) < strikes(GROWN) && strikes(RIPE - 1) < strikes(RIPE) && strikes(RIPE) == 1, "Every tick of growing is worth something");
            Garden.plant(new Burr(hero.p, young, Vec3.ZERO));
            old(Garden.plant(new Burr(hero.p, old, Vec3.ZERO)), RIPE);
            BARK.spend(hero.p, 3);
            float a = hurt(young), b = hurt(old);
            for (Plant g : List.copyOf(Garden.of(hero.p))) Garden.pick(g, Plant.Aim.of(hero.p), 1);
            hero.ok(hurt(old) - b > 4 * (hurt(young) - a) && hurt(young) > a, "Young " + (hurt(young) - a) + ", old " + (hurt(old) - b));
            hero.ok(near(BARK.of(hero.p), 4, .05), "One ring back for the ripe one: " + BARK.of(hero.p));
        });
        hero.clean(); h.succeed();
    }

    /** Four, six, eight and ten rings; as many plants; and one more sends the oldest to seed. Hurrying costs a ring an age. */
    @GameTest(template = "rewind_empty", batch = "overgrowth.bark", timeoutTicks = 80)
    public static void barkIsHowManyCanBeKeptAndWhatHurryingCosts(GameTestHelper h) {
        for (int[] row : new int[][] {{1, 4}, {9, 4}, {10, 6}, {20, 8}, {30, 10}}) {
            NewHero one = hero(h, row[0]);
            one.check(() -> one.ok(BARK.capacity(one.p) == row[1] && Garden.keeps(one.p) == row[1], "Level " + row[0] + ": " + BARK.capacity(one.p)));
            one.clean();
        }
        NewHero hero = hero(h, 1);
        hero.check(() -> {
            Plant first = Garden.plant(new Burr(hero.p, hero.at(2, 2, 6), new Vec3(0, 1, 0)));
            for (int i = 1; i < 5; i++) Garden.plant(new Burr(hero.p, hero.at(2 + i, 2, 6), new Vec3(0, 1, 0)));
            hero.ok(first.isGone() && Garden.of(hero.p).size() == 4, "The fifth sends the oldest to seed: " + Garden.of(hero.p).size());
            hero.look(hero.p.position().add(0, 0, 5));
            hero.ready();
            hero.ok(hero.press(BURR) == AbilityUseResult.SUCCESS, "Burr, held");
        });
        hero.after(24, () -> hero.release(BURR));
        hero.finish(40, () -> {
            hero.ok(near(BARK.of(hero.p), 2, .5), "Fed twice in the palm, two rings: " + BARK.of(hero.p));
            hero.ok(Garden.of(hero.p).stream().anyMatch(Plant::ripe), "and it lands ripe");
        });
    }

    /** Blossom mends whoever stands by it, slowly and never from more than two at once; picked, it stops. */
    @GameTest(template = "rewind_empty", batch = "overgrowth.mend", timeoutTicks = 260)
    public static void whatIsLeftRipeMendsUntilItIsPicked(GameTestHelper h) {
        NewHero hero = hero(h, 10), friend = new NewHero(h, NewPowers.SUNBORN, 5, true);
        friend.p.setPos(hero.at(5, 2, 7));
        hero.ally(friend);
        hero.check(() -> {
            friend.p.getFoodData().setFoodLevel(10);
            friend.p.setHealth(4);
            for (int i = 0; i < 4; i++) old(Garden.plant(new Burr(hero.p, hero.at(4 + i, 2, 8), new Vec3(0, 1, 0))), RIPE);
        });
        hero.after(105, () -> {
            float up = friend.p.getHealth() - 4;
            hero.ok(up >= 4 && up <= 12, "Two of the four count, a health a second each (six beats at most; all four would be 24): " + up);
            tap(hero, SPRING);
        });
        float[] then = new float[1];
        hero.after(125, () -> { then[0] = friend.p.getHealth(); hero.ok(Garden.of(hero.p).isEmpty(), "All picked: " + Garden.of(hero.p).size()); });
        hero.finish(190, () -> { try { hero.ok(friend.p.getHealth() == then[0], "Picked, it stops: " + friend.p.getHealth()); } finally { friend.clean(); } });
    }

    /** Cool Shade: by a friend's tree neither fire nor the flare's heat reaches anyone; a step out of it both do. */
    @GameTest(template = "rewind_empty", batch = "overgrowth.shade", timeoutTicks = 120)
    public static void coolShadeKeepsFireAndTheFlareOff(GameTestHelper h) {
        NewHero hero = hero(h, 10, "cool_shade");
        hero.check(() -> old(Garden.plant(new Tree(hero.p, hero.at(5, 2, 9), new Vec3(0, 0, 1), 1)), RIPE));
        hero.after(20, () -> {
            hero.p.setPos(hero.at(5, 2, 8));
            hero.ok(OvergrowthEvents.shaded(hero.p), "Under the crown");
            float had = hero.p.getHealth();
            hero.p.hurt(hero.p.damageSources().onFire(), 3);
            hero.ok(hero.p.getHealth() == had, "Fire can't touch them: " + hero.p.getHealth());
            hero.p.setPos(hero.at(5, 2, -8));
            hero.ok(!OvergrowthEvents.shaded(hero.p), "Out from under it");
        });
        hero.finish(40, () -> {});
    }

    // ---- Tendril

    /** The leash gets shorter by itself until they are at the root and can't lift their arms; picked, it throws them. */
    @GameTest(template = "rewind_empty", batch = "overgrowth.tendril", timeoutTicks = 260)
    public static void aLeashGetsShorterByItself(GameTestHelper h) {
        NewHero hero = hero(h, 3);
        Pillager foe = hero.foe(0, 7, false);
        hero.check(() -> at(hero, foe, TENDRIL));
        hero.after(20, () -> hero.ok(Tendril.held(hero.p, foe) != null, "It has hold of them"));
        double[] far = new double[1];
        hero.after(60, () -> {
            Tendril vine = Tendril.held(hero.p, foe);
            far[0] = foe.position().distanceTo(vine.root);
            hero.ok(far[0] <= leash(vine.growth, vine.size) + 1.6, "Held to its length: " + far[0] + " of " + leash(vine.growth, vine.size));
        });
        hero.after(170, () -> {
            Tendril vine = Tendril.held(hero.p, foe);
            hero.ok(vine != null && vine.ripe(), "Ripe after its eight seconds, less for drinking");
            hero.ok(foe.position().distanceTo(vine.root) < 3 && Captives.is(foe, Captives.How.HELD), "At the root, arms bound: " + foe.position().distanceTo(vine.root));
            foe.setHealth(foe.getMaxHealth());
            hero.look(hero.p.position().add(0, 3, 9));
            tap(hero, SPRING);
        });
        hero.finish(184, () -> {
            hero.ok(hurt(foe) >= SNAP * .9, "It snaps: " + hurt(foe));
            hero.ok(foe.getZ() > hero.p.getZ() + 2 || foe.getY() > hero.p.getY() + 1, "and throws them where you look");
            hero.ok(!Captives.is(foe, Captives.How.HELD), "and lets them go");
        });
    }

    /** A bent sapling waits for a foot, and hangs whoever it was. */
    @GameTest(template = "rewind_empty", batch = "overgrowth.snare", timeoutTicks = 120)
    public static void aSnareHangsTheFirstToStepThere(GameTestHelper h) {
        NewHero hero = hero(h, 3);
        Pillager foe = hero.foe(3, 7, true);
        hero.check(() -> { hero.p.setShiftKeyDown(true); hero.look(hero.at(5, 2, 6)); tap(hero, TENDRIL); hero.p.setShiftKeyDown(false); });
        hero.after(16, () -> {
            Plant snare = only(hero, Kind.SNARE);
            hero.ok(snare.is(ASLEEP), "It waits");
            foe.setNoAi(false);
            foe.setPos(snare.root);
        });
        hero.finish(44, () -> {
            hero.ok(Captives.is(foe, Captives.How.HUNG) && foe.getY() > hero.p.getY() + .4, "Up by one ankle: " + (foe.getY() - hero.p.getY()));
        });
    }

    /** A friend is caught out of a fall and set down. */
    @GameTest(template = "rewind_empty", batch = "overgrowth.catch", timeoutTicks = 100)
    public static void aTendrilNeverHurtsAFriend(GameTestHelper h) {
        NewHero hero = hero(h, 3), friend = new NewHero(h, NewPowers.SUNBORN, 5, true);
        friend.p.setPos(hero.at(5, 2, 8));
        hero.ally(friend);
        hero.check(() -> { hero.look(Casts.centre(friend.p)); tap(hero, TENDRIL); });
        hero.after(8, () -> hero.ok(Tendril.held(hero.p, friend.p) != null, "It has hold of the friend"));
        hero.finish(40, () -> { try {
            hero.ok(friend.p.getHealth() == friend.p.getMaxHealth(), "and never hurts them");
            hero.ok(BARK.of(hero.p) == 4, "nor counts as one kept");
        } finally { friend.clean(); } });
    }

    // ---- Hedge and tree

    /** Foes are stopped and held by it, their shots stop in it, and its planter walks through. */
    @GameTest(template = "rewind_empty", batch = "overgrowth.hedge", timeoutTicks = 160)
    public static void aHedgeStopsFoesAndTheirShotsAndLetsYouThrough(GameTestHelper h) {
        NewHero hero = hero(h, 6);
        Pillager foe = hero.foe(0, 7, false);
        foe.goalSelector.removeAllGoals(g -> true); foe.targetSelector.removeAllGoals(g -> true);
        hero.check(() -> { hero.look(hero.at(5, 2, 5)); tap(hero, HEDGE); });
        hero.after(10, () -> {
            Plant hedge = only(hero, Kind.HEDGE);
            hero.ok(length(hedge.path) > 6 && hedge(hedge.growth, hedge.age, false) < 1.3, "A line of it, knee high: " + length(hedge.path) + " by " + hedge(hedge.growth, hedge.age, false));
            old(hedge, GROWN);
        });
        Arrow[] shot = new Arrow[1];
        hero.after(16, () -> {
            Plant hedge = only(hero, Kind.HEDGE);
            hero.ok(hedge(hedge.growth, hedge.age, false) > 2.1, "Over your head, grown: " + hedge(hedge.growth, hedge.age, false));
            Vec3 middle = along(hedge.path, .5);
            foe.setPos(middle.x, foe.getY(), middle.z + 1.6);
            for (int i = 0; i < 12; i++) foe.move(MoverType.SELF, new Vec3(0, 0, -.35));
            hero.ok(foe.getZ() > middle.z - .1, "A foe can't walk through: " + (foe.getZ() - middle.z));
            hero.p.setPos(middle.x + 1.5, hero.p.getY(), middle.z - 1.5);
            for (int i = 0; i < 9; i++) hero.p.move(MoverType.SELF, new Vec3(0, 0, .35));
            hero.ok(hero.p.getZ() > middle.z + 1, "Its planter does: " + (hero.p.getZ() - middle.z));
            hero.p.setPos(hero.at(5, 2, 2));
            shot[0] = hero.arrow(foe, new Vec3(-1.5, 1.2, 6), new Vec3(0, 0, -1.2));
        });
        hero.finish(40, () -> {
            hero.ok(hurt(hero.p) == 0, "The shot never came through");
            hero.ok(hurt(foe) > 0, "Leaning on it hurts: " + hurt(foe));
        });
    }

    /** A tree is a post, then a trunk, then a crown; picked ripe, its whole crop comes down on whoever is beneath. */
    @GameTest(template = "rewind_empty", batch = "overgrowth.tree", timeoutTicks = 100)
    public static void aTreesCropComesDownOnWhoeverIsBeneath(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(1.5, 5, true);
        hero.check(() -> { hero.look(hero.at(5, 2, 6)); tap(hero, TREE); });
        hero.after(12, () -> {
            Plant tree = only(hero, Kind.TREE);
            hero.ok(crown(0, 1) < crown(GROWN, 1) && crown(GROWN, 1) < crown(RIPE, 1), "The crown spreads");
            old(tree, RIPE);
        });
        hero.after(14, () -> { foe.setHealth(foe.getMaxHealth()); tap(hero, SPRING); });
        hero.finish(40, () -> {
            hero.ok(hurt(foe) >= CROP * .9, "The crop lands: " + hurt(foe));
            hero.ok(Garden.of(hero.p).stream().noneMatch(g -> g.kind == Kind.TREE), "and the tree is over");
        });
    }

    /** Sneaking, a hollow trunk closes round you, and nothing gets in. */
    @GameTest(template = "rewind_empty", batch = "overgrowth.hollow", timeoutTicks = 200)
    public static void nothingGetsIntoAHollowTrunk(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(0, 2, true);
        hero.check(() -> { hero.p.setShiftKeyDown(true); hero.look(hero.p.position().add(0, 6, .2)); tap(hero, TREE); hero.p.setShiftKeyDown(false); });
        hero.after(14, () -> {
            hero.ok(Garden.of(hero.p).stream().anyMatch(g -> g.kind == Kind.HOLLOW), "It closes round them");
            hero.p.hurt(h.getLevel().damageSources().mobAttack(foe), 6);
            hero.ok(hurt(hero.p) == 0, "Nothing gets in: " + hurt(hero.p));
        });
        hero.finish(130, () -> hero.ok(Garden.of(hero.p).stream().noneMatch(g -> g.kind == Kind.HOLLOW), "Five seconds, and it opens"));
    }

    // ---- Gone wild

    /** Three ripe picks with every ring on, then Burr and Tendril together: everything comes up ripe, and Spring picks its planter. */
    @GameTest(template = "rewind_empty", batch = "overgrowth.wild", timeoutTicks = 200)
    public static void wildEverythingComesUpRipeAndThenYouPickYourself(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(0, 2.5, true);
        hero.check(() -> {
            for (int i = 0; i < BUDS; i++) {
                hero.ok(!BARK.ready(hero.p), "Not before the third");
                BARK.fill(hero.p);
                Plant g = Garden.plant(new Burr(hero.p, hero.at(2 + i, 2, 7), new Vec3(0, 1, 0)));
                old(g, RIPE); Garden.pick(g, Plant.Aim.of(hero.p), 1);
            }
            hero.ok(BARK.ready(hero.p), "Three buds are open");
            hero.look(Casts.centre(foe));
            hero.ready();
            hero.press(BURR); hero.press(TENDRIL);
            hero.ok(BARK.surging(hero.p), "Both keys: wild");
            hero.release(BURR); hero.release(TENDRIL);
            Plant g = Garden.plant(new Burr(hero.p, hero.at(8, 2, 8), new Vec3(0, 1, 0)));
            hero.ok(g.ripe(), "What is planted now comes up ripe");
        });
        hero.after(80, () -> { foe.setHealth(foe.getMaxHealth()); hero.p.setPos(foe.position().add(0, 0, -1.5)); tap(hero, SPRING); });
        hero.finish(90, () -> {
            hero.ok(!BARK.surging(hero.p) && !Wild.wooden(hero.p), "Picked in time, no wood closes");
            hero.ok(hurt(foe) > 8, "Half its time is half its strike: " + hurt(foe));
        });
    }

    /** Left too long the wood closes: no moving and no acting for six seconds, half of every blow, and bare arms after. */
    @GameTest(template = "rewind_empty", batch = "overgrowth.wood", timeoutTicks = 360)
    public static void leftTooLongYouAreATree(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(0, 3, true);
        hero.check(() -> { hero.ok(BARK.surge(hero.p, true), "Fixture: wild"); });
        hero.after(WILD - 6, () -> hero.ok(!Wild.wooden(hero.p), "Eight seconds are yours"));
        hero.after(WILD + 8, () -> {
            hero.ok(Wild.wooden(hero.p) && !BARK.surging(hero.p), "Then the wood closes");
            hero.ready();
            hero.look(Casts.centre(foe));
            hero.ok(hero.press(BURR) != AbilityUseResult.SUCCESS, "Nothing can be planted");
            hero.release(BURR);
            hero.p.invulnerableTime = 0;
            hero.p.hurt(h.getLevel().damageSources().mobAttack(foe), 8);
            hero.ok(near(hurt(hero.p), 4, 1), "The wood takes half: " + hurt(hero.p));
            hero.ok(BARK.of(hero.p) < .2, "Bare arms: " + BARK.of(hero.p));
        });
        hero.finish(WILD + WOODEN + 16, () -> hero.ok(!Wild.wooden(hero.p), "The trunk splits"));
    }

    // ---- Willow style

    /** Two canes, then a root that throws them up with a burr on; a sway leaves a burr where the hand brushed. */
    @GameTest(template = "rewind_empty", batch = "overgrowth.style", timeoutTicks = 120)
    public static void willowStyleWhipsAndSways(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(0, 2.4, false);
        foe.goalSelector.removeAllGoals(g -> true);
        hero.check(() -> hero.look(Casts.centre(foe)));
        for (int i = 0; i < 3; i++) hero.after(2 + i * 12, () -> { foe.setPos(hero.p.position().add(0, 0, 2.4)); foe.setDeltaMovement(Vec3.ZERO); hero.look(Casts.centre(foe)); hero.p.resetAttackStrengthTicker(); WillowStyle.STYLE.strike(hero.p); });
        hero.after(34, () -> hero.ok(hurt(foe) > 2 && Burr.on(hero.p, foe) != null, "Three strikes, and a burr on them: " + hurt(foe)));
        hero.after(50, () -> { Garden.forget(hero.p); WillowStyle.STYLE.dodge(hero.p, FightingStyles.Dodge.LEFT); });
        hero.finish(60, () -> hero.ok(Garden.of(hero.p).stream().anyMatch(g -> g instanceof Burr b && b.brushed), "A burr is growing where the hand brushed the ground"));
    }

    // ---- What skills add

    /** Quills throw back whoever is close, for two rings. */
    @GameTest(template = "rewind_empty", batch = "overgrowth.quills", timeoutTicks = 60)
    public static void quillsCostTwoRings(GameTestHelper h) {
        NewHero hero = hero(h, 6, "quills");
        Pillager foe = hero.foe(0, 2, false);
        hero.check(() -> tap(hero, "overgrowth_quills"));
        hero.finish(12, () -> {
            hero.ok(hurt(foe) >= 5 && foe.position().distanceTo(hero.p.position()) > 2.3, "Pricked and thrown back: " + hurt(foe));
            hero.ok(near(BARK.of(hero.p), 2, .2), "Two rings: " + BARK.of(hero.p));
        });
    }

    /** Poppies put them to sleep, and the blow that wakes one lands twice as hard. */
    @GameTest(template = "rewind_empty", batch = "overgrowth.poppies", timeoutTicks = 200)
    public static void poppiesPutThemToSleep(GameTestHelper h) {
        NewHero hero = hero(h, 6, "poppies");
        Pillager foe = hero.foe(0, 6, false);
        foe.goalSelector.removeAllGoals(g -> true);
        hero.check(() -> { hero.look(foe.position()); tap(hero, "overgrowth_poppies"); });
        boolean[] slept = new boolean[1];
        for (int i = 20; i < 100; i += 2) hero.after(i, () -> {
            if (slept[0] || !Captives.is(foe, Captives.How.BLIND) && !Captives.is(foe, Captives.How.ROOTED) && !Captives.is(foe, Captives.How.HELD)) return;
            slept[0] = true;
            foe.setHealth(foe.getMaxHealth()); foe.invulnerableTime = 0;
            foe.hurt(h.getLevel().damageSources().playerAttack(hero.p), 5);
            hero.ok(hurt(foe) >= 9, "Twice as hard: " + hurt(foe));
        });
        hero.finish(110, () -> hero.ok(slept[0], "They fell asleep"));
    }

    /** A seed in a friend's pocket opens when they are nearly down. */
    @GameTest(template = "rewind_empty", batch = "overgrowth.seed", timeoutTicks = 80)
    public static void aPocketSeedOpensWhenTheyAreNearlyDown(GameTestHelper h) {
        NewHero hero = hero(h, 6, "pocket_seed"), friend = new NewHero(h, NewPowers.SUNBORN, 5, true);
        friend.p.setPos(hero.at(5, 2, 6));
        hero.ally(friend);
        Pillager foe = hero.foe(3, 6, true);
        hero.check(() -> { hero.look(Casts.centre(friend.p)); tap(hero, "overgrowth_pocket_seed"); });
        hero.after(4, () -> { friend.p.setHealth(9); friend.p.hurt(h.getLevel().damageSources().mobAttack(foe), 3); });
        hero.after(12, () -> {
            float then = friend.p.getHealth();
            friend.p.invulnerableTime = 0;
            friend.p.hurt(h.getLevel().damageSources().mobAttack(foe), 3);
            hero.ok(friend.p.getHealth() >= then, "Bark has closed over them: " + friend.p.getHealth());
        });
        hero.finish(20, friend::clean);
    }

    /** Four Seasons: they are thrown up, hung, cut and dropped, all inside one ring; whoever is outside isn't touched. */
    @GameTest(template = "rewind_empty", batch = "overgrowth.year", timeoutTicks = 200)
    public static void aWholeYearGoesByInsideTheRing(GameTestHelper h) {
        NewHero hero = hero(h, 10, "four_seasons");
        Pillager foe = hero.foe(0, 5, false);
        foe.goalSelector.removeAllGoals(g -> true);
        hero.check(() -> { hero.look(foe.position()); tap(hero, "overgrowth_four_seasons"); });
        hero.after(YEAR_PLAN - 3, () -> hero.ok(hurt(foe) == 0, "Shown first"));
        hero.after(SUMMER_AT + 12, () -> hero.ok(Captives.is(foe, Captives.How.HUNG), "Hung in summer"));
        hero.finish(YEAR + 12, () -> {
            hero.ok(hurt(foe) >= 14, "The year is over: " + hurt(foe));
            hero.ok(!Captives.is(foe, Captives.How.HUNG), "and they are let go");
        });
    }

    /** From up in the crown of a tree of theirs, well over the ground: the year still goes by down there. */
    @GameTest(template = "rewind_empty", batch = "overgrowth.year_from_a_tree", timeoutTicks = 160, skyAccess = true)
    public static void aYearCanBeSetGoingFromUpATree(GameTestHelper h) {
        NewHero hero = hero(h, 10, "four_seasons");
        Pillager foe = hero.foe(0, 5, false);
        foe.goalSelector.removeAllGoals(g -> true);
        hero.check(() -> {
            hero.p.setPos(hero.p.position().add(0, 6, 0));
            hero.p.setOnGround(true);
            hero.look(foe.position());
            tap(hero, "overgrowth_four_seasons");
        });
        hero.finish(SPRING_AT + 4, () -> hero.ok(hurt(foe) > 0, "Spring reaches them: " + hurt(foe)));
    }

    // ---- What other powers do to it

    /** A Sunspot's light brings all of it into blossom; Aurora's Lodes plant whoever they cut. */
    @GameTest(template = "rewind_empty", batch = "overgrowth.light", timeoutTicks = 80)
    public static void lightRipensItAndIronPlantsIt(GameTestHelper h) {
        NewHero hero = hero(h, 10, true), sun = new NewHero(h, NewPowers.SUNBORN, 10, true), aurora = new NewHero(h, NewPowers.AURORA, 10, true);
        sun.p.setPos(hero.at(3, 2, 2)); aurora.p.setPos(hero.at(7, 2, 2));
        hero.ally(sun);
        var team = h.getLevel().getScoreboard().getPlayersTeam(hero.p.getScoreboardName());
        h.getLevel().getScoreboard().addPlayerToTeam(aurora.p.getScoreboardName(), team);
        Pillager foe = hero.foe(0, 6, true);
        hero.check(() -> {
            Plant near = Garden.plant(new Burr(hero.p, hero.at(5, 2, 7), new Vec3(0, 1, 0))), far = Garden.plant(new Burr(hero.p, hero.at(5, 2, 2), new Vec3(0, 1, 0)));
            // Before the ripe one can jump onto them by itself.
            OvergrowthService.cut(aurora.p, foe);
            hero.bothTold(aurora, "flying_seeds");
            OvergrowthService.sunlit(sun.p, near.root, 2.5);
            hero.ok(near.ripe() && !far.ripe(), "Ripe at once, where the light falls");
            hero.bothTold(sun, "full_sun");
        });
        hero.finish(20, () -> { try { hero.ok(Garden.of(hero.p).stream().anyMatch(g -> g instanceof Burr b && b.on == foe), "A Lode's cut leaves a burr"); } finally { sun.clean(); aurora.clean(); } });
    }

    /** A vine through one seam comes out of the other, and takes hold there too. */
    @GameTest(template = "rewind_empty", batch = "overgrowth.seam", timeoutTicks = 100)
    public static void aVineGrowsThroughASeam(GameTestHelper h) {
        NewHero hero = hero(h, 10, true), walker = new NewHero(h, NewPowers.WORLDWALKING, 10, true);
        walker.p.setPos(hero.at(2, 2, 2));
        hero.ally(walker);
        com.jayptucker.heroesevolved.worldwalking.Shards.SHARDS.fill(walker.p);
        Pillager foe = hero.foe(0, 7, true), other = hero.foe(4, 7, true);
        hero.check(() -> {
            Seams.open(walker.p, hero.at(5, 3.2, 5), new Vec3(0, 1, 0), 2.4, 1, false, 0, 200);
            Seams.open(walker.p, hero.at(9, 3.2, 6), new Vec3(0, 1, 0), 2.4, 1, false, 0, 200);
        });
        hero.after(12, () -> at(hero, foe, TENDRIL));
        hero.finish(50, () -> { try {
            hero.ok(Tendril.held(hero.p, foe) != null, "The one it was thrown at");
            hero.ok(Tendril.held(hero.p, other) != null, "and the one at the other seam");
            hero.bothTold(walker, "through_the_cracks");
        } finally { walker.clean(); } });
    }

    // ---- Found, not bought

    /** A ripe plant that burns throws four burrs at the nearest foes, already grown. */
    @GameTest(template = "rewind_empty", batch = "overgrowth.fire", timeoutTicks = 140)
    public static void someSeedsOnlyOpenInAFire(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(2, 6, true);
        hero.check(() -> {
            Plant g = Garden.plant(new Burr(hero.p, hero.at(5, 2, 4), new Vec3(0, 1, 0)));
            old(g, RIPE); g.kindle();
            hero.ok(g.is(ALIGHT), "It is alight");
        });
        hero.finish(100, () -> {
            hero.ok(Burr.on(hero.p, foe) != null && Burr.on(hero.p, foe).stage() >= 1, "Grown, and on them");
            hero.ok(Techniques.found(hero.p, NewPowers.OVERGROWTH, "born_of_fire"), "A technique found");
        });
    }

    // ---- How it ends

    /** Nothing is left of a garden once its planter dies, loses the power or goes too far. */
    @GameTest(template = "rewind_empty", batch = "overgrowth.end", timeoutTicks = 80)
    public static void aGardenWithersWithoutItsPlanter(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(0, 5, true);
        hero.check(() -> { old(Garden.plant(new Burr(hero.p, foe, Vec3.ZERO)), RIPE); Garden.plant(Hedge.line(hero.p, hero.at(5, 2, 4), new Vec3(0, 0, 1), 5)); });
        hero.after(5, () -> { hero.ok(Garden.of(hero.p).size() == 2, "Two growing"); hero.p.setPos(hero.p.position().add(LEFT + 20, 0, 0)); });
        hero.after(32, () -> { hero.ok(Garden.of(hero.p).isEmpty(), "Left behind, they wither: " + Garden.of(hero.p).size()); hero.p.setPos(hero.at(5, 2, 2)); Garden.plant(new Burr(hero.p, foe, Vec3.ZERO)); });
        hero.finish(36, () -> { OvergrowthService.forget(hero.p); hero.ok(Garden.of(hero.p).isEmpty() && Burr.on(hero.p, foe) == null, "Forgotten, they are gone"); });
    }

    /** A Runner over a drop, picked at Level 20, is a bridge of real wood; picked again, every block is given back. */
    @GameTest(template = "rewind_empty", batch = "overgrowth.bridge", timeoutTicks = 200)
    public static void aBridgeStandsUntilItIsPicked(GameTestHelper h) {
        NewHero hero = hero(h, 20);
        BlockPos middle = BlockPos.containing(hero.at(5, 5, 6)).below();
        hero.check(() -> {
            Runner.Stem stem = new Runner.Stem(hero.p, hero.at(5, 5, 3));
            stem.path = new java.util.ArrayList<>(fine(List.of(hero.at(5, 5, 3), hero.at(5, 5, 9)), .5));
            LivingBridge.grow(hero.p, stem);
        });
        hero.after(60, () -> {
            hero.ok(h.getLevel().getBlockState(middle).is(Blocks.OAK_WOOD), "It has put down wood: " + h.getLevel().getBlockState(middle));
            hero.p.setPos(hero.at(5, 2, 2));
            hero.look(Vec3.atCenterOf(middle));
            hero.ok(LivingBridge.pickLooked(hero.p), "Looked at, it can be picked");
        });
        hero.finish(130, () -> hero.ok(h.getLevel().getBlockState(middle).isAir(), "Every block given back: " + h.getLevel().getBlockState(middle)));
    }
}
