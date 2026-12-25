package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Techniques;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.jayptucker.heroesevolved.newpower.NewHero.hurt;
import static com.jayptucker.heroesevolved.time.SecondsGameTests.*;
import static com.jayptucker.heroesevolved.time.TimeFixtures.*;

/** Space-Time's skills of the rework (the older ones are in {@link SpaceTimeSkillsGameTests}), and its hidden techniques. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class SpaceTimeTreeGameTests {
    private static NewHero friend(GameTestHelper h, NewHero hero, double x, double z) {
        NewHero friend = new NewHero(h, ModAbilities.PYROKINESIS_ID, 5, true);
        friend.p.setPos(hero.p.position().add(x, 0, z));
        hero.ally(friend);
        return friend;
    }
    private static boolean found(NewHero hero, String technique) { return Techniques.found(hero.p, ModAbilities.TIME_MANIPULATION_ID, technique); }

    @GameTest(template = "rewind_empty", batch = "time.tree.thought", timeoutTicks = 200)
    public static void holdThatThoughtPutsAFriendsHurtOffAndHalvesIt(GameTestHelper h) {
        NewHero hero = hero(h, 10, "hold_that_thought");
        NewHero friend = friend(h, hero, 0, 5);
        Pillager foe = hero.foe(3, 5, true);
        hero.check(() -> {
            hero.look(friend.p.position().add(0, 1, 0));
            tap(hero, TimeNodes.id("hold_that_thought"));
            struckBy(friend.p, foe, 6); struckBy(friend.p, foe, 6);
            hero.ok(friend.p.getHealth() == friend.p.getMaxHealth(), "Nothing that hits them happens yet");
        });
        hero.finish(TimeNodes.THOUGHT + 4, () -> {
            float felt = friend.p.getMaxHealth() - friend.p.getHealth();
            friend.clean();
            hero.ok(near(felt, 6, .2), "Then they feel half of it: " + felt);
        });
    }

    @GameTest(template = "rewind_empty", batch = "time.tree.my_place", timeoutTicks = 60)
    public static void takeMyPlaceStandsWhereTheFriendWas(GameTestHelper h) {
        NewHero hero = hero(h, 14, "take_my_place");
        NewHero friend = friend(h, hero, 0, 6);
        Pillager foe = hero.foe(0, 7.5, true);
        Vec3 mine = hero.p.position(), theirs = friend.p.position();
        hero.after(3, () -> { TimeNodes.tick(h.getLevel().getServer()); struckBy(friend.p, foe, 6); });
        hero.finish(4, () -> {
            boolean spared = friend.p.getHealth() == friend.p.getMaxHealth() && friend.p.position().distanceTo(mine) < .3;
            friend.clean();
            hero.ok(spared && hero.p.position().distanceTo(theirs) < .3, "They have changed places before it lands: " + hero.p.position().subtract(theirs));
            hero.ok(hero.p.getHealth() == hero.p.getMaxHealth() && TimeStopService.isStopped(foe), "and whoever threw it is a second short");
        });
    }

    @GameTest(template = "rewind_empty", batch = "time.tree.chairs", timeoutTicks = 60)
    public static void musicalChairsMovesEveryoneRoundByOne(GameTestHelper h) {
        NewHero hero = hero(h, 14, "musical_chairs");
        Pillager one = hero.foe(0, 4, true), two = hero.foe(-3, 0, true);
        Vec3 me = hero.p.position(), a = one.position(), b = two.position();
        hero.check(() -> { at(hero, one); tap(hero, TRADE); });
        hero.finish(4, () -> hero.ok(hero.p.position().distanceTo(a) < .3 && (one.position().distanceTo(b) < .3 && two.position().distanceTo(me) < .3), "Each one on: " + hero.p.position().subtract(me)
                + ", " + one.position().subtract(me) + ", " + two.position().subtract(me)));
    }

    @GameTest(template = "rewind_empty", batch = "time.tree.hops")
    public static void aShortHopCostsHalfAndASnapDragsThemIn(GameTestHelper h) {
        NewHero plain = hero(h, 10), hop = hero(h, 10, "short_hop");
        double[] cost = new double[2];
        for (NewHero hero : new NewHero[] {plain, hop}) hero.check(() -> {
            hero.look(hero.at(5, 2, 7)); hero.ready();
            double had = com.jayptucker.heroesevolved.energy.PlayerEnergyService.getStamina(hero.p);
            hero.ok(hero.press(FOLD) == com.jayptucker.heroesevolved.ability.AbilityUseResult.SUCCESS, "Folds: " + hero.told); hero.release(FOLD);
            cost[hero == plain ? 0 : 1] = had - com.jayptucker.heroesevolved.energy.PlayerEnergyService.getStamina(hero.p);
        });
        plain.clean();
        hop.check(() -> hop.ok(cost[1] > 0 && cost[1] <= cost[0] * .67, "Half the price: " + cost[1] + " of " + cost[0]));
        hop.clean();
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "time.tree.forewarned", timeoutTicks = 60)
    public static void forewarnedTheyLoseASecondAsTheyTryItAgain(GameTestHelper h) {
        NewHero hero = hero(h, 14, "forewarned");
        Pillager foe = hero.foe(0, 3, true);
        hero.after(3, () -> {
            TimeNodes.tick(h.getLevel().getServer());
            struckBy(hero.p, foe, 4);
            hero.p.setHealth(hero.p.getMaxHealth());
            Rewrites.rewound(hero.p, 100);
            struckBy(hero.p, foe, 4);
        });
        hero.finish(4, () -> hero.ok(hero.p.getHealth() == hero.p.getMaxHealth() && TimeStopService.isStopped(foe) && seconds(hero) == 1, "The same blow never lands: " + hero.p.getHealth() + " (" + hero.told + ")"));
    }

    @GameTest(template = "rewind_empty", batch = "time.tree.singularity", timeoutTicks = 160)
    public static void singularityKeepsTheSecondOfWhoeverReachesTheMiddle(GameTestHelper h) {
        NewHero hero = hero(h, 10, "singularity");
        Pillager foe = hero.foe(0, 6, true);
        hero.check(() -> hero.ok(SingularityService.open(hero.p, foe.getBoundingBox().getCenter().add(0, .4, .5), 4), "It opens on them"));
        hero.finish(20, () -> hero.ok(seconds(hero) == 1 && foe.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN), "One second, once: " + seconds(hero)));
    }

    // ---- Hidden techniques

    @GameTest(template = "rewind_empty", batch = "time.tricks.fuse")
    public static void aCreeperForgetsWhatItWasAboutToDo(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Creeper creeper = EntityType.CREEPER.create(h.getLevel());
        creeper.setNoAi(true);
        creeper.moveTo(hero.p.getX(), hero.p.getY(), hero.p.getZ() + 2, 180, 0);
        hero.add(creeper);
        hero.check(() -> {
            ((com.jayptucker.heroesevolved.mixin.CreeperSwellAccess) creeper).heroesEvolved$setSwell(20);
            ((com.jayptucker.heroesevolved.mixin.CreeperSwellAccess) creeper).heroesEvolved$setOldSwell(20);
            hit(hero, creeper, 1);
            hero.ok(creeper.getSwelling(1) == 0 && seconds(hero) == 1 && found(hero, "cut_the_fuse"), "The second it took was the one it was going to go off in: " + creeper.getSwelling(1));
        });
        hero.clean();
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "time.tricks.rush")
    public static void aSecondInAFurnaceIsAMinutesWork(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        BlockPos at = new BlockPos(5, 2, 4);
        h.setBlock(at, Blocks.FURNACE);
        AbstractFurnaceBlockEntity furnace = h.getBlockEntity(at);
        furnace.setItem(0, new ItemStack(Items.RAW_IRON, 8)); furnace.setItem(1, new ItemStack(Items.COAL, 2));
        hero.check(() -> {
            hero.ok(!TimeTricks.rush(hero.p, h.absolutePos(at)), "It costs a second");
            seconds(hero, 1);
            hero.ok(TimeTricks.rush(hero.p, h.absolutePos(at)) && seconds(hero) == 0 && furnace.getItem(2).is(Items.IRON_INGOT) && furnace.getItem(2).getCount() == 6, "Six ingots in one: " + furnace.getItem(2));
            hero.ok(found(hero, "rush_order"), "and it is written down");
        });
        furnace.clearContent(); h.setBlock(at, Blocks.AIR);
        hero.clean();
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "time.tricks.loophole", timeoutTicks = 200)
    public static void rewritingItsLastMomentHasItOutAgain(GameTestHelper h) {
        NewHero hero = hero(h, 10, true);
        hero.check(() -> tap(hero, OTHER));
        hero.after(SecondSelf.SOLID + 4, () -> SecondSelf.stop(hero.p));
        hero.after(SecondSelf.SOLID + 8, () -> { hero.ok(!SecondSelf.active(hero.p), "It has folded home"); tap(hero, REWIND); });
        hero.finish(SecondSelf.SOLID + 10, () -> hero.ok(SecondSelf.active(hero.p) && found(hero, "loophole"), "and it is out again: " + hero.told));
    }

    @GameTest(template = "rewind_empty", batch = "time.tricks.turn", timeoutTicks = 60)
    public static void aHangingShotCanBeTurnedRound(GameTestHelper h) {
        NewHero hero = hero(h, 6);
        Pillager foe = hero.foe(0, 7, true);
        Arrow arrow = hero.arrow(foe, new Vec3(0, 1.4, 4), new Vec3(0, 0, -.8));
        hero.check(() -> TimeStopService.start(hero.p, 4));
        hero.after(4, () -> {
            hero.ok(HangingShots.hangs(arrow), "It hangs in stopped time");
            hero.look(foe.getEyePosition());
            hero.p.setShiftKeyDown(true);
            arrow.setPos(hero.p.getEyePosition().add(0, -.2, 1.4));
            hero.ok(HangingShots.touch(hero.p, arrow) && found(hero, "turn_it_round"), "A hand on it, crouched");
            hero.p.setShiftKeyDown(false);
            TimeStopService.stop(hero.p);
        });
        hero.finish(8, () -> hero.ok(arrow.getDeltaMovement().z > .3 || hurt(foe) > 0, "and it goes the way they were looking: " + arrow.getDeltaMovement()));
    }

    @GameTest(template = "rewind_empty", batch = "time.tricks.late", timeoutTicks = 60)
    public static void outOfALongFallTheHoleLandsInstead(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Vec3 ground = hero.p.position();
        Pillager foe = hero.foe(1, 1, true);
        hero.check(() -> {
            hero.p.setPos(ground.add(0, 3, 0)); hero.p.setOnGround(false); hero.p.fallDistance = 20; hero.p.setDeltaMovement(0, -1.4, 0);
            hero.look(ground.add(0, 0, 6));
            Press.forget(hero.p);
            tap(hero, FOLD);
            hero.ok(hero.p.fallDistance == 0, "The fall is folded away");
        });
        hero.finish(8, () -> hero.ok(hurt(foe) >= 8 && found(hero, "late_again"), "and what was under it feels it: " + hurt(foe)));
    }

    /** Catch a Lift: a hand on a stopped shot, and where it goes, they go. */
    @GameTest(template = "rewind_empty", batch = "time.lift", timeoutTicks = 100)
    public static void aHandOnAStoppedShotIsALift(GameTestHelper h) {
        // A real player: a stand-in can't ride anything.
        NewHero hero = new NewHero(h, ModAbilities.TIME_MANIPULATION_ID, 10, true);
        Pillager foe = hero.foe(4, 9, true);
        Vec3 stood = hero.p.position();
        Arrow arrow = hero.arrow(foe, new Vec3(0, 3.2, .5), new Vec3(0, 0, .5));
        hero.check(() -> TimeStopService.start(hero.p, 4));
        hero.after(4, () -> {
            hero.lift(2);
            hero.ok(HangingShots.touch(hero.p, arrow) && TimeMoves.flagged(hero.p, TimeMoves.LIFT), "They take hold of it");
        });
        hero.after(8, () -> TimeStopService.stop(hero.p));
        hero.finish(16, () -> hero.ok(hero.p.getZ() > stood.z + 1.2, "and go where it goes: " + hero.p.position().subtract(stood) + ", it " + arrow.position().subtract(stood) + " " + arrow.getDeltaMovement() + " " + hero.p.getVehicle()));
    }
}
