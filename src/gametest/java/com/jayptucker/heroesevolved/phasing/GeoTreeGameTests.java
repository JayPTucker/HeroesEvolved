package com.jayptucker.heroesevolved.phasing;

import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.progression.EvolutionTrials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.jayptucker.heroesevolved.newpower.NewHero.hurt;
import static com.jayptucker.heroesevolved.phasing.GeoFixtures.*;

/** Geokinesis's tree, what nobody tells them, and the two signatures. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class GeoTreeGameTests {
    /** A blow on the bender, through the tree's own hooks: this server's difficulty scales a mob's blow on a player to nothing. */
    private static LivingIncomingDamageEvent swing(NewHero hero, net.minecraft.world.entity.LivingEntity by, float amount) {
        var event = new LivingIncomingDamageEvent(hero.p, new DamageContainer(hero.p.damageSources().mobAttack(by), amount));
        DensitySkills.heard(event);
        if (!event.isCanceled()) DensitySkills.damage(event);
        return event;
    }

    // ---- Boulder

    @GameTest(template = "rewind_empty", batch = "geo.tree.stacked", timeoutTicks = 80)
    public static void stackedStonesThrowsThreeAndTheHoleGoesDown(GameTestHelper h) {
        NewHero hero = hero(h, 12, GeoNodes.STACKED);
        Pillager foe = hero.foe(0, 7, true);
        hero.check(() -> { hero.look(middle(foe)); tap(hero, ROCK); });
        hero.after(14, () -> { hero.press(ROCK); hero.release(ROCK); });
        hero.after(26, () -> { hero.press(ROCK); hero.release(ROCK); });
        hero.finish(44, () -> {
            near(hero, hurt(foe), blow(GeoGeometry.DISC, 12) * 3, "Three thin ones");
            hero.ok(Pits.open(hero.p).getFirst().depth == 3, "And the hole is three deep: " + Pits.open(hero.p).getFirst().depth);
        });
    }

    @GameTest(template = "rewind_empty", batch = "geo.tree.gauntlet", timeoutTicks = 80)
    public static void theGauntletDragsThemOverAnOpenHole(GameTestHelper h) {
        NewHero hero = hero(h, 12, GeoNodes.GAUNTLET);
        Pillager foe = hero.foe(0, 8, true);
        hero.check(() -> pit(hero.p, 1, 0, 5, 1, 5, -1, 5));
        hero.after(3, () -> { hero.look(middle(foe)); tap(hero, GeoNodes.GAUNTLET); });
        hero.finish(24, () -> hero.ok(hurt(foe) > 0 && DensityService.embedded(foe), "And in they go"));
    }

    @GameTest(template = "rewind_empty", batch = "geo.tree.homesick", timeoutTicks = 80)
    public static void aHomesickStoneGoesBackAndShutsItsHole(GameTestHelper h) {
        NewHero hero = hero(h, 12, GeoNodes.HOMESICK);
        Pillager foe = hero.foe(0, 8, true);
        hero.check(() -> { hero.look(middle(foe)); tap(hero, ROCK); });
        hero.after(12, () -> hero.ok(Pits.of(hero.p).size() == 1, "Its hole is open"));
        hero.finish(50, () -> hero.ok(hurt(foe) > 0 && Pits.open(hero.p).isEmpty(), "Home, and shut"));
    }

    @GameTest(template = "rewind_empty", batch = "geo.tree.avalanche", timeoutTicks = 100)
    public static void fiveBouldersLeaveOneTrench(GameTestHelper h) {
        NewHero hero = hero(h, 12, GeoNodes.AVALANCHE);
        Pillager foe = hero.foe(0, 7, true);
        hero.check(() -> { hero.look(middle(foe)); tap(hero, GeoNodes.AVALANCHE); });
        hero.finish(60, () -> {
            hero.ok(hurt(foe) > 0, "They hit");
            hero.ok(Pits.open(hero.p).size() == 1 && Pits.open(hero.p).getFirst().cells.size() >= 14, "One hole of five: " + Pits.open(hero.p).stream().map(k -> k.cells.size()).toList());
        });
    }

    @GameTest(template = "rewind_empty", batch = "geo.tree.swallow", timeoutTicks = 80)
    public static void whatIsSwallowedComesOutOfAHole(GameTestHelper h) {
        NewHero hero = hero(h, 14, GeoNodes.SWALLOW);
        Pillager foe = hero.foe(0, 8, true);
        hero.check(() -> { pit(hero.p, 1, 2, 5); tap(hero, GeoNodes.SWALLOW); });
        hero.after(6, () -> hero.arrow(foe, new Vec3(0, 1.2, 4), new Vec3(0, 0, -.8)));
        hero.after(16, () -> {
            hero.ok(h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.projectile.Arrow.class, hero.p.getBoundingBox().inflate(8)).isEmpty(), "The ground has it");
            hero.look(Pits.open(hero.p).getFirst().middle());
            hero.press(GeoNodes.SWALLOW); hero.release(GeoNodes.SWALLOW);
        });
        hero.finish(40, () -> hero.ok(hurt(foe) > 0, "And then they have"));
    }

    @GameTest(template = "rewind_empty", batch = "geo.tree.metal")
    public static void metalbendersStandOnMetal(GameTestHelper h) {
        NewHero hero = hero(h, 18), toph = new NewHero(h, ModAbilities.PHASING_ID, 18, GeoNodes.METAL);
        ground(h, Blocks.IRON_BLOCK);
        boolean plain = DensityService.footing(hero.p) == null, metal = DensityService.footing(toph.p) != null;
        toph.clean();
        hero.check(() -> hero.ok(plain && metal, "Iron is earth to them, and to nobody else"));
        hero.clean(); h.succeed();
    }

    // ---- Mountain

    @GameTest(template = "rewind_empty", batch = "geo.tree.skin")
    public static void stoneSkinTakesTheWeightAndGivesItBack(GameTestHelper h) {
        NewHero hero = hero(h, 12, GeoNodes.SKIN);
        Pillager foe = hero.foe(1, 2, true);
        hero.check(() -> {
            tap(hero, GeoNodes.SKIN);
            hero.ok(DensityService.braced(hero.p), "The plates hold them");
            swing(hero, foe, 6);
            hero.ok(DensitySkills.hardened(hero.p) > 0, "The blow is in the plates: " + DensitySkills.hardened(hero.p));
            hero.press(GeoNodes.SKIN);
            hero.ok(hurt(foe) > 0, "And out again");
        });
        hero.clean(); h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "geo.tree.aftershock", timeoutTicks = 60)
    public static void anAftershockKnocksDownWhoeverIsBeside(GameTestHelper h) {
        NewHero hero = hero(h, 12, GeoNodes.AFTERSHOCK);
        Pillager in = hero.foe(0, 6, true), beside = hero.foe(2, 6, true);
        hero.check(() -> pit(hero.p, 1, 0, 6));
        hero.after(4, () -> tap(hero, STAMP));
        hero.finish(20, () -> hero.ok(hurt(in) > 0 && hurt(beside) > 0, "Both: " + hurt(beside)));
    }

    @GameTest(template = "rewind_empty", batch = "geo.tree.entombed", timeoutTicks = 120)
    public static void entombedTheyStayUnderAndComeUpLikeACork(GameTestHelper h) {
        NewHero hero = hero(h, 12, GeoNodes.ENTOMBED);
        Pillager foe = hero.foe(0, 6, true);
        double floor = foe.getY();
        hero.check(() -> pit(hero.p, 1, 0, 6));
        hero.after(4, () -> tap(hero, STAMP));
        hero.after(26, () -> hero.ok(DensityService.buried(foe), "Right under"));
        hero.finish(20 + GeoNodes.UNDER + 14, () -> hero.ok(!DensityService.embedded(foe) && foe.getY() >= floor - .01, "And up again: " + (foe.getY() - floor)));
    }

    @GameTest(template = "rewind_empty", batch = "geo.tree.chain", timeoutTicks = 60)
    public static void aChainGangSharesWhatHitsOne(GameTestHelper h) {
        NewHero hero = hero(h, 14, GeoNodes.CHAIN);
        Pillager one = hero.foe(0, 5, true), two = hero.foe(2, 6, true), three = hero.foe(-2, 6, true);
        hero.check(() -> { hero.look(middle(one)); tap(hero, SHACKLE); });
        hero.finish(14, () -> {
            hero.ok(DensityService.embedded(one) && DensityService.embedded(two) && DensityService.embedded(three), "All three are held");
            float before = hurt(two);
            one.invulnerableTime = 0; two.invulnerableTime = 0;
            StyleHits.hurt(hero.p, one, 9);
            hero.ok(hurt(two) > before, "What hits one hurts the others");
        });
    }

    @GameTest(template = "rewind_empty", batch = "geo.tree.foxhole", timeoutTicks = 120)
    public static void aFoxholeHidesAFriendAndMendsThem(GameTestHelper h) {
        NewHero hero = hero(h, 14, GeoNodes.FOXHOLE);
        var wolf = friend(hero, 0, 4);
        wolf.setHealth(2);
        hero.check(() -> { hero.look(middle(wolf)); tap(hero, GeoNodes.FOXHOLE); });
        hero.after(6, () -> {
            wolf.hurt(h.getLevel().damageSources().generic(), 3);
            hero.ok(DensityService.embedded(wolf) && wolf.getHealth() == 2, "Nothing can touch them: " + wolf.getHealth());
        });
        hero.finish(GeoNodes.HIDES + 8, () -> near(hero, wolf.getHealth(), 2 + GeoNodes.MENDS, "Up again, mended"));
    }

    @GameTest(template = "rewind_empty", batch = "geo.tree.listen", timeoutTicks = 100)
    public static void waitAndListenHearsTheBlowAndAnswersIt(GameTestHelper h) {
        NewHero hero = hero(h, 18, GeoNodes.LISTEN);
        Pillager foe = hero.foe(0, 4, true);
        hero.after(DensitySkills.LISTEN_STILL + 5, () -> {
            hero.ok(DensitySkills.listening(hero.p), "Standing still, they listen");
            hero.ok(swing(hero, foe, 6).isCanceled(), "The blow never lands");
        });
        hero.finish(DensitySkills.LISTEN_STILL + 14, () -> hero.ok(hurt(foe) > 0, "And a pillar answers it"));
    }

    // ---- Fault

    @GameTest(template = "rewind_empty", batch = "geo.tree.loose", timeoutTicks = 60)
    public static void theEdgeGoesUnderWhoeverStandsByIt(GameTestHelper h) {
        NewHero hero = hero(h, 12, GeoNodes.LOOSE_EDGES);
        Pillager foe = hero.foe(1, 5, true);
        hero.check(() -> pit(hero.p, 1, 0, 5));
        hero.after(10, () -> hero.ok(!DensityService.embedded(foe), "Not at once"));
        hero.finish(28, () -> hero.ok(DensityService.embedded(foe), "After a second, in"));
    }

    @GameTest(template = "rewind_empty", batch = "geo.tree.fault", timeoutTicks = 80)
    public static void aFaultTurnsTowardTheirHolesAndJoinsThem(GameTestHelper h) {
        NewHero hero = hero(h, 12, GeoNodes.FAULT);
        Pillager foe = hero.foe(0, 3.4, true);
        hero.check(() -> pit(hero.p, 1, 1, 7));
        hero.after(3, () -> { hero.look(hero.p.position().add(0, 1.6, 8)); tap(hero, GeoNodes.FAULT); });
        hero.finish(30, () -> {
            hero.ok(hurt(foe) > 0, "Whoever is on it is thrown");
            hero.ok(Pits.open(hero.p).size() == 1 && Pits.open(hero.p).getFirst().cells.contains(under(hero.p, 1, 7)), "One trench: " + Pits.open(hero.p).stream().map(k -> k.cells.size()).toList());
        });
    }

    @GameTest(template = "rewind_empty", batch = "geo.tree.wrong", timeoutTicks = 60)
    public static void intoOneHoleAndUpOutOfAnother(GameTestHelper h) {
        NewHero hero = hero(h, 14, GeoNodes.WRONG_HOLE);
        Pillager foe = hero.foe(-2, 5, true);
        hero.check(() -> { pit(hero.p, 1, 3, 6); hero.look(hero.p.position().add(3, 0, 6)); });
        hero.after(3, () -> pit(hero.p, 1, -2, 5));
        hero.finish(16, () -> hero.ok(foe.getX() > hero.p.getX() + 1.5 && hurt(foe) > 0, "Out of the one they looked at: " + (foe.getX() - hero.p.getX())));
    }

    @GameTest(template = "rewind_empty", batch = "geo.tree.fangs", timeoutTicks = 100)
    public static void fangsComeOutOfTheNearestHole(GameTestHelper h) {
        NewHero hero = hero(h, 12, GeoNodes.FANG);
        Pillager foe = hero.foe(3, 8, true);
        hero.check(() -> pit(hero.p, 1, 3, 5));
        hero.after(3, () -> { hero.look(middle(foe)); tap(hero, GeoNodes.FANG); });
        // Three blocks from the hole, eight from them: a fang from their feet would still be on the way.
        hero.finish(3 + (int) Math.ceil(3 / EarthGeometry.FANG_SPEED) + 6, () -> hero.ok(hurt(foe) > 0, "It is there already"));
    }

    @GameTest(template = "rewind_empty", batch = "geo.tree.quake", timeoutTicks = 200)
    public static void anEarthquakeWidensEveryHoleAndThenTheyAllShut(GameTestHelper h) {
        NewHero hero = hero(h, 18, GeoNodes.EARTHQUAKE);
        Pillager foe = hero.foe(0, 5, true);
        hero.check(() -> pit(hero.p, 1, 0, 6));
        hero.after(3, () -> tap(hero, GeoNodes.EARTHQUAKE));
        hero.after(10, () -> hero.ok(Pits.open(hero.p).getFirst().cells.size() > 3, "A block wider"));
        hero.finish(3 + GeoNodes.SHAKES + GeoGeometry.WARN + 6, () -> hero.ok(hurt(foe) > GeoGeometry.shut(18) && Pits.open(hero.p).isEmpty(), "And shut: " + hurt(foe)));
    }

    // ---- The signatures

    @GameTest(template = "rewind_empty", batch = "geo.sign.armor", timeoutTicks = 240)
    public static void theMountainLeavesAMoatAndTheBlastKnocksThemIn(GameTestHelper h) {
        NewHero hero = hero(h, 12, "phasing_mountain_armor");
        hero.p.setPos(hero.at(5, 2, 5));
        hero.check(() -> hero.ok(MountainArmor.activate(hero.p, 3), "Worn"));
        Pillager[] foe = new Pillager[1];
        hero.after(MountainArmor.ASSEMBLE + 20, () -> {
            hero.ok(Pits.open(hero.p).size() == 1 && MountainArmor.wearing(hero.p), "On an island: " + Pits.open(hero.p).size());
            foe[0] = hero.foe(1.2, 0, true);
        });
        hero.after(MountainArmor.HOLD + 4, () -> hero.ok(DensityService.embedded(foe[0]), "The blast knocks them in"));
        hero.finish(MountainArmor.HOLD + MountainArmor.MOAT_SHUTS + 8, () -> hero.ok(hurt(foe[0]) > 8 && Pits.open(hero.p).isEmpty(), "And it shuts: " + hurt(foe[0])));
    }

    @GameTest(template = "rewind_empty", batch = "geo.sign.epicenter", timeoutTicks = 100)
    public static void epicenterLeavesAStarThatIsOneHole(GameTestHelper h) {
        NewHero hero = hero(h, 12, "phasing_epicenter");
        hero.p.setPos(hero.at(5, 2, 5));
        hero.check(() -> hero.ok(Epicenter.activate(hero.p, 3), "Both fists"));
        hero.finish(Epicenter.DROP + 5, () -> hero.ok(Pits.open(hero.p).size() == 1 && Pits.open(hero.p).getFirst().cells.size() >= 16, "One hole, a star: "
                + Pits.open(hero.p).stream().map(k -> k.cells.size()).toList()));
    }

    // ---- What nobody tells them

    @GameTest(template = "rewind_empty", batch = "geo.hidden.capsule", timeoutTicks = 80)
    public static void whatIsBuriedWithCareIsThereWhenItIsDugUp(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        BlockPos at = under(hero.p, 0, 4);
        hero.check(() -> pit(hero.p, 1, 0, 4));
        hero.after(3, () -> {
            ItemEntity item = new ItemEntity(h.getLevel(), at.getX() + .5, at.getY() + .1, at.getZ() + .5, new ItemStack(Items.DIAMOND), 0, 0, 0);
            item.setNeverPickUp();
            hero.add(item);
            Pits.shut(Pits.open(hero.p).getFirst(), Pits.How.GENTLY, 1);
        });
        hero.after(10, () -> { hero.ok(diamonds(h, at) == 0 && Techniques.found(hero.p, ModAbilities.PHASING_ID, "time_capsule"), "In the ground"); pit(hero.p, 1, 0, 4); });
        hero.finish(16, () -> {
            int there = diamonds(h, at);
            h.getLevel().getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(at).inflate(4)).forEach(net.minecraft.world.entity.Entity::discard);
            hero.ok(there == 1, "And there it is again: " + there);
        });
    }
    private static int diamonds(GameTestHelper h, BlockPos at) {
        return h.getLevel().getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(at).inflate(3), e -> e.getItem().is(Items.DIAMOND)).size();
    }

    @GameTest(template = "rewind_empty", batch = "geo.trial", timeoutTicks = 40)
    public static void movingEarthCountsTowardTheTrial(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        int before = EvolutionTrials.progress(hero.p, "phasing");
        hero.check(() -> Earthworks.pillarAt(hero.p, under(hero.p, 2, 6).above(), Direction.UP, 3, Blocks.STONE.defaultBlockState(), 0));
        hero.finish(8, () -> hero.ok(EvolutionTrials.progress(hero.p, "phasing") >= before + 3, "Each block raised counts"));
    }
}
