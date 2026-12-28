package com.jayptucker.heroesevolved.overgrowth;

import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.duplication.DupFixtures;
import com.jayptucker.heroesevolved.entropy.EntropyFixtures;
import com.jayptucker.heroesevolved.entropy.Place;
import com.jayptucker.heroesevolved.entropy.Places;
import com.jayptucker.heroesevolved.heavyweight.HeavyFixture;
import com.jayptucker.heroesevolved.heavyweight.Load;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.Kind;
import com.jayptucker.heroesevolved.redshift.Reactions;
import com.jayptucker.heroesevolved.redshift.RedshiftFixture;
import com.jayptucker.heroesevolved.redshift.Road;
import com.jayptucker.heroesevolved.shade.Shadows;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.jayptucker.heroesevolved.newpower.NewHero.hurt;
import static com.jayptucker.heroesevolved.overgrowth.Bark.BARK;
import static com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.*;

/**
 * What Overgrowth does with the other four: Before You Know It ({@link BeforeYouKnowIt}, Redshift), Growing on Me
 * ({@link GrowingOnMe}, Heavyweight), Pushing Up Daisies ({@link PushingUpDaisies}, Shade) and Come Up Roses
 * ({@link ComeUpRoses}, Entropy), as friends and as foes.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class OvergrowthTogetherGameTests {
    private static final String SPRING = "overgrowth_spring", HEDGE = "overgrowth_hedge", TREE = "overgrowth_tree", STAY = "shade_stay_put", UNDER = "shade_go_under", HOLD = "heavyweight_take_hold", HURL = "heavyweight_hurl",
            STOP = "redshift_dead_stop", PRINT = "entropy_handprint";
    private static final int NOON = 6000;

    private static NewHero hero(GameTestHelper h, boolean real) { NewHero hero = new NewHero(h, NewPowers.OVERGROWTH, 10, real); BARK.fill(hero.p); return hero; }
    private static NewHero shade(GameTestHelper h, boolean real) { NewHero hero = new NewHero(h, NewPowers.SHADE, 20, real); com.jayptucker.heroesevolved.shade.ShadeFixture.rested(hero); return hero; }
    private static void tap(NewHero hero, String move) { hero.ready(); AbilityUseResult did = hero.press(move); hero.ok(did == AbilityUseResult.SUCCESS, move + " casts: " + did + ", told " + hero.told); hero.release(move); }
    private static Plant only(NewHero hero, Kind kind) {
        var all = Garden.of(hero.p).stream().filter(g -> g.kind == kind).toList();
        hero.ok(all.size() == 1, "One " + kind + ": " + all.size());
        return all.getFirst();
    }
    private static void old(Plant g, double growth) { while (g.stage() < stage(growth)) g.feed(); g.growth = growth; }
    private static void noon(GameTestHelper h) { com.jayptucker.heroesevolved.shade.ShadeFixture.hour(h, NOON); }

    // ---- Before You Know It

    /** Run by, a young plant's light is late: foes see it as sown while it grows, friends see it as it is, and foes see it when the runner's light comes home. */
    @GameTest(template = "rewind_empty", batch = "together.knew", timeoutTicks = 200)
    public static void whatARunnerPassesGrowsBeforeAnybodySeesIt(GameTestHelper h) {
        NewHero hero = hero(h, true), runner = new NewHero(h, NewPowers.REDSHIFT, 10), foe = new NewHero(h, NewPowers.SHADE, 5, true);
        foe.p.setPos(foe.at(10, 2, 10));
        runner.p.setPos(foe.at(8, 2, 1));
        hero.check(() -> { hero.pvp(); hero.ally(runner); hero.look(hero.at(6, 2, 6)); tap(hero, HEDGE); });
        hero.after(20, () -> {
            Plant hedge = only(hero, Kind.HEDGE);
            hero.ok(BeforeYouKnowIt.seen(hedge, foe.p) == -1, "Seen as it is until somebody runs by");
            RedshiftFixture.ran(runner, 10);
            for (Road road : Reactions.roads(h.getLevel())) if (road.runner == runner.p) BeforeYouKnowIt.ran(runner.p, road, hedge.heart());
            old(hedge, RIPE);
            hero.ok(hedge.is(LATE) && BeforeYouKnowIt.seen(hedge, foe.p) == 0, "To a foe it is as it was sown: " + BeforeYouKnowIt.seen(hedge, foe.p));
            hero.ok(BeforeYouKnowIt.seen(hedge, hero.p) == -1, "and to its planter it is as old as it is");
            tap(runner, STOP);
        });
        hero.after(60, () -> hero.ok(!only(hero, Kind.HEDGE).is(LATE) && BeforeYouKnowIt.seen(only(hero, Kind.HEDGE), foe.p) == -1, "The light has come by, and there it is"));
        hero.after(62, () -> { runner.clean(); foe.clean(); });
        hero.finish(64, () -> {});
    }

    /** As foes it is the runner who is behind: a hedge across their own road looks as it did when they went by. */
    @GameTest(template = "rewind_empty", batch = "together.knew_foes", timeoutTicks = 120)
    public static void aRunnerSeesAFoesPlantsAsTheyWere(GameTestHelper h) {
        NewHero hero = hero(h, true), runner = new NewHero(h, NewPowers.REDSHIFT, 10, true);
        runner.p.setPos(hero.at(6, 2, 1));
        hero.check(() -> { hero.pvp(); RedshiftFixture.ran(runner, 10); hero.look(hero.at(6, 2, 9)); tap(hero, HEDGE); });
        hero.after(14, () -> {
            Plant hedge = only(hero, Kind.HEDGE);
            old(hedge, RIPE);
            hero.ok(BeforeYouKnowIt.seen(hedge, runner.p) == 0, "They went by before there was anything there: " + BeforeYouKnowIt.seen(hedge, runner.p));
            tap(runner, STOP);
        });
        hero.after(56, () -> { hero.ok(BeforeYouKnowIt.seen(only(hero, Kind.HEDGE), runner.p) == -1, "until their light is home"); runner.clean(); });
        hero.finish(58, () -> {});
    }

    // ---- Growing on Me

    /** Seeded on what a friend holds up it grows there, and so does its weight; thrown, it takes root where it lands. */
    @GameTest(template = "rewind_empty", batch = "together.growing", timeoutTicks = 260)
    public static void aTreeGrowsInTheHandsAndTakesRootWhereItLands(GameTestHelper h) {
        NewHero hero = hero(h, true), heavy = HeavyFixture.hero(h, 20, true);
        heavy.p.setPos(hero.at(5, 2, 5));
        Pillager foe = hero.foe(0, 9, true);
        Vec3[] root = {null};
        hero.check(() -> {
            hero.ally(heavy);
            HeavyFixture.load(heavy.p, Blocks.STONE.defaultBlockState());
            hero.look(heavy.p.position().add(0, 1.4, 0));
            tap(hero, TREE);
        });
        hero.after(4, () -> {
            Plant tree = only(hero, Kind.TREE);
            hero.ok(tree.is(CARRIED) && Load.lifted(heavy.p) == 2, "One more weight, with leaves: " + Load.lifted(heavy.p));
            old(tree, GROWN);
        });
        hero.after(8, () -> { hero.ok(Load.lifted(heavy.p) == 4, "Grown it is three: " + Load.lifted(heavy.p)); old(only(hero, Kind.TREE), RIPE); });
        hero.after(12, () -> {
            hero.ok(Load.lifted(heavy.p) == 5, "In blossom it is four: " + Load.lifted(heavy.p));
            root[0] = only(hero, Kind.TREE).root;
            hero.ok(root[0].y > heavy.p.getY() + 2, "It stands on what they hold: " + (root[0].y - heavy.p.getY()));
            heavy.look(Casts.centre(foe));
            tap(heavy, HURL);
        });
        hero.after(70, () -> {
            Plant tree = only(hero, Kind.TREE);
            hero.ok(!tree.is(CARRIED) && tree.ripe(), "It has taken root, in blossom still: " + tree.stage());
            hero.ok(tree.root.distanceTo(heavy.p.position()) > 2 && Math.abs(tree.root.y - heavy.p.getY()) < 1, "where it came down: " + tree.root.subtract(heavy.p.position()));
            hero.ok(hurt(foe) >= 10, "on top of somebody: " + hurt(foe));
            heavy.clean();
        });
        hero.finish(74, () -> {});
    }

    /** As foes: torn up, it takes hold of the thief, who puts it down in three seconds or goes down under it. */
    @GameTest(template = "rewind_empty", batch = "together.stolen", timeoutTicks = 260)
    public static void aFoesTreeTakesHoldOfWhoeverStealsIt(GameTestHelper h) {
        NewHero hero = hero(h, true), heavy = HeavyFixture.hero(h, 20, true);
        heavy.p.setPos(hero.at(5, 2, 9.4));
        heavy.p.setYRot(180);
        hero.check(() -> { hero.pvp(); hero.look(hero.at(5, 2, 7)); tap(hero, TREE); });
        hero.after(14, () -> {
            Plant tree = only(hero, Kind.TREE);
            old(tree, GROWN);
            heavy.p.setPos(tree.root.add(0, 0, 2.2));
            heavy.look(tree.root.add(0, 1, 0));
            tap(heavy, HOLD);
        });
        hero.after(34, () -> hero.ok(only(hero, Kind.TREE).is(CARRIED) && Load.lifted(heavy.p) == 3, "Up it comes: " + Load.lifted(heavy.p) + ", told " + heavy.told));
        hero.after(34 + GrowingOnMe.GRIPS + 12, () -> {
            hero.ok(Load.empty(heavy.p), "They can't hold it any longer");
            hero.ok(com.jayptucker.heroesevolved.heavyweight.HeavyFixture.down(heavy), "and are down under it");
        });
        hero.after(34 + GrowingOnMe.GRIPS + 40, () -> { hero.ok(!only(hero, Kind.TREE).is(CARRIED), "It stands in the ground again"); heavy.clean(); });
        hero.finish(34 + GrowingOnMe.GRIPS + 44, () -> {});
    }

    // ---- Pushing Up Daisies

    /** Pulled under in a tree's shade they stay there, under a flower; picked, up they come. */
    @GameTest(template = "rewind_empty", batch = "together.daisies", timeoutTicks = 320)
    public static void whoeverGoesUnderATreeComesUpByTheFlower(GameTestHelper h) { daisies(h, NOON); }
    /** By night no sun lays the tree's shade down, and under its crown is under it all the same. */
    @GameTest(template = "rewind_empty", batch = "together.daisies.night", timeoutTicks = 320)
    public static void andByNightToo(GameTestHelper h) { daisies(h, 18000); }
    private static void daisies(GameTestHelper h, int hour) {
        com.jayptucker.heroesevolved.shade.ShadeFixture.hour(h, hour);
        NewHero hero = hero(h, true), shade = shade(h, false);
        shade.p.setPos(hero.at(3, 2, 2));
        hero.p.setPos(hero.at(8, 2, 2));
        Pillager foe = shade.foe(2, 5, true);
        hero.check(() -> { hero.ally(shade); hero.look(hero.at(6, 2, 8)); tap(hero, TREE); });
        hero.after(14, () -> {
            old(only(hero, Kind.TREE), RIPE);
            com.jayptucker.heroesevolved.shade.ShadeFixture.moved();
            hero.ok(hour != NOON || Shadows.patch(h.getLevel(), foe.position()) != null, "Dark under it at noon");
            shade.look(Casts.centre(foe));
            hero.ok(shade.press(STAY) == AbilityUseResult.SUCCESS, "Held, told " + shade.told);
        });
        float[] was = {0};
        hero.after(94, () -> {
            shade.release(STAY);
            Plant flower = only(hero, Kind.DAISY);
            hero.ok(flower.on == foe && Captives.is(foe, Captives.How.HELD), "They are the tree's now, with Shade's hands empty");
            hero.ok(flower.rate >= 2 * soil(h.getLevel().getBlockState(below(foe.position()))).rate - .01, "and it drinks from them: " + flower.rate);
            old(flower, RIPE);
            was[0] = hurt(foe);
            foe.invulnerableTime = 0;
            // The tree has somewhere to be as well: only the flower is wanted.
            hero.look(flower.heart());
            tap(hero, SPRING);
        });
        double[] high = {0};
        h.onEachTick(() -> high[0] = Math.max(high[0], foe.getDeltaMovement().y));
        hero.after(104, () -> {
            hero.ok(!Captives.is(foe, Captives.How.HELD), "Out by the roots");
            hero.ok(hurt(foe) - was[0] >= 10, "and it hurts: " + (hurt(foe) - was[0]));
            shade.clean();
        });
        hero.finish(108, () -> {});
    }

    /** As foes: a tree's shade is dark enough to go into, and its roots are waiting. */
    @GameTest(template = "rewind_empty", batch = "together.roots", timeoutTicks = 120)
    public static void aFoesTreeHasRootsInItsShade(GameTestHelper h) {
        noon(h);
        NewHero hero = hero(h, true), shade = shade(h, true);
        hero.check(() -> { hero.pvp(); hero.look(hero.at(5, 2, 6)); tap(hero, TREE); });
        hero.after(14, () -> {
            Plant tree = only(hero, Kind.TREE);
            old(tree, RIPE);
            shade.p.setPos(tree.root.add(1.4, 0, .4));
            com.jayptucker.heroesevolved.shade.ShadeFixture.moved();
            shade.look(tree.root.add(2.4, 0, 2));
            tap(shade, UNDER);
        });
        hero.after(34, () -> { hero.ok(Captives.is(shade.p, Captives.How.ROOTED), "Caught by the roots, told " + shade.told); shade.clean(); });
        hero.finish(36, () -> {});
    }

    // ---- Come Up Roses

    /** What Entropy has made old and somebody breaks comes up as roses, and each goes off among whatever else is old; nothing sound feels it. */
    @GameTest(template = "rewind_empty", batch = "together.roses", timeoutTicks = 200)
    public static void whatIsRottenComesUpAsRosesThatBreakTheRest(GameTestHelper h) {
        NewHero hero = hero(h, true), entropy = new NewHero(h, NewPowers.ENTROPY, 10);
        entropy.p.setPos(hero.at(2, 2, 2));
        Pillager first = hero.foe(0, 6, true), second = hero.foe(2.2, 6, true), sound = hero.foe(-1.8, 6, true);
        hero.check(() -> {
            hero.ally(entropy);
            for (Pillager t : new Pillager[]{first, second}) for (Place at : Place.values()) EntropyFixtures.old(entropy, t, at);
            Places.breaks(entropy.p, first, 15, 1);
        });
        hero.after(4, () -> {
            var roses = Garden.of(hero.p).stream().filter(g -> g.kind == Kind.ROSE).toList();
            hero.ok(!roses.isEmpty() && roses.size() <= ComeUpRoses.FROM_ONE && roses.getFirst().ripe(), "Up they come, ripe: " + roses.size());
            hero.ok(Places.ready(second), "The other is still standing there, old");
        });
        hero.after(ComeUpRoses.FUSE + 24, () -> {
            hero.ok(!Places.ready(second) && hurt(second) > 0, "until one goes off beside them: " + hurt(second));
            hero.ok(hurt(sound) == 0, "Whoever is sound never feels it: " + hurt(sound));
        });
        hero.after(150, () -> { hero.ok(Garden.of(hero.p).stream().noneMatch(g -> g.kind == Kind.ROSE), "With nothing old left, that is the end of it"); entropy.clean(); });
        hero.finish(154, () -> {});
    }

    /** As foes: rot takes a plant through ripe on its way to dead. */
    @GameTest(template = "rewind_empty", batch = "together.rot", timeoutTicks = 120)
    public static void rotTakesAPlantThroughRipe(GameTestHelper h) {
        NewHero hero = hero(h, true), entropy = new NewHero(h, NewPowers.ENTROPY, 10, true);
        hero.check(() -> { hero.pvp(); hero.look(hero.at(5, 2, 7)); tap(hero, TREE); com.jayptucker.heroesevolved.entropy.EntropyFixtures.rested(entropy); });
        hero.after(16, () -> {
            Plant tree = only(hero, Kind.TREE);
            entropy.p.setPos(tree.root.add(0, 0, 2));
            entropy.look(tree.root.add(0, .8, 0));
            tap(entropy, PRINT);
        });
        hero.after(26, () -> hero.ok(only(hero, Kind.TREE).is(ROTS) && only(hero, Kind.TREE).ripe(), "Ripe at once, and rotting"));
        hero.after(70, () -> { hero.ok(Garden.of(hero.p).stream().noneMatch(g -> g.kind == Kind.TREE), "and gone, since nobody picked it"); entropy.clean(); });
        hero.finish(72, () -> {});
    }

    // ---- Green Fingers

    /** One of a Duplicator left beside a young tree looks after it; one that only follows them about doesn't. */
    @GameTest(template = "rewind_empty", batch = "together.fingers", timeoutTicks = 120)
    public static void oneLeftStandingLooksAfterThePlants(GameTestHelper h) {
        noon(h);
        NewHero hero = hero(h, true), dup = new NewHero(h, NewPowers.DUPLICATION, 10, true);
        hero.check(() -> { hero.ally(dup); dup.p.setPos(hero.at(10, 2, 10)); hero.look(hero.at(6, 2, 6)); tap(hero, TREE); DupFixtures.out(dup, 1); });
        hero.after(20, () -> {
            hero.ok(only(hero, Kind.TREE).tendedUntil < 0, "Nobody has touched it");
            DupFixtures.posted(dup, only(hero, Kind.TREE).root.add(2, 0, 0));
        });
        hero.after(44, () -> {
            hero.ok(only(hero, Kind.TREE).tendedUntil >= h.getLevel().getGameTime(), "It is looked after");
            hero.ok(DupFixtures.knows(hero, NewPowers.OVERGROWTH, "green_fingers") && DupFixtures.knows(dup, NewPowers.DUPLICATION, "green_fingers"), "and both are told");
            dup.clean();
        });
        hero.finish(46, () -> {});
    }

    // ---- And Worldwalking's borrowed ground

    /** Burnt land comes back green, but earth that is only lent for a while isn't burnt land: greened, it never sank again. */
    @GameTest(template = "rewind_empty", batch = "together.borrowed", timeoutTicks = 120, skyAccess = true)
    public static void borrowedEarthIsNobodysBurntLand(GameTestHelper h) {
        NewHero hero = hero(h, false);
        var level = h.getLevel();
        net.minecraft.core.BlockPos burnt = net.minecraft.core.BlockPos.containing(hero.at(7, 2, 5)), lent = burnt.west(4);
        level.setBlockAndUpdate(burnt, Blocks.DIRT.defaultBlockState());
        hero.check(() -> hero.ok(com.jayptucker.heroesevolved.cryo.TemporaryBlocks.place(level, lent, Blocks.DIRT.defaultBlockState(), 40, null), "A block of borrowed earth"));
        hero.after(2, () -> Regrowth.round(hero.p, Vec3.atCenterOf(burnt.west(2)), 4));
        hero.after(20, () -> {
            hero.ok(level.getBlockState(burnt).is(Blocks.GRASS_BLOCK), "Burnt land is green again: " + level.getBlockState(burnt));
            hero.ok(level.getBlockState(lent).is(Blocks.DIRT) && level.getBlockState(lent.above()).isAir(), "Borrowed earth is only borrowed: " + level.getBlockState(lent));
        });
        hero.finish(50, () -> hero.ok(level.getBlockState(lent).isAir(), "and it is gone: " + level.getBlockState(lent)));
    }
}
