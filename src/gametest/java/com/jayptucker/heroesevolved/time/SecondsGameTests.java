package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.jayptucker.heroesevolved.newpower.NewHero.hurt;
import static com.jayptucker.heroesevolved.time.TimeFixtures.*;

/**
 * Space-Time's rule and its five moves: a touch takes the next second of a foe's life, seconds are spent and given away, and what
 * each of the six presses does. The sword is in {@link HangingCutsGameTests}, the tree in {@link SpaceTimeTreeGameTests}.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class SecondsGameTests {
    static final String FOLD = "time_blink", SLOW = "time_slow", TRADE = "time_trade_places", REWIND = "time_rewind", OTHER = "time_second_self";

    // ---- The rule

    /** A blow lands, and it is the last thing that happens to them for a second; the next ones wait, and land as it ends. */
    @GameTest(template = "rewind_empty", batch = "time.seconds.take", timeoutTicks = 200)
    public static void aTouchTakesTheNextSecondOfAFoesLife(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(0, 2, true);
        hero.check(() -> {
            hit(hero, foe, 4);
            hero.ok(near(hurt(foe), 4, .1) && TimeStopService.isStopped(foe) && seconds(hero) == 1, "The blow lands, it stands still, and a mark lights: " + hurt(foe) + ", " + seconds(hero));
            hit(hero, foe, 5);
            hero.ok(near(hurt(foe), 4, .1) && seconds(hero) == 1, "Meanwhile nothing lands, and there is no second inside a second");
        });
        hero.after(Seconds.SECOND + 3, () -> {
            hero.ok(near(hurt(foe), 9, .1) && !TimeStopService.isStopped(foe), "What waited lands as it ends: " + hurt(foe));
            hit(hero, foe, 1);
            hero.ok(seconds(hero) == 1 && !TimeStopService.isStopped(foe) && Seconds.wait(foe) > 0, "The same one has to live a while before it can be robbed again");
        });
        hero.finish(Seconds.SECOND + Seconds.AGAIN + 6, () -> {
            hit(hero, foe, 1);
            hero.ok(seconds(hero) == 2 && TimeStopService.isStopped(foe), "Then it can");
        });
    }

    /** Made things have none to take, and neither does whoever holds time itself. */
    @GameTest(template = "rewind_empty", batch = "time.seconds.none")
    public static void whoeverHasNoSecondsLosesNone(GameTestHelper h) {
        NewHero hero = hero(h, 10), other = hero(h, 10);
        hero.check(() -> {
            hero.pvp();
            var golem = hero.add(EntityType.IRON_GOLEM.create(h.getLevel()));
            hero.ok(!Seconds.lives(golem), "An iron golem was made: it has no second");
            hero.ok(Seconds.lives(hero.foe(3, 5, true)), "a pillager does");
            other.p.setPos(hero.p.position().add(0, 0, 2));
            hit(hero, other.p, 1);
            hero.ok(seconds(hero) == 0, "Nobody robs another keeper of time");
        });
        other.clean();
        hero.clean();
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "time.seconds.dial")
    public static void theDialHoldsFourThenEightThenTwelve(GameTestHelper h) {
        hero(h, 1).clean();
        h.assertTrue(Dial.room(1) == 4 && Dial.room(9) == 4 && Dial.room(10) == 8 && Dial.room(19) == 8 && Dial.room(20) == 12, "4, 8 from Level 10, 12 at 20");
        NewHero hero = hero(h, 1);
        hero.check(() -> {
            seconds(hero, 4);
            hero.ok(seconds(hero) == 4 && !Dial.DIAL.ready(hero.p), "Four marks, and no thirteenth");
            seconds(hero, 1);
            hero.ok(seconds(hero) == 4 && Dial.DIAL.ready(hero.p), "One more than it holds lights the thirteenth");
        });
        hero.clean();
        h.succeed();
    }

    /**
     * Thirty seconds, or a minute beside something that tells the time. A bell, not a clock in the hand: that one lights every mark
     * when the world's day comes to ten past ten, and the tests before this one decide when that is.
     */
    @GameTest(template = "rewind_empty", batch = "time.seconds.keep", timeoutTicks = 800)
    public static void anUnspentSecondGoesOutLaterBesideABell(GameTestHelper h) {
        NewHero bare = hero(h, 10), beside = hero(h, 10);
        beside.p.setPos(beside.at(5, 2, 13));
        h.setBlock(new BlockPos(5, 2, 14), Blocks.BELL);
        seconds(bare, 2); seconds(beside, 2);
        bare.check(() -> bare.ok(Dial.beside(beside.p) && !Dial.beside(bare.p), "One of them stands by the bell"));
        bare.after(Seconds.KEEPS - 30, () -> bare.ok(seconds(bare) == 2, "Kept for half a minute"));
        bare.finish(Seconds.KEEPS + 25, () -> {
            int kept = seconds(beside);
            beside.clean();
            h.setBlock(new BlockPos(5, 2, 14), Blocks.AIR);
            bare.ok(seconds(bare) == 0 && kept == 2, "Then they go out; beside a bell they don't: " + seconds(bare) + ", " + kept);
        });
    }

    /** Twice a Day: a clock in the hand at ten past ten lights every mark, and keeps a second as long as a bell does. */
    @GameTest(template = "rewind_empty", batch = "time.seconds.twice", timeoutTicks = 80)
    public static void aClockAtTenPastTenLightsEveryMark(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        long was = h.getLevel().getDayTime();
        h.getLevel().setDayTime(TimeTricks.TEN_PAST_TEN + 2000);
        hero.p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.CLOCK));
        seconds(hero, 2);
        int[] seen = new int[1];
        h.runAfterDelay(22, () -> { seen[0] = seconds(hero); h.getLevel().setDayTime(TimeTricks.TEN_PAST_TEN + 12000); });
        h.runAfterDelay(44, () -> h.getLevel().setDayTime(was));
        hero.finish(45, () -> {
            hero.ok(seen[0] == 2 && Dial.beside(hero.p), "At any other hour it only keeps them: " + seen[0]);
            hero.ok(seconds(hero) == Dial.room(10), "At ten past ten at night the dial fills: " + seconds(hero));
        });
    }

    @GameTest(template = "rewind_empty", batch = "time.seconds.give", timeoutTicks = 80)
    public static void aSecondGivenAwayStopsTheNextBlowShort(GameTestHelper h) {
        NewHero hero = hero(h, 10), friend = new NewHero(h, com.jayptucker.heroesevolved.ability.registry.ModAbilities.PYROKINESIS_ID, 5);
        Pillager foe = hero.foe(0, 4, true);
        hero.check(() -> {
            hero.ally(friend);
            friend.p.setPos(hero.p.position().add(0, 0, 2.5));
            hero.ok(!Seconds.give(hero.p, friend.p), "Nothing to give yet");
            seconds(hero, 2);
            hero.ok(Seconds.give(hero.p, friend.p) && seconds(hero) == 1 && Seconds.carries(friend.p), "One goes from the dial to the friend");
            hero.ok(!Seconds.give(hero.p, friend.p), "They carry one at a time");
            struckBy(friend.p, foe, 6);
            hero.ok(friend.p.getHealth() == friend.p.getMaxHealth() && TimeStopService.isStopped(foe) && !Seconds.carries(friend.p), "The blow stops short, and whoever threw it hangs there");
            friend.p.invulnerableTime = 0;
            struckBy(friend.p, foe, 6);
            hero.ok(friend.p.getHealth() < friend.p.getMaxHealth(), "The one after it lands");
        });
        hero.finish(2, friend::clean);
    }

    /** Short of stamina, the dial makes up ten for each second, and only if it can make up all of it. */
    @GameTest(template = "rewind_empty", batch = "time.seconds.pay")
    public static void secondsPayWhereStaminaFallsShort(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(0, 6, true);
        hero.check(() -> {
            PlayerEnergyService.tryConsume(hero.p, PlayerEnergyService.getEnergy(hero.p));
            at(hero, foe);
            hero.ok(hero.press(TRADE) != com.jayptucker.heroesevolved.ability.AbilityUseResult.SUCCESS, "No stamina and no seconds: no trade");
            seconds(hero, 3);
            var result = hero.press(TRADE);
            hero.release(TRADE);
            hero.ok(result == com.jayptucker.heroesevolved.ability.AbilityUseResult.SUCCESS && seconds(hero) <= 2, "Two seconds pay for it: " + result + ", " + seconds(hero));
        });
        hero.clean();
        h.succeed();
    }

    // ---- Fold Space

    @GameTest(template = "rewind_empty", batch = "time.fold.tap")
    public static void foldingAtAFoeComesOutBehindItWithItsSecond(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(0, 5, true);
        hero.check(() -> {
            at(hero, foe); tap(hero, FOLD);
            hero.ok(hero.p.getZ() > foe.getZ() + .6, "Behind it: " + hero.p.position().subtract(foe.position()));
            hero.ok(seconds(hero) == 1 && TimeStopService.isStopped(foe), "with a hand already on its back");
        });
        hero.clean();
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "time.fold.hold", timeoutTicks = 60)
    public static void heldTheyAreThereOnlyFaintly(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(4, 1, true);
        Vec3 from = hero.p.position();
        Vec3[] there = new Vec3[1];
        hero.check(() -> { hero.look(hero.at(5, 2, 7)); hold(hero, FOLD); there[0] = hero.p.position(); });
        hero.after(Press.HOLD + 3, () -> {
            hero.ok(Folds.faint(hero.p), "Kept down, they are only faintly there");
            struckBy(hero.p, foe, 6);
            hero.ok(hero.p.getHealth() == hero.p.getMaxHealth(), "and nothing touches them");
            hero.p.setShiftKeyDown(true);
        });
        hero.after(Press.HOLD + 6, () -> {
            hero.ok(!Folds.faint(hero.p) && hero.p.position().distanceTo(from) < .6 && there[0].distanceTo(from) > 2, "A crouch takes it back: " + hero.p.position().distanceTo(from));
            hero.p.setShiftKeyDown(false); hero.release(FOLD);
            hold(hero, FOLD);
        });
        hero.after(Press.HOLD * 2 + 9, () -> { hero.ok(Folds.faint(hero.p), "Again"); hero.release(FOLD); });
        hero.finish(Press.HOLD * 2 + 12, () -> {
            hero.ok(!Folds.faint(hero.p) && hero.p.position().distanceTo(there[0]) < .6, "Letting go is being there");
            struckBy(hero.p, foe, 6);
            hero.ok(hero.p.getHealth() < hero.p.getMaxHealth(), "and it can be touched again");
        });
    }

    @GameTest(template = "rewind_empty", batch = "time.fold.sprint", timeoutTicks = 60)
    public static void atASprintItIsFoeToFoeAndTheyAllFeelItTogether(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager one = hero.foe(0, 3, true), two = hero.foe(2, 5, true), three = hero.foe(-1, 7, true);
        hero.check(() -> { hero.look(one.getEyePosition()); hero.p.setSprinting(true); tap(hero, FOLD); });
        hero.after(4, () -> hero.ok(hurt(one) < .1 && TimeStopService.isStopped(one), "The first is cut and feels nothing yet"));
        hero.finish(20, () -> {
            hero.ok(seconds(hero) == 3, "A second from each: " + seconds(hero));
            hero.ok(hurt(one) > 4 && near(hurt(one), hurt(two), .1) && near(hurt(two), hurt(three), .1), "One blow each, all at once: " + hurt(one) + ", " + hurt(two) + ", " + hurt(three));
            hero.ok(!TimeStopService.isStopped(one) && !TimeStopService.isStopped(three), "and then their time goes on");
        });
    }

    @GameTest(template = "rewind_empty", batch = "time.fold.dodge", timeoutTicks = 80)
    public static void afterADodgeItIsBackToASecondAgo(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Vec3 then = hero.p.position();
        Pillager foe = hero.foe(0, 7, true);
        hero.check(() -> SpaceTimeService.record(hero.p, h.getLevel().getServer().overworld().getGameTime()));
        hero.finish(24, () -> {
            hero.p.setPos(then.add(0, 0, 4));
            Press.dodge(hero.p, foe);
            tap(hero, FOLD);
            hero.ok(hero.p.position().distanceTo(then) < .3, "Where they stood a second ago: " + hero.p.position().subtract(then));
            hero.ok(TakeItBack.lost(foe), "and the foe has lost track of them");
        });
    }

    // ---- Between Seconds

    @GameTest(template = "rewind_empty", batch = "time.slow.hold", timeoutTicks = 80)
    public static void heldOnOneOfThemOnlyThatOneStops(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(0, 4, true), other = hero.foe(4, 4, true);
        hero.check(() -> { at(hero, foe); hold(hero, SLOW); hero.ok(TimeSlowService.hasActiveField(hero.p), "Everything slows as the key goes down"); });
        hero.after(Press.HOLD + 3, () -> {
            hero.ok(!TimeSlowService.hasActiveField(hero.p) && TimeStopService.isStopped(foe) && !TimeStopService.isStopped(other), "Kept down on one of them, only that one stops");
            hit(hero, foe, 5);
            hero.ok(hurt(foe) == 0, "and what is done to it waits");
        });
        hero.after(Press.HOLD + 20, () -> { hero.ok(TimeStopService.isStopped(foe), "for as long as the hand is open"); hero.release(SLOW); });
        hero.finish(Press.HOLD + 23, () -> hero.ok(!TimeStopService.isStopped(foe) && near(hurt(foe), 5, .1), "Then it lands: " + hurt(foe)));
    }

    @GameTest(template = "rewind_empty", batch = "time.slow.air", timeoutTicks = 100)
    public static void inTheAirItCatchesThemToo(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        hero.check(() -> { hero.lift(3); tap(hero, SLOW); });
        hero.after(4, () -> {
            hero.ok(TimeMoves.flagged(hero.p, TimeMoves.HANG) && hero.p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.GRAVITY) == 0, "They hang there, and weigh nothing");
            hero.p.setShiftKeyDown(true);
        });
        hero.finish(8, () -> hero.ok(!TimeMoves.flagged(hero.p, TimeMoves.HANG) && hero.p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.GRAVITY) > 0, "until they let themselves down"));
    }

    @GameTest(template = "rewind_empty", batch = "time.slow.sprint", timeoutTicks = 160)
    public static void atASprintTheSlowAirGoesWithThem(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        hero.check(() -> { hero.p.setSprinting(true); tap(hero, SLOW); hero.ok(TimeSlowService.carried(hero.p), "It is carried"); });
        hero.after(20, () -> hero.p.setPos(hero.p.position().add(0, 0, 4)));
        hero.after(24, () -> hero.ok(TimeSlowService.carried(hero.p) && TimeMoves.flagged(hero.p, TimeMoves.WITH_ME), "and goes where they go"));
        hero.finish(Holds.WITH_ME + 6, () -> hero.ok(!TimeSlowService.hasActiveField(hero.p), "for five seconds"));
    }

    @GameTest(template = "rewind_empty", batch = "time.slow.dodge", timeoutTicks = 100)
    public static void afterADodgeOnlyTheFistStops(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(0, 3, true), other = hero.foe(4, 4, true);
        hero.check(() -> {
            Press.dodge(hero.p, foe);
            tap(hero, SLOW);
            hero.ok(TimeStopService.isStopped(foe) && !TimeStopService.isStopped(other) && !TimeSlowService.hasActiveField(hero.p), "Whoever threw it hangs off the end of it; nobody else notices");
        });
        hero.finish(Holds.FIST + 4, () -> hero.ok(!TimeStopService.isStopped(foe), "for two and a half seconds"));
    }

    // ---- Trade Places

    @GameTest(template = "rewind_empty", batch = "time.trade.tap")
    public static void aTradedFoeArrivesASecondShort(GameTestHelper h) {
        NewHero hero = hero(h, 6);
        Pillager foe = hero.foe(1, 6, true);
        Vec3 mine = hero.p.position(), theirs = foe.position();
        hero.check(() -> {
            at(hero, foe); hold(hero, TRADE);
            hero.ok(hero.p.position().distanceTo(mine) < .1, "The key is still down: it hasn't been decided who");
            hero.release(TRADE);
        });
        hero.finish(3, () -> hero.ok(hero.p.position().distanceTo(theirs) < .2 && foe.position().distanceTo(mine) < .2 && seconds(hero) == 1 && TimeStopService.isStopped(foe),
                "Each stands where the other stood, and it is a second short"));
    }

    @GameTest(template = "rewind_empty", batch = "time.trade.hold", timeoutTicks = 60)
    public static void heldOnOneAndLetGoOnAnotherThoseTwoTrade(GameTestHelper h) {
        NewHero hero = hero(h, 6);
        Pillager one = hero.foe(-3, 5, true), two = hero.foe(3, 5, true);
        Vec3 mine = hero.p.position(), a = one.position(), b = two.position();
        hero.check(() -> { at(hero, one); hold(hero, TRADE); });
        hero.after(Press.HOLD + 4, () -> { at(hero, two); hero.release(TRADE); });
        hero.finish(Press.HOLD + 8, () -> hero.ok(one.position().distanceTo(b) < .2 && two.position().distanceTo(a) < .2 && hero.p.position().distanceTo(mine) < .1, "Those two, and they stand where they are"));
    }

    @GameTest(template = "rewind_empty", batch = "time.trade.thing", timeoutTicks = 40)
    public static void sneakingItIsAThing(GameTestHelper h) {
        NewHero hero = hero(h, 6);
        BlockPos at = new BlockPos(5, 2, 7);
        h.setBlock(at, Blocks.BARREL);
        ((BarrelBlockEntity) h.getBlockEntity(at)).setItem(3, new ItemStack(Items.EMERALD, 5));
        BlockPos here = hero.p.blockPosition();
        hero.check(() -> {
            hero.look(h.absolutePos(at).getCenter());
            hero.p.setShiftKeyDown(true); tap(hero, TRADE); hero.p.setShiftKeyDown(false);
            hero.ok(h.getLevel().getBlockState(here).is(Blocks.BARREL) && h.getBlockState(at).isAir(), "The barrel is where they were");
            hero.ok(h.getLevel().getBlockEntity(here) instanceof BarrelBlockEntity barrel && barrel.getItem(3).is(Items.EMERALD) && barrel.getItem(3).getCount() == 5, "with everything still in it");
            hero.ok(h.getLevel().getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(h.absolutePos(at)).inflate(2)).isEmpty(), "and none of it on the floor");
            hero.ok(hero.p.blockPosition().equals(h.absolutePos(at)), "and they are where it was");
        });
        h.getLevel().removeBlockEntity(here);
        h.getLevel().setBlockAndUpdate(here, Blocks.AIR.defaultBlockState());
        // And an arrow on its way: it goes on from where they stood.
        Pillager archer = hero.foe(0, 1, true);
        Arrow arrow = hero.arrow(archer, new Vec3(0, 1.2, -3), new Vec3(0, 0, .6));
        hero.check(() -> {
            Vec3 stood = hero.p.position();
            hero.look(arrow.position());
            hero.p.setShiftKeyDown(true); tap(hero, TRADE);
            hero.ok(hero.p.getZ() < stood.z - 1.5 && Math.abs(arrow.getZ() - stood.z) < .6 && arrow.getDeltaMovement().z > .4, "The arrow flies on from where they stood: " + hero.p.position().subtract(stood) + " (" + hero.told + ")");
        });
        hero.clean();
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "time.trade.dodge", timeoutTicks = 40)
    public static void afterADodgeItMeetsItsOwnSwing(GameTestHelper h) {
        NewHero hero = hero(h, 6);
        Pillager foe = hero.foe(0, 2.5, true);
        Vec3 mine = hero.p.position();
        hero.check(() -> {
            Press.dodge(hero.p, foe); tap(hero, TRADE);
            hero.ok(foe.position().distanceTo(mine) < .2 && TimeStopService.isStopped(foe), "It stands in front of its own swing");
        });
        hero.finish(Seconds.SECOND + 4, () -> hero.ok(hurt(foe) >= 4, "and feels it: " + hurt(foe)));
    }

    // ---- Rewrite the Moment

    @GameTest(template = "rewind_empty", batch = "time.rewrite.self", timeoutTicks = 140)
    public static void sneakingOnlyTheyAreTakenBack(GameTestHelper h) {
        // A real player: a stand-in can't be sent anywhere.
        NewHero hero = hero(h, 3, true);
        Vec3 then = hero.p.position();
        Pillager foe = hero.foe(0, 4, true);
        // The server keeps where the players on its list were; this one isn't on it.
        for (int i = 1; i <= 111; i += 5) hero.after(i, () -> SpaceTimeService.record(hero.p, h.getLevel().getServer().overworld().getGameTime()));
        hero.finish(112, () -> {
            hero.p.setPos(then.add(2, 0, 3)); hero.p.setHealth(5); hit(hero, foe, 8);
            hero.p.setShiftKeyDown(true);
            tap(hero, REWIND);
            hero.ok(hero.p.position().distanceTo(then) < .3 && hero.p.getHealth() == hero.p.getMaxHealth(), "Where they stood, with the health they had: " + hero.p.position().subtract(then));
            hero.ok(hurt(foe) >= 8, "and nobody else was taken anywhere");
        });
    }

    @GameTest(template = "rewind_empty", batch = "time.rewrite.fall", timeoutTicks = 60)
    public static void fallingOnlyTheFallIsTakenBack(GameTestHelper h) {
        NewHero hero = hero(h, 3);
        for (int x = 4; x <= 6; x++) for (int z = 1; z <= 3; z++) h.setBlock(new BlockPos(x, 7, z), Blocks.STONE);
        hero.p.setPos(hero.at(5, 8, 2));
        Vec3 edge = hero.p.position();
        hero.check(() -> Rewrites.stood(hero.p));
        hero.after(2, () -> {
            hero.p.setPos(hero.at(5, 3, 5)); hero.p.setOnGround(false); hero.p.fallDistance = 5;
            tap(hero, REWIND);
        });
        hero.finish(4 + Rewrites.FALL_TRAVEL + 4, () -> {
            for (int x = 4; x <= 6; x++) for (int z = 1; z <= 3; z++) h.setBlock(new BlockPos(x, 7, z), Blocks.AIR);
            hero.ok(hero.p.position().distanceTo(edge) < .3, "Back up to the edge they came off: " + hero.p.position().subtract(edge) + " (" + hero.told + ")");
        });
    }

    @GameTest(template = "rewind_empty", batch = "time.rewrite.road", timeoutTicks = 100)
    public static void sprintingOnlyTheRoadIsTakenBackThroughWhoeverChased(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Vec3 start = hero.p.position();
        for (int i = 0; i <= 12; i++) {
            int step = i;
            hero.after(1 + i, () -> { hero.p.setPos(start.add(0, 0, step * .6)); TimeRewindPlayers.step(hero.p, h.getLevel().getServer().overworld().getGameTime()); });
        }
        Pillager chaser = hero.foe(.5, 3, true);
        hero.after(16, () -> { hero.p.setSprinting(true); tap(hero, REWIND); });
        hero.finish(16 + Rewrites.ROAD_TRAVEL + 6, () -> {
            hero.ok(hero.p.position().distanceTo(start) < 1, "Backwards, to where they set out: " + hero.p.position().subtract(start) + " (" + hero.told + ")");
            hero.ok(seconds(hero) == 1, "with a second from whoever was after them: " + seconds(hero));
        });
    }

    @GameTest(template = "rewind_empty", batch = "time.rewrite.them", timeoutTicks = 60)
    public static void afterADodgeOnlyTheyAreTakenBack(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        hero.check(() -> TakeItBack.watchFor(hero.p));
        Pillager foe = hero.foe(0, 6, true);
        Vec3 then = foe.position(), mine = hero.p.position();
        hero.finish(14, () -> {
            foe.teleportTo(mine.x, mine.y, mine.z + 2);
            Press.dodge(hero.p, foe);
            tap(hero, REWIND);
            hero.ok(foe.position().distanceTo(then) < .4 && hero.p.position().distanceTo(mine) < .2, "It is back where it was, and they are not: " + foe.position().subtract(then));
        });
    }

    // ---- The Other You

    @GameTest(template = "rewind_empty", batch = "time.other.feed", timeoutTicks = 120)
    public static void aSecondFedToTheOtherYouIsFiveMore(GameTestHelper h) {
        h.assertTrue(SecondSelf.seconds(10) == 30 && SecondSelf.seconds(15) == 60, "Half a minute at Level 10, a minute from 15");
        NewHero hero = hero(h, 10, true);
        seconds(hero, 3);
        hero.check(() -> tap(hero, OTHER));
        int[] left = new int[1];
        hero.after(SecondSelf.SOLID + 6, () -> { hero.ok(SecondSelf.other(hero.p) != null, "It stands"); left[0] = SecondSelf.left(hero.p); hold(hero, OTHER); });
        hero.finish(SecondSelf.SOLID + 6 + Press.HOLD + SecondSelf.FEED_EVERY * 3, () -> {
            hero.release(OTHER);
            hero.ok(seconds(hero) == 0 && SecondSelf.left(hero.p) > left[0] + 200, "Held, the dial runs into it: " + seconds(hero) + ", " + left[0] + " to " + SecondSelf.left(hero.p));
        });
    }

    // ---- The overcharge

    /** Needs the sword; time only goes when they do; and it is owed afterwards, unless a friend pays. */
    @GameTest(template = "rewind_empty", batch = "time.hour", timeoutTicks = 200)
    public static void theThirteenthHourMovesOnlyWhenTheyStandStillAndIsPaidFor(GameTestHelper h) {
        NewHero hero = hero(h, 10), friend = new NewHero(h, com.jayptucker.heroesevolved.ability.registry.ModAbilities.PYROKINESIS_ID, 5);
        Pillager foe = hero.foe(0, 5, true);
        hero.check(() -> {
            hero.ally(friend);
            friend.p.setPos(hero.p.position().add(-1.5, 0, 0));
            seconds(hero, Dial.room(10) + 1);
            hero.ok(!ThirteenthHour.ready(hero.p) && hero.told.contains("sword"), "With bare hands it can't be held, and it says so: " + hero.told);
            hero.p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HIRO_SWORD.get()));
            hero.ok(ThirteenthHour.ready(hero.p) && Dial.DIAL.surge(hero.p, false), "With Hiro's sword it strikes");
        });
        for (int i = 1; i < 20; i++) hero.after(i, () -> hero.p.setPos(hero.p.position().add(.08, 0, 0)));
        hero.after(16, () -> { hero.ok(TimeStopService.isStopped(foe) && !ThirteenthHour.waiting(hero.p), "While they move, nothing else does"); hit(hero, foe, 6); hero.ok(hurt(foe) == 0, "and blows wait"); });
        hero.after(28, () -> hero.ok(!TimeStopService.isStopped(foe) && ThirteenthHour.waiting(hero.p) && hurt(foe) >= 6, "Standing still, time goes on, and they land: " + hurt(foe)));
        hero.after(30, () -> { Dial.DIAL.endSurge(hero.p); });
        hero.after(34, () -> {
            hero.ok(ThirteenthHour.owing(hero.p) && TimeStopService.isStopped(hero.p), "Now they owe it back");
            hero.ok(ThirteenthHour.wake(friend.p, hero.p) && !ThirteenthHour.owing(hero.p), "unless a friend's hand pays for them");
        });
        hero.finish(38, friend::clean);
    }

    // ---- The hands

    @GameTest(template = "rewind_empty", batch = "time.style", timeoutTicks = 100)
    public static void twoFingersTakeASecondAndASnapEndsThemAll(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(0, 2, true), held = hero.foe(4, 6, true);
        hero.check(() -> {
            at(hero, foe);
            hero.ok(FightingStyles.of(hero.p) == TimeCombat.STYLE, "Space-Time has a fighting style");
            TimeCombat.STYLE.throwMove(hero.p, null, com.jayptucker.heroesevolved.combat.ComboStyle.Move.LEAD, 4, false);
        });
        hero.after(4, () -> {
            hero.ok(seconds(hero) == 1 && TimeStopService.isStopped(foe) && hurt(foe) > 1, "Two fingers, and its second is theirs: " + hurt(foe));
            Seconds.take(hero.p, held);
            hit(hero, held, 3);
            hero.ok(TimeStopService.isStopped(held) && hurt(held) == 0, "Another one, waiting");
            TimeCombat.STYLE.throwMove(hero.p, null, com.jayptucker.heroesevolved.combat.ComboStyle.Move.FINISHER, 4, false);
        });
        hero.finish(9, () -> hero.ok(!TimeStopService.isStopped(foe) && !TimeStopService.isStopped(held) && near(hurt(held), 3, .1), "They snap their fingers, and every second ends: " + hurt(held)));
    }

    // ---- For operators

    @GameTest(template = "rewind_empty", batch = "time.seconds.commands")
    public static void operatorsSetTheDialLightTheThirteenthAndClearTheAir(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        var p = hero.p;
        var commands = h.getLevel().getServer().getCommands();
        var op = p.createCommandSourceStack().withPermission(2).withSuppressedOutput();
        hero.check(() -> {
            commands.performPrefixedCommand(op, "heroesevolved dial set 3");
            hero.ok(seconds(hero) == 3, "set: " + seconds(hero));
            commands.performPrefixedCommand(op, "heroesevolved dial fill");
            hero.ok(seconds(hero) == 8 && !Dial.DIAL.ready(p), "fill, and no more than there is room for: " + seconds(hero));
            commands.performPrefixedCommand(op, "heroesevolved dial thirteenth");
            hero.ok(Dial.DIAL.ready(p), "thirteenth");
            commands.performPrefixedCommand(op, "heroesevolved dial clear");
            commands.performPrefixedCommand(p.createCommandSourceStack().withPermission(0).withSuppressedOutput(), "heroesevolved dial fill");
            hero.ok(seconds(hero) == 0, "clear, and nobody but an operator lights them again");
        });
        hero.finish(1, () -> {});
    }
}
