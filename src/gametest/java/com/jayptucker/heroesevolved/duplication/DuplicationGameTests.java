package com.jayptucker.heroesevolved.duplication;

import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.Ultimates;
import com.jayptucker.heroesevolved.duplication.One.Job;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Techniques;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.jayptucker.heroesevolved.duplication.DupGeometry.*;
import static com.jayptucker.heroesevolved.newpower.NewHero.hurt;

/**
 * What being more than one comes to. Above all the two things that could go wrong for good: hearts are only ever shared,
 * never made, whatever they press; and nothing in the pack is ever two of anything.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class DuplicationGameTests {
    private static final String STEP = "duplication_step_out", ALL = "duplication_all_together", CHANGE = "duplication_change_places", FOLD = "duplication_fold_in", SCATTER = "duplication_scatter";

    private static NewHero hero(GameTestHelper h, int level, String... nodes) { return hero(h, level, false, nodes); }
    private static NewHero hero(GameTestHelper h, int level, boolean real, String... nodes) {
        String[] ids = new String[nodes.length];
        for (int i = 0; i < nodes.length; i++) ids[i] = "duplication_" + nodes[i];
        return new NewHero(h, NewPowers.DUPLICATION, level, real, ids);
    }
    private static void hold(NewHero hero, String move) { hero.ready(); AbilityUseResult r = hero.press(move); hero.ok(r == AbilityUseResult.SUCCESS, move + " casts: " + r + ", " + hero.told); }
    private static void tap(NewHero hero, String move) { hold(hero, move); hero.release(move); }
    private static Selves s(NewHero hero) { return Selves.of(hero.p); }
    /** Every heart there is: what the bodies have, and what theirs has. */
    private static double sum(NewHero hero) { return s(hero).ones().stream().mapToDouble(o -> o.hearts).sum() + s(hero).own(); }
    private static void whole(NewHero hero, String when) {
        hero.ok(Math.abs(sum(hero) - hero.p.getHealth()) < .01 && hero.p.getHealth() <= hero.p.getMaxHealth() + .01, when + ": the hearts add up to what they have: " + sum(hero) + " of " + hero.p.getHealth());
        for (One o : s(hero).ones()) hero.ok(o.hearts > 0, when + ": nobody is out with none: " + o.hearts);
        hero.ok(s(hero).ones().isEmpty() || s(hero).own() > 0, when + ": nor is the one they are in: " + s(hero).own());
    }
    private static String all(NewHero hero) { return s(hero).ones().stream().map(o -> o.job + " " + Math.round(o.hearts * 10) / 10D + " at " + o.at()).toList() + ", own " + s(hero).own() + " of " + hero.p.getHealth(); }

    // ---- Hearts

    /** Stepping out, twice; a share each; and home again with all of it. */
    @GameTest(template = "rewind_empty", batch = "dup.shares", timeoutTicks = 200)
    public static void heartsAreSharedAndComeHome(GameTestHelper h) {
        NewHero hero = hero(h, 20);
        hero.check(() -> tap(hero, STEP));
        hero.after(12, () -> {
            hero.ok(s(hero).count() == 2, "Two of them: " + all(hero));
            hero.ok(Math.abs(s(hero).own() - hero.p.getHealth() / 2) < .1, "half each: " + all(hero));
            hero.ok(hero.p.getHealth() == hero.p.getMaxHealth(), "and nothing lost by it");
            whole(hero, "One out"); tap(hero, STEP);
        });
        hero.after(24, () -> { hero.ok(s(hero).count() == 3 && Math.abs(s(hero).own() - hero.p.getHealth() / 3) < .1, "a third each: " + all(hero)); whole(hero, "Two out"); tap(hero, STEP); });
        hero.after(36, () -> { hero.ok(s(hero).count() == 4, "Four at Level 20: " + all(hero)); tap(hero, STEP); });
        hero.after(48, () -> { hero.ok(s(hero).count() == 4 && hero.told.contains("all of you"), "and never five: " + all(hero) + ", " + hero.told); tap(hero, FOLD); });
        hero.finish(70, () -> { hero.ok(s(hero).count() == 1 && hero.p.getHealth() == hero.p.getMaxHealth(), "All home, with every heart: " + all(hero)); });
    }

    /** With little left there is nothing to share. */
    @GameTest(template = "rewind_empty", batch = "dup.thin", timeoutTicks = 60)
    public static void tooFewHeartsToShare(GameTestHelper h) {
        NewHero hero = hero(h, 30);
        hero.check(() -> { hero.p.setHealth(7); tap(hero, STEP); });
        hero.finish(10, () -> hero.ok(s(hero).count() == 1 && hero.told.contains("too few"), "Three and a half hearts won't make two: " + all(hero) + ", " + hero.told));
    }

    /** A blow to any of them comes off the whole; one with none left folds; and what they are in going down makes them the next. */
    @GameTest(template = "rewind_empty", batch = "dup.falls", timeoutTicks = 200)
    public static void theyAreOnlyBeatenWhenTheLastOfThemFalls(GameTestHelper h) {
        NewHero hero = hero(h, 20);
        Pillager foe = hero.foe(0, 6, true);
        float[] had = {0};
        Vec3[] there = {null};
        hero.check(() -> DupFixtures.out(hero, 2));
        hero.after(12, () -> {
            One o = s(hero).ones().getFirst();
            had[0] = hero.p.getHealth();
            hero.ok(o.body.hurt(hero.p.damageSources().mobAttack(foe), 3), "It can be hurt");
            hero.ok(Math.abs(had[0] - hero.p.getHealth() - 3) < .4, "and that hurts them: " + had[0] + " to " + hero.p.getHealth());
            whole(hero, "One struck");
        });
        hero.after(34, () -> {
            One o = s(hero).ones().getFirst();
            double has = o.hearts, was = hero.p.getHealth();
            o.body.hurt(hero.p.damageSources().mobAttack(foe), 100);
            hero.ok(s(hero).count() == 2 && !o.body.isAlive() == o.body.isRemoved() && Math.abs(was - hero.p.getHealth() - has) < .1, "A hundred at one of them takes only what it had: " + has + ", " + was + " to " + hero.p.getHealth());
            whole(hero, "One gone");
        });
        hero.after(56, () -> {
            double others = s(hero).ones().getFirst().hearts;
            there[0] = s(hero).ones().getFirst().at();
            hero.p.invulnerableTime = 0;
            hero.p.hurt(hero.p.damageSources().mobAttack(foe), 100);
            hero.ok(hero.p.isAlive() && s(hero).count() == 1 && Math.abs(hero.p.getHealth() - others) < .6, "Theirs goes down, and they are the other: " + others + ", " + all(hero));
            hero.ok(hero.p.position().distanceTo(there[0]) < 1.5, "where it stood: " + hero.p.position() + ", " + there[0]);
        });
        hero.after(90, () -> { hero.p.invulnerableTime = 0; hero.p.hurt(hero.p.damageSources().mobAttack(foe), 100); });
        hero.finish(92, () -> hero.ok(!hero.p.isAlive() || hero.p.getHealth() <= 0, "And the last of them is the last: " + hero.p.getHealth()));
    }

    /** What the bodies took is in the next blow, once; and healing reaches them all. */
    @GameTest(template = "rewind_empty", batch = "dup.home", timeoutTicks = 200)
    public static void whatTheyTookComesHomeInTheNextBlow(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(0, 2.4, true);
        double[] owed = {0};
        hero.check(() -> DupFixtures.out(hero, 2));
        hero.after(12, () -> {
            for (One o : s(hero).ones()) o.body.hurt(hero.p.damageSources().mobAttack(foe), 4);
            whole(hero, "Both struck");
            double each = s(hero).ones().getFirst().hearts;
            hero.p.heal(3);
            hero.ok(Math.abs(s(hero).ones().getFirst().hearts - each - 1) < .05, "Three hearts mended is one for each: " + each + " to " + s(hero).ones().getFirst().hearts);
            whole(hero, "Mended");
        });
        hero.after(14, () -> tap(hero, FOLD));
        hero.after(26, () -> { owed[0] = s(hero).owed; hero.ok(owed[0] > 3 && s(hero).count() == 1, "They bring it with them: " + owed[0]); foe.setHealth(foe.getMaxHealth()); foe.invulnerableTime = 0; hero.look(Casts.centre(foe)); hero.p.attack(foe); });
        hero.finish(34, () -> hero.ok(hurt(foe) > owed[0] && s(hero).owed == 0, "and it lands, once: " + hurt(foe)));
    }

    /** Hearts can't be made: every move, in every order, with blows and mending in between. */
    @GameTest(template = "rewind_empty", batch = "dup.never", timeoutTicks = 1400)
    public static void noOrderOfMovesMakesAHeart(GameTestHelper h) {
        NewHero hero = hero(h, 30, "even_shares", "more_the_merrier");
        Pillager foe = hero.foe(0, 6, true);
        String[] moves = {STEP, STEP, CHANGE, STEP, ALL, STEP, "duplication_even_shares", FOLD, STEP, STEP, SCATTER, CHANGE, STEP, FOLD, STEP, STEP, STEP, SCATTER, SCATTER, CHANGE, "duplication_even_shares", STEP, FOLD};
        double[] most = {0};
        hero.check(() -> { hero.p.setHealth(hero.p.getMaxHealth() - 4); most[0] = hero.p.getHealth(); hero.p.getFoodData().setFoodLevel(12); });
        for (int i = 0; i < moves.length * 2; i++) {
            int k = i;
            hero.after(2 + i * 16, () -> {
                whole(hero, "Before " + moves[k % moves.length] + " (" + k + ")");
                hero.ok(hero.p.getHealth() <= most[0] + .02 || k > 0 && moves[(k - 1) % moves.length].equals(SCATTER), "Before " + moves[k % moves.length] + " (" + k + "): no more than there were: " + hero.p.getHealth() + " of " + most[0]);
                most[0] = hero.p.getHealth();
                if (k % 5 == 4 && !s(hero).ones().isEmpty()) { s(hero).ones().getLast().body.hurt(hero.p.damageSources().mobAttack(foe), 2); whole(hero, "Struck"); most[0] = hero.p.getHealth(); }
                String move = moves[k % moves.length];
                hero.ready(); hero.look(foe.position().add(0, 1, 0));
                if (hero.press(move) == AbilityUseResult.SUCCESS) hero.release(move);
                whole(hero, "After " + move);
            });
        }
        hero.finish(10 + moves.length * 2 * 16, () -> { s(hero).foldAll(true); hero.ok(hero.p.getHealth() <= most[0] + .02 && hero.p.isAlive(), "At the end of it: " + hero.p.getHealth() + " of " + most[0]); });
    }

    // ---- Blows

    /** One blow from three of them: one sum, landed once, and the hurt timer eats none of it. */
    @GameTest(template = "rewind_empty", batch = "dup.together", timeoutTicks = 120)
    public static void allTogetherIsOneBlow(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(0, 2.4, true);
        hero.check(() -> { DupFixtures.out(hero, 2); });
        hero.after(12, () -> { hero.look(Casts.centre(foe)); tap(hero, ALL); });
        hero.after(14 + STRIKE + 2, () -> {
            double want = 7 * NewPowers.grown(10) * DupGeometry.sum(3);
            hero.ok(Math.abs(hurt(foe) - want) < want * .12, "Three of them, " + want + ": " + hurt(foe) + "; " + all(hero));
        });
        hero.finish(50, () -> hero.ok(s(hero).count() == 3, "and all three still there: " + all(hero)));
    }

    /** Held, it is up over their heads; let go, it is thrown. */
    @GameTest(template = "rewind_empty", batch = "dup.lift", timeoutTicks = 160)
    public static void heldItIsUpOverTheirHeads(GameTestHelper h) {
        NewHero hero = hero(h, 20);
        Pillager foe = hero.foe(0, 2.6, false);
        double[] y = {foe.getY()};
        Vec3[] at = {null};
        hero.check(() -> { DupFixtures.out(hero, 2); hero.look(Casts.centre(foe)); hold(hero, ALL); });
        hero.after(40, () -> { at[0] = foe.position(); hero.ok(foe.getY() > y[0] + 1.6 && Captives.of(foe) != null, "Off its feet: " + (foe.getY() - y[0])); hero.look(hero.p.getEyePosition().add(0, .4, 5)); hero.release(ALL); });
        hero.finish(60, () -> hero.ok(foe.position().distanceTo(at[0]) > 2.5 && Captives.of(foe) == null, "and thrown: " + foe.position().distanceTo(at[0])));
    }

    /** Their own fist: everyone copying them strikes too, from the pack's one hand. */
    @GameTest(template = "rewind_empty", batch = "dup.swing", timeoutTicks = 120)
    public static void theirSwingIsEverybodys(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(0, 2, true);
        hero.check(() -> { DupFixtures.out(hero, 2); for (One o : s(hero).ones()) o.told(Job.FOE, foe, foe.position()); });
        hero.after(30, () -> { foe.invulnerableTime = 0; hero.look(Casts.centre(foe)); hero.p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD)); hero.p.attack(foe); });
        hero.finish(36, () -> {
            // (A test's player never ticks, so its arm is never ready again: a fifth of a blow, for each of them.)
            float one = (float) hero.p.getAttributeValue(Attributes.ATTACK_DAMAGE) * .2F;
            hero.ok(hurt(foe) >= one * 1.4, "More than one of them did that: " + hurt(foe) + " against " + one + "; " + all(hero));
            hero.ok(hero.p.getMainHandItem().getDamageValue() <= 3, "One sword, worn by each blow: " + hero.p.getMainHandItem().getDamageValue());
        });
    }

    // ---- Which one they are in

    /** Two change places: bodies, hearts and blood; and nothing else in the world has moved. */
    @GameTest(template = "rewind_empty", batch = "dup.change", timeoutTicks = 120)
    public static void theyChangeWhichOneTheyAreIn(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Vec3[] at = new Vec3[2];
        double[] hearts = new double[2];
        hero.check(() -> DupFixtures.out(hero, 1));
        hero.after(12, () -> {
            One o = s(hero).ones().getFirst();
            o.told(Job.SPOT, null, hero.p.position().add(3, 0, 3));
        });
        hero.after(50, () -> {
            One o = s(hero).ones().getFirst();
            o.body.hurt(hero.p.damageSources().generic(), 4);
            o.body.addEffect(new MobEffectInstance(MobEffects.POISON, 200));
            at[0] = hero.p.position(); at[1] = o.at(); hearts[0] = s(hero).own(); hearts[1] = o.hearts;
            hero.ok(at[0].distanceTo(at[1]) > 2.5, "It went where it was sent: " + all(hero));
            hero.look(o.centre()); tap(hero, CHANGE);
        });
        hero.finish(58, () -> {
            One o = s(hero).ones().getFirst();
            hero.ok(hero.p.position().distanceTo(at[1]) < .4 && o.at().distanceTo(at[0]) < 1.2, "They are there, and it is here: " + hero.p.position() + ", " + all(hero));
            hero.ok(Math.abs(s(hero).own() - hearts[1]) < 1.6 && Math.abs(o.hearts - hearts[0]) < .6, "with its hearts, and it with theirs: " + all(hero));
            hero.ok(hero.p.hasEffect(MobEffects.POISON) && !o.body.hasEffect(MobEffects.POISON), "and what was in its blood is in theirs");
            whole(hero, "Changed");
        });
    }

    /** Falling: be the one on the ground. */
    @GameTest(template = "rewind_empty", batch = "dup.land", timeoutTicks = 60)
    public static void theOneOnTheGroundNeverFell(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Vec3 stood = hero.p.position();
        hero.check(() -> { DupFixtures.out(hero, 1); s(hero).ones().getFirst().told(Job.SIT, null, null); hero.lift(9); hero.p.fallDistance = 12; tap(hero, CHANGE); });
        hero.finish(8, () -> hero.ok(Math.abs(hero.p.getY() - stood.y) < 1 && s(hero).count() == 1 && hero.p.fallDistance == 0 && hero.p.getHealth() == hero.p.getMaxHealth(), "On the ground, one of them, and unhurt: " + hero.p.position() + ", " + all(hero)));
    }

    // ---- Being sent

    /** A lever is held for as long as it stays, whatever their own hands do; and let go when it is called. */
    @GameTest(template = "rewind_empty", batch = "dup.lever", timeoutTicks = 260)
    public static void oneKeepsHoldOfALever(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        BlockPos wall = hero.p.blockPosition().offset(0, 1, 5), lever = wall.north();
        Runnable tidy = () -> { h.getLevel().setBlockAndUpdate(lever, Blocks.AIR.defaultBlockState()); h.getLevel().setBlockAndUpdate(wall, Blocks.AIR.defaultBlockState()); };
        hero.check(() -> {
            h.getLevel().setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
            h.getLevel().setBlockAndUpdate(lever, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACING, Direction.NORTH));
            hero.look(Vec3.atCenterOf(lever).add(0, 0, .3)); hold(hero, STEP);
        });
        hero.after(12, () -> hero.release(STEP));
        hero.after(80, () -> {
            hero.ok(s(hero).count() == 2 && s(hero).ones().getFirst().job == Job.HOLD, "It was sent to hold something: " + all(hero) + ", " + hero.told);
            hero.ok(h.getLevel().getBlockState(lever).getValue(LeverBlock.POWERED), "and has: " + all(hero));
            hero.p.swing(InteractionHand.MAIN_HAND);
        });
        hero.after(100, () -> { hero.ok(h.getLevel().getBlockState(lever).getValue(LeverBlock.POWERED), "Their own hand isn't its hand"); tap(hero, FOLD); });
        hero.finish(120, () -> { boolean on = h.getLevel().getBlockState(lever).getValue(LeverBlock.POWERED); tidy.run(); hero.ok(!on, "Gone, and the lever is back"); });
    }

    /** Sat quite still, it is nothing to a monster. */
    @GameTest(template = "rewind_empty", batch = "dup.sit", timeoutTicks = 120)
    public static void nothingHuntsOneThatSits(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(3, 5, false);
        hero.check(() -> { hero.p.setShiftKeyDown(true); tap(hero, STEP); });
        hero.finish(20, () -> {
            One o = s(hero).ones().getFirst();
            hero.ok(o.job == Job.SIT, "It was left here: " + o.job);
            foe.setTarget(o.body); hero.ok(foe.getTarget() != o.body, "Nothing is after it");
            o.told(Job.FOLLOW, null, null); foe.setTarget(o.body); hero.ok(foe.getTarget() == o.body, "until it gets up");
        });
    }

    // ---- Scatter

    /** Its hearts are spent, and each foe it knocks down gives one back; never more than were spent. */
    @GameTest(template = "rewind_empty", batch = "dup.scatter", timeoutTicks = 160)
    public static void aRingCostsWhatItIsMadeOf(GameTestHelper h) {
        NewHero hero = hero(h, 20);
        Pillager foe = hero.foe(1, 4.5, true), far = hero.foe(-7, 9, true);
        double[] had = {0, 0};
        hero.check(() -> { DupFixtures.out(hero, 1); s(hero).ones().getFirst().told(Job.SPOT, null, hero.p.position().add(0, 0, 3)); });
        hero.after(40, () -> { had[0] = hero.p.getHealth(); had[1] = s(hero).ones().getFirst().hearts; hero.look(s(hero).ones().getFirst().centre()); tap(hero, SCATTER); });
        hero.finish(62, () -> {
            hero.ok(s(hero).count() == 1, "That one is spent: " + all(hero));
            hero.ok(hurt(foe) > 5 && hurt(far) == 0, "and whoever it reached is hurt: " + hurt(foe) + ", " + hurt(far));
            hero.ok(Math.abs(had[0] - had[1] + 2 - hero.p.getHealth()) < 1.1, "What it had, less a heart for the one it knocked down: " + had[1] + ", " + had[0] + " to " + hero.p.getHealth());
        });
    }

    // ---- One pack

    /** Light Work places from the one stack there is, and stops when it is empty. */
    @GameTest(template = "rewind_empty", batch = "dup.pack", timeoutTicks = 120)
    public static void nothingInThePackIsEverTwo(GameTestHelper h) {
        NewHero hero = hero(h, 20, "light_work");
        BlockPos foot = hero.p.blockPosition().offset(0, -1, 2);
        Set<BlockPos> set = new HashSet<>();
        hero.check(() -> {
            DupFixtures.out(hero, 3);
            for (int x = -4; x <= 4; x++) h.getLevel().setBlockAndUpdate(foot.offset(x, 0, 0), Blocks.STONE.defaultBlockState());
            hero.p.getInventory().clearContent();
            hero.p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.OAK_PLANKS, 3));
        });
        hero.after(12, () -> {
            ItemStack held = hero.p.getMainHandItem();
            held.useOn(new UseOnContext(hero.p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(foot).add(0, .5, 0), Direction.UP, foot, false)));
        });
        hero.finish(24, () -> {
            for (BlockPos at : BlockPos.betweenClosed(foot.offset(-5, 0, -3), foot.offset(5, 3, 3))) if (h.getLevel().getBlockState(at).is(Blocks.OAK_PLANKS)) set.add(at.immutable());
            int left = hero.p.getInventory().countItem(Items.OAK_PLANKS);
            int put = set.size();
            for (BlockPos at : set) h.getLevel().setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
            for (int x = -4; x <= 4; x++) h.getLevel().setBlockAndUpdate(foot.offset(x, 0, 0), Blocks.AIR.defaultBlockState());
            hero.ok(put + left == 3 && put >= 2, "Three planks are three planks, wherever they are: " + put + " set, " + left + " left; " + all(hero));
        });
    }

    /** An arrow for every bow, out of the one quiver; none when it is empty; and none of them can be picked up twice. */
    @GameTest(template = "rewind_empty", batch = "dup.arrows", timeoutTicks = 120)
    public static void everyBowTakesAnArrowFromTheSameQuiver(GameTestHelper h) {
        NewHero hero = hero(h, 20, "firing_line");
        hero.check(() -> { DupFixtures.out(hero, 3); hero.p.getInventory().clearContent(); hero.p.getInventory().add(new ItemStack(Items.ARROW, 1)); });
        hero.after(12, () -> {
            hero.look(hero.p.getEyePosition().add(0, .2, 6));
            Arrow arrow = new Arrow(h.getLevel(), hero.p, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
            arrow.pickup = Arrow.Pickup.ALLOWED;
            arrow.shootFromRotation(hero.p, hero.p.getXRot(), hero.p.getYRot(), 0, 2, 0);
            hero.add(arrow);
        });
        hero.finish(16, () -> {
            int out = h.getLevel().getEntitiesOfClass(Arrow.class, hero.p.getBoundingBox().inflate(30), a -> a.getOwner() == hero.p).size();
            int left = hero.p.getInventory().countItem(Items.ARROW);
            for (Arrow a : h.getLevel().getEntitiesOfClass(Arrow.class, hero.p.getBoundingBox().inflate(30), a -> a.getOwner() == hero.p)) a.discard();
            hero.ok(out == 2 && left == 0, "One quiver with one arrow in it is one more arrow: " + out + " out, " + left + " left");
        });
    }

    /** A full pack, a body that falls, and leaving the game: nothing drops, nothing is left behind, nothing is lost. */
    @GameTest(template = "rewind_empty", batch = "dup.leave", timeoutTicks = 120)
    public static void nothingIsLeftBehind(GameTestHelper h) {
        NewHero hero = hero(h, 20);
        List<LivingEntity> bodies = new java.util.ArrayList<>();
        hero.check(() -> {
            for (int i = 0; i < 36; i++) hero.p.getInventory().setItem(i, new ItemStack(Items.DIAMOND, 64));
            DupFixtures.out(hero, 3);
            for (One o : s(hero).ones()) bodies.add(o.body);
        });
        hero.after(12, () -> {
            bodies.getFirst().hurt(hero.p.damageSources().magic(), 100);
            hero.ok(s(hero).count() == 3, "One of them has fallen: " + all(hero));
        });
        hero.after(16, () -> {
            float had = hero.p.getHealth();
            Casts.forget(hero.p);
            hero.ok(hero.p.getHealth() == had, "Leaving costs nothing");
            for (LivingEntity b : bodies) hero.ok(b.isRemoved(), "and nobody is left standing: " + b);
        });
        hero.finish(20, () -> {
            hero.ok(h.getLevel().getEntitiesOfClass(ItemEntity.class, hero.p.getBoundingBox().inflate(20)).isEmpty(), "Nothing dropped");
            hero.ok(hero.p.getInventory().countItem(Items.DIAMOND) == 36 * 64, "and one pack: " + hero.p.getInventory().countItem(Items.DIAMOND));
        });
    }

    // ---- Full House

    /** Sixteen of them, none with a heart; a blow finds one of those; and after it, there isn't room. */
    @GameTest(template = "rewind_empty", batch = "dup.house", timeoutTicks = 500)
    public static void aFullHouseAndWhatItCosts(GameTestHelper h) {
        NewHero hero = hero(h, 30);
        Pillager foe = hero.foe(0, 2.4, true);
        hero.check(() -> { FullHouse.boost(hero.p); hero.ok(FullHouse.HOUSE.ready(hero.p), "Fixture: the pages stand open"); hold(hero, STEP); hero.press(ALL); hero.ok(FullHouse.HOUSE.surging(hero.p), "Both at once, and they are all out"); });
        hero.after(2, () -> { hero.release(STEP); hero.release(ALL); });
        hero.after(48, () -> {
            hero.ok(FullHouse.extras(hero.p) + s(hero).count() == CROWD, "Up to sixteen: " + FullHouse.extras(hero.p) + " and " + s(hero).count());
            hero.ok(hero.p.getHealth() == hero.p.getMaxHealth(), "and not a heart thinner");
            whole(hero, "A full house");
            hero.ok(FullHouse.crowd(hero.p, foe) > 4, "Most of them can reach it: " + FullHouse.crowd(hero.p, foe));
        });
        hero.after(170, () -> { hero.ok(FullHouse.HOUSE.surging(hero.p), "Past eight seconds they are still out, and it costs"); hold(hero, STEP); hero.press(ALL); hero.ok(!FullHouse.HOUSE.surging(hero.p) && FullHouse.HOUSE.spent(hero.p), "sent home, there isn't room"); hero.release(STEP); hero.release(ALL); });
        hero.after(176, () -> { hero.ready(); hero.press(STEP); hero.release(STEP); });
        hero.after(182, () -> hero.ok(s(hero).count() == 1 && hero.told.contains("beside yourself"), "Beside themselves, nobody steps out: " + all(hero) + ", " + hero.told));
        hero.finish(290, () -> hero.ok(!FullHouse.HOUSE.spent(hero.p) && !DuplicationService.flagged(hero.p, DuplicationService.BESIDE_YOURSELF), "and then they are one again"));
    }

    // ---- The tree

    /** Better Half: two, and both have all of it, and what one loses both lose. */
    @GameTest(template = "rewind_empty", batch = "dup.half", timeoutTicks = 120)
    public static void betterHalfHasAllOfIt(GameTestHelper h) {
        NewHero hero = hero(h, 30, "better_half");
        Pillager foe = hero.foe(0, 7, true);
        hero.check(() -> { DupFixtures.out(hero, 1); hero.ok(s(hero).limit() == 2, "Only ever two: " + s(hero).limit()); });
        hero.finish(12, () -> {
            float had = hero.p.getHealth();
            s(hero).ones().getFirst().body.hurt(hero.p.damageSources().mobAttack(foe), 5);
            hero.ok(hero.p.getHealth() < had && s(hero).count() == 2, "It bleeds, they bleed: " + had + " to " + hero.p.getHealth());
        });
    }

    /** Shared Out: a heavy blow to one of them is a light one to all of them. */
    @GameTest(template = "rewind_empty", batch = "dup.sharedout", timeoutTicks = 120)
    public static void aHeavyBlowIsShared(GameTestHelper h) {
        NewHero hero = hero(h, 20, "shared_out");
        Pillager foe = hero.foe(0, 7, true);
        hero.check(() -> DupFixtures.out(hero, 3));
        hero.finish(12, () -> {
            float had = hero.p.getHealth();
            One o = s(hero).ones().getFirst();
            double was = o.hearts;
            o.body.hurt(hero.p.damageSources().mobAttack(foe), 8);
            hero.ok(s(hero).count() == 4 && was - o.hearts < 3, "Nobody has all of it: " + (was - o.hearts) + ", " + all(hero));
            hero.ok(Math.abs(had - hero.p.getHealth() - 8) < 1, "and all of it is taken: " + had + " to " + hero.p.getHealth());
            whole(hero, "Shared out");
        });
    }

    /** Take It for You: what is meant for a friend lands on one of theirs. */
    @GameTest(template = "rewind_empty", batch = "dup.takeit", timeoutTicks = 200)
    public static void oneStepsInFrontOfAFriend(GameTestHelper h) {
        NewHero hero = hero(h, 20, "take_it"), friend = new NewHero(h, NewPowers.SHADE, 5, true);
        Pillager foe = hero.foe(-2, 7, true);
        hero.check(() -> { friend.p.setPos(hero.p.position().add(-2, 0, 3)); hero.ally(friend); hero.look(friend.p.position().add(0, 1, 0)); tap(hero, "duplication_take_it"); });
        hero.finish(30, () -> {
            float had = friend.p.getHealth(), mine = hero.p.getHealth();
            friend.p.invulnerableTime = 0;
            friend.p.hurt(friend.p.damageSources().mobAttack(foe), 4);
            boolean spared = friend.p.getHealth() == had, took = hero.p.getHealth() < mine;
            friend.clean();
            hero.ok(spared && took, "The friend is untouched, and they aren't: " + spared + ", " + mine + " to " + hero.p.getHealth());
        });
    }

    /** Shield Wall: nothing past it from the front; anything from behind. */
    @GameTest(template = "rewind_empty", batch = "dup.wall", timeoutTicks = 120)
    public static void nothingGetsPastTheWallFromTheFront(GameTestHelper h) {
        NewHero hero = hero(h, 20, "shield_wall");
        Pillager ahead = hero.foe(0, 5, true), behind = hero.foe(0, -4, true);
        hero.check(() -> { hero.look(Casts.centre(ahead)); tap(hero, "duplication_shield_wall"); });
        hero.finish(20, () -> {
            float had = hero.p.getHealth();
            hero.p.invulnerableTime = 0; hero.p.hurt(hero.p.damageSources().mobAttack(ahead), 5);
            hero.ok(hero.p.getHealth() == had, "From the front: " + hero.p.getHealth());
            hero.p.invulnerableTime = 0; hero.p.hurt(hero.p.damageSources().mobAttack(behind), 5);
            hero.ok(hero.p.getHealth() < had, "from behind: " + hero.p.getHealth());
        });
    }

    /** The bodies there may be is the server's to say, and is shared fairly between whoever has some. */
    @GameTest(template = "rewind_empty", batch = "dup.many", timeoutTicks = 60)
    public static void theServerSaysHowMany(GameTestHelper h) {
        NewHero hero = hero(h, 30), other = hero(h, 30);
        var most = com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON.duplicationMostBodies;
        int was = most.get();
        try {
            hero.ok(s(hero).limit() == 5, "Five at Level 30: " + s(hero).limit());
            most.set(5);
            DupFixtures.out(other, 2);
            hero.ok(s(hero).limit() < 5 && s(hero).limit() >= 2, "Fewer each when there are more of them, and never one: " + s(hero).limit());
        } finally { most.set(was); other.clean(); }
        hero.finish(1, () -> {});
    }

    // ---- Tag, the Supers, the signatures

    /** Tag: three blows, three of them, and the last one throws it. */
    @GameTest(template = "rewind_empty", batch = "dup.tag", timeoutTicks = 200)
    public static void everyBlowIsHandedOn(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(0, 1.8, true);
        float[] was = {0};
        for (int i = 0; i < 3; i++) { int k = i; hero.after(4 + i * 12, () -> { foe.setPos(hero.p.position().add(0, 0, 1.8)); hero.look(Casts.centre(foe)); hero.ready(); hero.ok(TagStyle.STYLE.strike(hero.p) > 0, "Blow " + k + " is thrown: " + hero.told); }); }
        hero.finish(44, () -> hero.ok(hurt(foe) > 3, "and all three land: " + hurt(foe)));
    }

    /** The console sends everyone out, readies the house, says so, and folds everybody home. */
    @GameTest(template = "rewind_empty", batch = "dup.reset", timeoutTicks = 100)
    public static void theConsoleSendsAndFolds(GameTestHelper h) {
        NewHero hero = hero(h, 30);
        hero.check(() -> {
            String said = DuplicationAdmin.start(hero.p, 0);
            hero.ok(s(hero).count() == 5 && said.startsWith("4 more"), "Everyone out: " + said);
            hero.ok(DuplicationAdmin.active() && DuplicationAdmin.status().contains("1 player(s) with 4"), "and it says so: " + DuplicationAdmin.status());
            hero.ok(DuplicationAdmin.start(hero.p, 1).contains("ready") && FullHouse.HOUSE.ready(hero.p), "Full House ready");
            hero.ok(AdminEvents.describe(h.getLevel().getServer(), hero.p).stream().anyMatch(e -> e.id().equals("selves") && e.active()), "On the console");
            DuplicationAdmin.reset(h.getLevel().getServer());
            hero.ok(Selves.known(hero.p) == null || s(hero).count() == 1, "and home again");
        });
        hero.finish(2, () -> hero.ok(hero.p.getHealth() == hero.p.getMaxHealth(), "with every heart"));
    }

    // ---- Someone at home

    /** Left at home, it is who they are when the last of them falls; and what they carried stays where they fell. */
    @GameTest(template = "rewind_empty", batch = "dup.athome", timeoutTicks = 200)
    public static void someoneAtHomeIsStillThem(GameTestHelper h) {
        NewHero hero = hero(h, 20, true);
        Vec3 home = hero.p.position();
        float[] had = {0};
        hero.check(() -> {
            had[0] = hero.p.getMaxHealth();
            hero.p.getInventory().clearContent();
            hero.ok(Homebody.leave(hero.p, null), "One is left here: " + hero.told);
            hero.ok(Homebody.has(hero.p) && hero.p.getMaxHealth() == had[0] - HOME_HEARTS, "with two of their hearts: " + hero.p.getMaxHealth());
            hero.p.getInventory().add(new ItemStack(Items.EMERALD, 5));
            hero.p.setPos(home.add(4, 0, 5));
        });
        hero.after(10, () -> { hero.p.invulnerableTime = 0; hero.p.hurt(hero.p.damageSources().magic(), 500); });
        hero.finish(20, () -> {
            boolean back = hero.p.isAlive() && hero.p.position().distanceTo(home) < 2;
            var dropped = h.getLevel().getEntitiesOfClass(ItemEntity.class, hero.p.getBoundingBox().inflate(16), e -> e.getItem().is(Items.EMERALD));
            int lying = dropped.stream().mapToInt(e -> e.getItem().getCount()).sum(), has = hero.p.getInventory().countItem(Items.EMERALD);
            dropped.forEach(ItemEntity::discard);
            Homebody.weigh(hero.p);
            boolean gone = !Homebody.has(hero.p) && hero.p.getMaxHealth() == had[0];
            Homebody.forget(hero.p, false);
            hero.ok(back, "They are the one at home: " + hero.p.position() + ", " + hero.p.getHealth());
            hero.ok(lying == 5 && has == 0, "and the pack is where they fell: " + lying + " there, " + has + " here");
            hero.ok(gone, "Nobody is at home now, and all their hearts are theirs: " + hero.p.getMaxHealth());
        });
    }

    // ---- Evolutions that take their time

    /** Heave: it goes up a long way, and they are all standing under it when it comes down. */
    @GameTest(template = "rewind_empty", batch = "dup.heave", timeoutTicks = 160)
    public static void whatIsHeavedUpComesDownOnThem(GameTestHelper h) {
        NewHero hero = hero(h, 20, "heave");
        Pillager foe = hero.foe(0, 2.4, false);
        double[] top = {0}, far = {0}, had = {0};
        boolean[] again = {false};
        // The arena has a lid six blocks up: there is a hole in it over the foe for as long as this takes, wide enough for wherever it
        // strolls to first (it has a mind of its own, and now and then it was heaved into the edge of a small one).
        List<BlockPos> lid = BlockPos.betweenClosedStream(foe.blockPosition().offset(-3, 3, -3), foe.blockPosition().offset(3, 9, 3)).map(BlockPos::immutable)
                .filter(at -> h.getLevel().getBlockState(at).is(Blocks.BARRIER)).toList();
        lid.forEach(at -> h.getLevel().setBlock(at, Blocks.AIR.defaultBlockState(), 2));
        hero.check(() -> { DupFixtures.out(hero, 2); foe.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400); foe.setHealth(400); });
        hero.after(12, () -> { hero.look(Casts.centre(foe)); tap(hero, ALL); });
        for (int t = 24; t < 110; t++) hero.after(t, () -> {
            double up = foe.getY() - hero.p.getY();
            top[0] = Math.max(top[0], up);
            if (up < 8 && had[0] == 0) return;
            if (had[0] == 0) had[0] = foe.getHealth();
            if (again[0] || foe.getHealth() >= had[0]) return;
            again[0] = true;
            for (One o : s(hero).ones()) far[0] = Math.max(far[0], o.at().distanceTo(new Vec3(foe.getX(), hero.p.getY(), foe.getZ())));
        });
        hero.finish(112, () -> {
            lid.forEach(at -> h.getLevel().setBlock(at, Blocks.BARRIER.defaultBlockState(), 2));
            hero.ok(top[0] > 15, "Up it goes: " + top[0]);
            hero.ok(again[0] && s(hero).ones().size() == 2, "and it is struck again as it lands: " + all(hero));
            hero.ok(far[0] < 3, "by all of them, standing under it: the furthest " + far[0] + " away");
        });
    }

    /** Mind Elsewhere: the one left behind goes on with the fight they were in. */
    @GameTest(template = "rewind_empty", batch = "dup.mind", timeoutTicks = 100)
    public static void theOneLeftGoesOnFighting(GameTestHelper h) {
        NewHero hero = hero(h, 20, "mind_elsewhere");
        Pillager foe = hero.foe(0, 1.8, true);
        float[] had = {0};
        hero.check(() -> { foe.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400); foe.setHealth(400); DupFixtures.posted(hero, hero.p.position().add(-4, 0, 6)); });
        hero.after(12, () -> hero.p.attack(foe));
        hero.after(16, () -> { hero.look(Selves.of(hero.p).ones().getFirst().centre()); tap(hero, CHANGE); });
        hero.after(24, () -> { had[0] = foe.getHealth(); hero.ok(s(hero).ones().getFirst().job == One.Job.CARRY_ON, "It has its orders: " + all(hero)); });
        hero.finish(70, () -> {
            hero.ok(hero.p.distanceTo(foe) > 3, "They are elsewhere: " + hero.p.distanceTo(foe));
            hero.ok(foe.getHealth() < had[0], "and the fight goes on without them: " + had[0] + " to " + foe.getHealth());
        });
    }

    /** Arm in Arm: nothing gets in, and what is shot at them stops at the arms. */
    @GameTest(template = "rewind_empty", batch = "dup.arms", timeoutTicks = 100)
    public static void aShotStopsAtTheRing(GameTestHelper h) {
        NewHero hero = hero(h, 20);
        Pillager foe = hero.foe(0, 6.5, true);
        Arrow[] shot = {null};
        double[] near = {99};
        hero.check(() -> hero.ok(Ultimates.start(new DuplicationUltimates.ArmInArm(hero.p, 3)), "They link arms"));
        hero.after(20, () -> {
            shot[0] = new Arrow(h.getLevel(), hero.p.getX(), hero.p.getY() + 1.3, hero.p.getZ() + 6, new ItemStack(Items.ARROW), null);
            shot[0].setOwner(foe); shot[0].setNoGravity(true); shot[0].setDeltaMovement(0, 0, -1.6);
            h.getLevel().addFreshEntity(shot[0]);
        });
        for (int t = 21; t < 40; t++) hero.after(t, () -> near[0] = Math.min(near[0], shot[0].position().subtract(hero.p.position()).horizontalDistance()));
        hero.finish(40, () -> {
            boolean gone = shot[0].isRemoved();
            shot[0].discard();
            hero.ok(gone && near[0] > ARMS_WIDE - .5, "It stops at the ring: " + near[0] + " of " + ARMS_WIDE);
            hero.ok(hero.p.getHealth() == hero.p.getMaxHealth(), "and nobody is hurt by it: " + hero.p.getHealth());
        });
    }

    // ---- What it does with the others

    /** Hidden techniques are found by doing them. */
    @GameTest(template = "rewind_empty", batch = "dup.five", timeoutTicks = 60)
    public static void aHighFiveIsFound(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        hero.check(() -> { DupFixtures.out(hero, 1); hero.p.setHealth(hero.p.getHealth() - 6); hero.p.getInventory().clearContent(); hero.p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY); });
        double[] had = {0};
        hero.after(12, () -> { had[0] = hero.p.getHealth(); hero.ok(HiddenSelves.touched(hero.p, s(hero).ones().getFirst()), "A hand held out is met"); });
        hero.finish(20, () -> {
            hero.ok(Techniques.found(hero.p, NewPowers.DUPLICATION, "high_five"), "and found");
            hero.ok(hero.p.getHealth() >= had[0] + 1.9, "and they both feel better: " + had[0] + " to " + hero.p.getHealth());
            whole(hero, "Clapped");
        });
    }
}
