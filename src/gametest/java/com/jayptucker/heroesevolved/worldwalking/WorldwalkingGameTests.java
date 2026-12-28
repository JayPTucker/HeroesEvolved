package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.cutscene.ChapterTitles;
import com.jayptucker.heroesevolved.cutscene.CutsceneGuard;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.newworld.NewWorldData;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

import static com.jayptucker.heroesevolved.newpower.NewHero.hurt;
import static com.jayptucker.heroesevolved.worldwalking.Shards.SHARDS;
import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.*;

/**
 * What Worldwalking does, on the ticks it is drawn doing it: a cut and the seam it leaves, shards sent out, worn, cracked
 * and broken, seams that let things through, a body in pieces, an exile, ground borrowed and given back, a walk in the old
 * land, the heart, the broken blade and its doors, who carries the shards, and what other powers do to a seam.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class WorldwalkingGameTests {
    private static final String CUT = "worldwalking_drawing_cut", STEP = "worldwalking_step_aside", SHEATHE = "worldwalking_sheathe", EXILE = "worldwalking_exile", GROUND = "worldwalking_borrowed_ground";

    private static NewHero hero(GameTestHelper h, int level, String... nodes) {
        String[] ids = new String[nodes.length];
        for (int i = 0; i < nodes.length; i++) ids[i] = "worldwalking_" + nodes[i];
        NewHero hero = new NewHero(h, NewPowers.WORLDWALKING, level, ids);
        SHARDS.fill(hero.p);
        // The heart keeps out of every test but its own.
        Heartbeat.next(hero.p, 100_000);
        return hero;
    }
    private static void tap(NewHero hero, String move) { hero.ok(hero.press(move) == AbilityUseResult.SUCCESS, move + " casts"); hero.release(move); }
    private static Seams.Seam hang(NewHero hero, double x, double y, double z) { return Seams.open(hero.p, hero.p.position().add(x, y, z), new Vec3(0, 1, 0), THROWN_LENGTH, WIDEST, false, SHARDS.send(hero.p), SEAM_TICKS); }

    // ---- The blade and its shards

    /** The cut lands on the tick the blade passes; its shard stays behind and holds a seam open; sheathed, it comes home through whoever is in the way. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.cut", timeoutTicks = 120)
    public static void aCutLeavesASeamAndSheathingBringsItsShardHome(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(0, 2.4, true);
        float[] cut = new float[1];
        hero.check(() -> { hero.ok(SHARDS.home(hero.p) == 3 && SHARDS.count(hero.p) == 3, "Three shards at Level 5"); tap(hero, CUT); });
        hero.after(1, () -> hero.ok(hurt(foe) == 0, "The blade hasn't reached them yet"));
        hero.after(CUT_AT + 1, () -> { cut[0] = hurt(foe); hero.ok(cut[0] >= 4, "Cut as it passes: " + cut[0]); });
        hero.after(CUT_OPENS + 3, () -> hero.ok(Seams.of(hero.p).size() == 1 && SHARDS.home(hero.p) == 2, "One seam, held by one shard: " + Seams.of(hero.p).size() + ", " + SHARDS.home(hero.p) + " home"));
        hero.after(30, () -> { foe.setPos(hero.p.position().add(0, 0, 1)); tap(hero, SHEATHE); });
        hero.finish(30 + HOME_TICKS + 12, () -> {
            hero.ok(SHARDS.home(hero.p) == 3 && Seams.of(hero.p).isEmpty(), "Every shard is home and the seam is shut");
            hero.ok(hurt(foe) > cut[0] + 1, "It cut them on its way home: " + cut[0] + " to " + hurt(foe));
        });
    }

    /** Sent out again before it has rested, a shard cracks; kept home, it mends; every one cracked, the next cut breaks them all. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.cracks", timeoutTicks = 320)
    public static void aHurriedShardCracksAndRestMendsIt(GameTestHelper h) {
        NewHero hero = hero(h, 5), breaks = hero(h, 5);
        breaks.p.setPos(breaks.at(9, 2, 9));
        Pillager near = breaks.foe(0, 2, true);
        hero.check(() -> {
            int shard = SHARDS.send(hero.p);
            hero.ok(shard >= 0 && SHARDS.cracked(hero.p) == 0, "The first cut costs nothing");
            SHARDS.home(hero.p, shard);
            for (int i = 0; i < 2; i++) SHARDS.home(hero.p, SHARDS.send(hero.p));
            hero.ok(SHARDS.cracked(hero.p) == 0, "Nor the other two: each is rested");
            SHARDS.home(hero.p, SHARDS.send(hero.p));
            hero.ok(SHARDS.cracked(hero.p) == 1, "The fourth in a row is one that hasn't rested: " + SHARDS.cracked(hero.p));
            SHARDS.crackAll(breaks.p);
            hero.ok(SHARDS.ready(breaks.p), "All cracked is Shatterpoint's to take");
            breaks.ok(breaks.press(CUT) == AbilityUseResult.SUCCESS, "The cut is made"); breaks.release(CUT);
        });
        hero.after(CUT_OPENS + 6, () -> {
            hero.ok(SHARDS.spent(breaks.p), "and they break");
            hero.ok(hurt(near) > 5, "in everyone's face: " + hurt(near));
            breaks.ready();
            hero.ok(breaks.press(CUT) != AbilityUseResult.SUCCESS, "In pieces, nothing can be cut");
        });
        hero.after(Shards.MEND + 12, () -> hero.ok(SHARDS.cracked(hero.p) == 0, "Rest closed the crack"));
        hero.finish(Shards.BROKEN + CUT_OPENS + 14, () -> {
            hero.ok(!SHARDS.spent(breaks.p) && SHARDS.home(breaks.p) == 3, "The pieces are back");
            breaks.clean();
        });
    }

    /** The hilt they came off, anywhere on a Worldwalker, mends them twice as fast (docs/relics-and-dungeons.md). */
    @GameTest(template = "rewind_empty", batch = "worldwalking.hilt.mends", timeoutTicks = 160)
    public static void theHiltMendsTwiceAsFast(GameTestHelper h) {
        NewHero hero = hero(h, 5), without = hero(h, 5);
        hero.check(() -> {
            hero.p.getInventory().setItem(20, new net.minecraft.world.item.ItemStack(com.jayptucker.heroesevolved.registry.ModItems.HIRO_SWORD_SHARDS.get()));
            SHARDS.crackAll(hero.p);
            SHARDS.crackAll(without.p);
        });
        hero.finish(Shards.MEND + 12, () -> {
            hero.ok(SHARDS.cracked(without.p) == 2, "One mended in that time without it: " + SHARDS.cracked(without.p) + " left");
            hero.ok(SHARDS.cracked(hero.p) == 1, "and two with it: " + SHARDS.cracked(hero.p) + " left");
            without.clean();
        });
    }

    /** Drawing Cut and Step Aside together with every shard cracked: cuts that cost no shard and crack nothing, then the break without the harm. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.shatterpoint", timeoutTicks = 300)
    public static void shatterpointCutsForFreeThenBreaks(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        hero.check(() -> {
            SHARDS.crackAll(hero.p);
            hero.press(CUT); hero.press(STEP);
            hero.ok(SHARDS.surging(hero.p), "Both keys break them on purpose");
            hero.release(CUT); hero.release(STEP);
            for (int i = 0; i < 12; i++) hero.ok(SHARDS.send(hero.p) == Shards.FREE, "Every cut is free");
            hero.ok(SHARDS.home(hero.p) == 5, "Nothing left the body");
        });
        hero.after(20, () -> { hero.ready(); hero.press(CUT); hero.press(STEP); hero.release(CUT); hero.release(STEP); });
        hero.finish(26, () -> {
            hero.ok(!SHARDS.surging(hero.p) && SHARDS.spent(hero.p), "Both again end it, and the shards are spent");
            hero.ok(hero.p.getHealth() == hero.p.getMaxHealth(), "It never hurts the bearer: " + hero.p.getHealth());
        });
    }

    /** More shards as the power grows. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.shards")
    public static void theBladeGrowsWithThePower(GameTestHelper h) {
        int[][] want = {{1, 3}, {9, 3}, {10, 5}, {20, 7}, {30, 9}};
        for (int[] w : want) {
            NewHero hero = hero(h, w[0]);
            hero.check(() -> hero.ok(SHARDS.count(hero.p) == w[1] && SHARDS.home(hero.p) == w[1], "Level " + w[0] + ": " + SHARDS.count(hero.p) + " shards"));
            hero.clean();
        }
        h.succeed();
    }

    // ---- What goes through a seam

    /** A shot that flies into one of the bearer's seams comes out of the other with all its speed, at the foe they look for. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.through", timeoutTicks = 100)
    public static void aShotGoesInOneSeamAndOutOfTheOther(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(-4, 7, true);
        Seams.Seam in = hang(hero, 0, 1.5, 4), out = hang(hero, -4, 1.5, 3);
        hero.look(in.at());
        Arrow[] shot = new Arrow[1];
        hero.after(OPENS + 2, () -> {
            shot[0] = hero.arrow(hero.p, new Vec3(0, 1.5, 1), new Vec3(0, 0, 1.6));
            shot[0].setBaseDamage(4);
        });
        hero.finish(OPENS + 14, () -> {
            hero.ok(hurt(foe) > 0, "The arrow that went in ahead came out beside and struck: " + hurt(foe) + ", " + shot[0].position().subtract(hero.p.position()));
            hero.ok(com.jayptucker.heroesevolved.progression.EvolutionTrials.progress(hero.p, "worldwalking") == 1, "One thing sent through, for the Evolved trial");
        });
    }

    /** With no other to come out of, a foe's shot is swallowed; a friend's own shots aren't touched by a seam that is shut. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.swallow", timeoutTicks = 80)
    public static void aLoneSeamSwallowsAFoesShot(GameTestHelper h) {
        NewHero hero = hero(h, 10);
        Pillager foe = hero.foe(0, 9, true);
        Seams.Seam seam = hang(hero, 0, 1.5, 2);
        Arrow[] shot = new Arrow[1];
        hero.after(OPENS + 2, () -> shot[0] = hero.arrow(foe, new Vec3(0, 1.5, 6), new Vec3(0, 0, -1.4)));
        hero.finish(OPENS + 12, () -> {
            hero.ok(shot[0].isRemoved(), "It went into the old land: " + shot[0].position().subtract(hero.p.position()));
            hero.ok(hero.p.getHealth() == hero.p.getMaxHealth(), "and never reached them");
            hero.ok(!seam.shut, "The seam still stands");
        });
    }

    // ---- In pieces

    /** Between the press and coming back together a blow passes between the shards; they form up a step away. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.step", timeoutTicks = 60)
    public static void aBlowPassesBetweenThePieces(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Pillager foe = hero.foe(0, -2, true);
        Vec3 from = hero.p.position();
        // Nothing ticks a test's player, so where they were last would still say how they came here.
        hero.p.setOldPosAndRot();
        hero.check(() -> tap(hero, STEP));
        hero.after(2, () -> { hero.p.hurt(hero.p.damageSources().mobAttack(foe), 6); hero.ok(hero.p.getHealth() == hero.p.getMaxHealth(), "Nothing there to hit: " + hero.p.getHealth()); });
        hero.finish(SCATTER + 6, () -> {
            hero.ok(hero.p.position().distanceTo(from) > 2.5, "They came back together a step off: " + hero.p.position().distanceTo(from));
            hero.ok(!WorldwalkingService.flagged(hero.p, WorldwalkingService.PIECES), "in one piece");
        });
    }

    /** Looking at a seam, they come back together out of it. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.stepseam", timeoutTicks = 60)
    public static void theyStepOutOfTheSeamTheyLookAt(GameTestHelper h) {
        NewHero hero = hero(h, 5);
        Seams.Seam seam = hang(hero, 2, 1.3, 8);
        hero.after(OPENS + 2, () -> { hero.look(seam.at()); tap(hero, STEP); });
        hero.finish(OPENS + 14, () -> hero.ok(hero.p.position().multiply(1, 0, 1).distanceTo(seam.at().multiply(1, 0, 1)) < 1.8, "Out of the seam: " + hero.p.position().distanceTo(seam.at())));
    }

    /** Short Fall, Held Together and Unbroken: what coming apart saves a body from. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.saved", timeoutTicks = 100)
    public static void comingApartSavesTheBody(GameTestHelper h) {
        NewHero falls = hero(h, 5), dies = hero(h, 20, "held_together"), keeps = hero(h, 30, "unbroken");
        dies.p.setPos(dies.at(9, 2, 9)); keeps.p.setPos(keeps.at(2, 2, 9));
        WalkerData.get(h.getLevel().getServer()).of(keeps.p.getUUID()).unbroken = -1;
        falls.check(() -> {
            WorldwalkingService.flag(falls.p, WorldwalkingService.PIECES, true);
            falls.p.causeFallDamage(20, 1, falls.p.damageSources().fall());
            falls.ok(falls.p.getHealth() == falls.p.getMaxHealth(), "Short Fall: " + falls.p.getHealth());
            WorldwalkingService.flag(falls.p, WorldwalkingService.PIECES, false);
            falls.p.causeFallDamage(12, 1, falls.p.damageSources().fall());
            falls.ok(falls.p.getHealth() < falls.p.getMaxHealth(), "In one piece it hurts");
            dies.p.hurt(dies.p.damageSources().generic(), 100);
            falls.ok(dies.p.isAlive() && dies.p.getHealth() > 0, "Held Together: they broke instead of dying");
            falls.ok(SHARDS.cracked(dies.p) == SHARDS.count(dies.p), "It cracked every shard");
            SHARDS.crackAll(keeps.p);
            tap(keeps, CUT);
        });
        falls.finish(CUT_OPENS + 6, () -> {
            falls.ok(!SHARDS.spent(keeps.p) && SHARDS.unbroken(keeps.p), "Unbroken: the cut that would break them mended them");
            dies.clean(); keeps.clean();
        });
    }

    // ---- The old land

    /** Through the glass they are neither struck nor striking; thrown out again they come from the seam looked at, hurt. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.exile", timeoutTicks = 140)
    public static void anExileIsHeldBehindTheGlassAndThrownOut(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(0, 2.2, false);
        float[] before = new float[1];
        hero.check(() -> tap(hero, EXILE));
        hero.after(FALL_IN + 3, () -> {
            hero.ok(Exile.is(foe) && Captives.is(foe, Captives.How.HUNG), "They fell in");
            before[0] = hurt(foe);
            foe.invulnerableTime = 0; foe.hurt(hero.p.damageSources().magic(), 20);
            hero.ok(hurt(foe) == before[0], "Nothing here touches them");
            hero.p.hurt(hero.p.damageSources().mobAttack(foe), 5);
            hero.ok(hero.p.getHealth() == hero.p.getMaxHealth(), "and they touch nothing");
        });
        Seams.Seam[] out = new Seams.Seam[1];
        hero.after(20, () -> { out[0] = hang(hero, -4, 2, 5); hero.look(out[0].at()); });
        hero.after(28, () -> { hero.ready(); hero.press(EXILE); hero.release(EXILE); });
        hero.finish(29, () -> {
            hero.ok(!Exile.is(foe) && foe.position().distanceTo(out[0].at()) < 3.5, "Out of the seam looked at: " + foe.position().distanceTo(out[0].at()));
            hero.ok(hurt(foe) > before[0], "and hurt: " + hurt(foe));
        });
    }

    /** Left alone, an exile comes back by itself. A boss never goes in. A creeper about to go off goes off over there. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.exiles", timeoutTicks = 160)
    public static void anExileEndsByItselfAndACreeperGoesOffOverThere(GameTestHelper h) {
        NewHero hero = hero(h, 12), other = hero(h, 12);
        other.p.setPos(other.at(9, 2, 9));
        Pillager foe = hero.foe(0, 2.2, true);
        var creeper = new Creeper(EntityType.CREEPER, h.getLevel());
        creeper.setNoAi(true); creeper.moveTo(other.p.getX(), other.p.getY(), other.p.getZ() + 2.2, 180, 0);
        other.add(creeper);
        BlockPos ground = creeper.blockPosition().below();
        var was = h.getLevel().getBlockState(ground);
        var boss = new net.minecraft.world.entity.boss.wither.WitherBoss(EntityType.WITHER, h.getLevel());
        boss.setNoAi(true); boss.moveTo(hero.p.getX() + 5, hero.p.getY(), hero.p.getZ() + 6, 0, 0);
        hero.add(boss);
        hero.check(() -> {
            hero.ok(Exile.enter(hero.p, foe, new Vec3(0, 0, 1)), "In they go");
            hero.ok(!Exile.enter(hero.p, boss, new Vec3(0, 0, 1)) && !Exile.is(boss), "A boss can't be held");
            creeper.setSwellDir(1);
            hero.ok(Exile.enter(other.p, creeper, new Vec3(0, 0, 1)), "A lit creeper can");
        });
        hero.after(20, () -> {
            hero.ok(creeper.isRemoved() && h.getLevel().getBlockState(ground).equals(was), "It went off over there: no crater here");
            hero.ok(other.p.getHealth() == other.p.getMaxHealth(), "and nobody was hurt");
        });
        hero.finish(EXILE_TICKS + 3, () -> { hero.ok(!Exile.is(foe) && foe.isAlive(), "The seam let them back"); other.clean(); });
    }

    /** Whether something stands at {@code at} that isn't the arena's own fence. */
    private static boolean raised(GameTestHelper h, BlockPos at) { var s = h.getLevel().getBlockState(at); return !s.isAir() && !s.is(net.minecraft.world.level.block.Blocks.BARRIER); }

    /** Ground comes up a block at a time, can't be kept, and is all gone when it goes. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.ground", timeoutTicks = 520)
    public static void borrowedGroundIsGivenBack(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        hero.look(hero.p.position().add(0, .2, 5));
        BlockPos from = hero.p.blockPosition().offset(-4, 0, 1), to = hero.p.blockPosition().offset(4, 5, 9);
        int[] up = new int[1];
        for (BlockPos at : BlockPos.betweenClosed(from.below(), to.atY(from.getY() - 1))) h.getLevel().setBlockAndUpdate(at, net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState());
        hero.check(() -> tap(hero, GROUND));
        hero.after(24, () -> {
            for (BlockPos at : BlockPos.betweenClosed(from, to)) if (raised(h, at)) up[0]++;
            hero.ok(up[0] >= 6, "A wall of it stands: " + up[0]);
            // What grass does under a solid block, sooner or later.
            for (BlockPos at : BlockPos.betweenClosed(from, to.atY(from.getY()))) if (raised(h, at)) h.getLevel().setBlockAndUpdate(at.below(), net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState());
            for (BlockPos at : BlockPos.betweenClosed(from, to)) if (raised(h, at)) { h.getLevel().destroyBlock(at, true); break; }
        });
        hero.after(27, () -> hero.ok(h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(hero.p.blockPosition()).inflate(10)).isEmpty(), "Nothing of it can be kept"));
        hero.finish(GROUND_TICKS + 40, () -> {
            for (BlockPos at : BlockPos.betweenClosed(from, to)) hero.ok(!raised(h, at), "It all went back: " + h.getLevel().getBlockState(at) + " at " + at);
            for (BlockPos at : BlockPos.betweenClosed(from.below(), to.atY(from.getY() - 1))) hero.ok(h.getLevel().getBlockState(at).is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK), "and the grass it stood on is grass: " + h.getLevel().getBlockState(at) + " at " + at);
        });
    }

    /** Held, they walk in the old land: nobody finds them there, nothing touches them, and each stretch of it cracks a shard. */
    /** A seam should look out over land: not into a cliff, nor off the edge of one. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.view", timeoutTicks = 60)
    public static void theOldLandIsLinedUpAwayFromCliffs(GameTestHelper h) {
        // Out on the plain: the arenas' own walls would be cliffs.
        BlockPos at = h.absolutePos(BlockPos.ZERO).offset(6000, 0, 6000);
        var level = h.getLevel();
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) level.getChunk((at.getX() >> 4) + x, (at.getZ() >> 4) + z);
        int ground = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX() + 14, at.getZ() + 14);
        double open = OldLand.cliffs(level, at.getX(), ground, at.getZ()), ledge = OldLand.cliffs(level, at.getX(), ground + 12, at.getZ()), pit = OldLand.cliffs(level, at.getX(), ground - 9, at.getZ());
        h.assertTrue(open < OldLand.POOR, "Open ground is good to look at: " + open);
        h.assertTrue(ledge > OldLand.POOR && pit > OldLand.POOR, "The edge of a cliff (" + ledge + ") and the foot of one (" + pit + ") are poor");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "worldwalking.walk", timeoutTicks = 1400)
    public static void aWalkInTheOldLand(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager foe = hero.foe(4, 6, false);
        hero.check(() -> OldLand.use(hero.p));
        Runnable[] wait = new Runnable[1];
        int[] waited = new int[1];
        wait[0] = () -> {
            if (OldLand.snapshot(hero.p, hero.p.blockPosition()) == null) {
                hero.ok(++waited[0] < 1200, "The old land here is found within a minute");
                // Chunks are made in real time and a test server ticks as fast as it can: this one keeps the game's own pace.
                try { Thread.sleep(25); } catch (InterruptedException stopped) { Thread.currentThread().interrupt(); }
                hero.after(1, wait[0]);
                return;
            }
            foe.setTarget(hero.p);
            hero.ok(hero.press(STEP) == AbilityUseResult.SUCCESS, "Held");
            hero.after(14, () -> {
                BlockPos feet = hero.p.blockPosition();
                hero.ok(Walk.walking(hero.p), "They walk in the old land: offset " + OldLand.offset(hero.p) + ", deep " + OldLand.deep(hero.p) + ", from below the feet up "
                        + OldLand.state(hero.p, feet.below()) + " " + OldLand.state(hero.p, feet) + " " + OldLand.state(hero.p, feet.above()) + " " + OldLand.state(hero.p, feet.above(2)));
                hero.ok(foe.getTarget() != hero.p, "Whoever hunted them has lost them");
                hero.p.hurt(hero.p.damageSources().mobAttack(foe), 6);
                hero.ok(hero.p.getHealth() == hero.p.getMaxHealth(), "Nothing touches them");
                hero.release(STEP);
            });
            hero.after(14 + 50, () -> hero.ok(Walk.walking(hero.p) && SHARDS.cracked(hero.p) >= 1, "Two seconds of it cracks a shard: " + SHARDS.cracked(hero.p)));
            hero.finish(14 + WALK_TICKS + 6, () -> {
                hero.ok(!Walk.walking(hero.p), "It ends by itself");
                hero.ok(h.getLevel().noCollision(hero.p), "with room to stand");
            });
        };
        hero.after(10, wait[0]);
    }

    // ---- The heart

    /** For half a second every foe near is held between two beats, and the bearer is not. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.heart", timeoutTicks = 80)
    public static void whenTheHeartSkipsFoesAreHeld(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        Pillager near = hero.foe(0, 3, false), far = hero.foe(0, BEAT_REACH + 5, false);
        hero.check(() -> Heartbeat.next(hero.p, 6));
        hero.after(9, () -> {
            hero.ok(Heartbeat.skipping(hero.p) && Heartbeat.frozen(near) && !Heartbeat.frozen(far), "Those near are held, those farther aren't");
            hero.ok(!Heartbeat.frozen(hero.p), "The bearer moves");
        });
        hero.finish(6 + BEAT_HOLDS + 8, () -> hero.ok(!Heartbeat.skipping(hero.p) && !Heartbeat.frozen(near), "Then it beats again"));
    }

    /** Its panes hung over a close-up at supper once: while the bearer watches a scene it only beats. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.heart.scene", timeoutTicks = 80)
    public static void theHeartNeverSkipsInAScene(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        ChapterTitles.Chapter title = ChapterTitles.Chapter.THREE;
        hero.check(() -> Heartbeat.next(hero.p, BEAT_WARNING + 1));
        hero.after(3, () -> {
            hero.ok(WorldwalkingService.flagged(hero.p, WorldwalkingService.LISTENING), "Its first slow beat is out: it is about to skip");
            ChapterTitles.begin(title, hero.p.serverLevel(), List.of(hero.p), 1, true, p -> {});
        });
        hero.after(4 + BEAT_WARNING, () -> {
            boolean watching = CutsceneGuard.watching(hero.p), skips = Heartbeat.skipping(hero.p), listens = WorldwalkingService.flagged(hero.p, WorldwalkingService.LISTENING);
            int wait = Heartbeat.wait(hero.p);
            ChapterTitles.end(title);
            Heartbeat.next(hero.p, 4);
            hero.ok(watching && !skips && !listens && wait > BEAT_WARNING, "It didn't in the scene, and isn't about to: " + watching + ", " + skips + ", " + listens + ", " + wait);
        });
        hero.finish(10 + BEAT_WARNING, () -> hero.ok(Heartbeat.skipping(hero.p), "Once the scene is over it skips as it did"));
    }

    // ---- The broken blade

    /** Their own hilt draws the pieces onto it from Level 20: every shard comes home for it, the five keys become its own, and they go back. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.sword", timeoutTicks = 160)
    public static void theBrokenBladeIsDrawnFromTheHeart(GameTestHelper h) {
        NewHero hero = hero(h, 20), young = hero(h, 19);
        young.p.setPos(young.at(9, 2, 9));
        Pillager foe = hero.foe(0, 5, true);
        hero.check(() -> {
            for (NewHero one : List.of(hero, young)) one.p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HIRO_SWORD_SHARDS.get()));
            hang(hero, 3, 1.5, 3);
            hero.ok(!BrokenBlade.use(young.p) && !BrokenBlade.drawn(young.p), "Level 19 can't");
            hero.ok(BrokenBlade.use(hero.p), "Level 20 draws it");
            hero.ok(hero.press(CUT) != AbilityUseResult.SUCCESS, "Not while it is coming out");
        });
        hero.after(DRAW_OUT + 3, () -> {
            hero.ok(BrokenBlade.drawn(hero.p) && SHARDS.full(hero.p), "On the hilt, every shard over it");
            hero.ready();
            hero.ok(hero.press(CUT) == AbilityUseResult.SUCCESS, "Its long cut"); hero.release(CUT);
        });
        hero.after(DRAW_OUT + HEAVY_AT + 6, () -> hero.ok(hurt(foe) > 6, "It reaches five blocks: " + hurt(foe)));
        hero.after(DRAW_OUT + 40, () -> { hero.ok(BrokenBlade.use(hero.p), "Used again"); });
        hero.finish(DRAW_OUT + 40 + PUT_BACK + 4, () -> { hero.ok(!BrokenBlade.drawn(hero.p), "it goes back into them"); young.clean(); });
    }

    /** A door to a waymark is walked through: whoever goes in comes out there. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.door", timeoutTicks = 200)
    public static void aDoorLeadsToAWaymark(GameTestHelper h) {
        NewHero hero = hero(h, 20);
        WalkerData data = WalkerData.get(h.getLevel().getServer());
        BlockPos there = hero.p.blockPosition().offset(3, 0, 8);
        Pillager through = hero.foe(-3, 3.2, true);
        hero.check(() -> {
            data.of(hero.p.getUUID()).marks.clear();
            data.mark(hero.p.getUUID(), h.getLevel().dimension(), there, net.minecraft.resources.ResourceLocation.withDefaultNamespace("plains"), 1);
            hero.ok(Doors.choices(hero.p).stream().noneMatch(c -> c.key().startsWith("mark:")), "A mark in sight is a walk, not a journey");
            BlockPos far = there.offset(0, 0, 40);
            data.mark(hero.p.getUUID(), h.getLevel().dimension(), far, net.minecraft.resources.ResourceLocation.withDefaultNamespace("plains"), 1);
            Doors.Choice offered = Doors.choices(hero.p).stream().filter(c -> c.key().startsWith("mark:")).findFirst().orElse(null);
            hero.ok(offered != null && offered.at().equals(far), "A far one is one of the ways to go");
            Doors.Choice choice = new Doors.Choice(offered.key(), offered.name(), offered.level(), there, offered.colour(), 0);
            hero.ok(Doors.open(hero.p, choice, hero.p.position().add(-3, 1.5, 4), new Vec3(0, 1, 0), DOOR_LENGTH, DOOR_WIDTH, DOOR_TICKS) && Doors.any(hero.p), "The door is cut");
        });
        for (int i = 0; i < 14; i++) { int at = 24 + i; hero.after(at, () -> { if (through.position().distanceTo(Vec3.atBottomCenterOf(there)) > 4) through.setPos(through.position().add(0, 0, .16)); }); }
        hero.finish(60, () -> {
            Vec3 at = through.position();
            data.forget(hero.p.getUUID());
            hero.ok(at.distanceTo(Vec3.atBottomCenterOf(there)) < 4, "They came out by the mark: " + at.subtract(Vec3.atBottomCenterOf(there)));
        });
    }

    /** Their points stand as long as the power is theirs: gone to somebody else, nobody could pull them up again. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.marks", timeoutTicks = 60)
    public static void waymarksGoWithThePower(GameTestHelper h) {
        NewHero hero = hero(h, 20);
        hero.finish(4, () -> {
            var server = h.getLevel().getServer();
            var abilities = com.jayptucker.heroesevolved.data.ModDataAttachments.PLAYER_ABILITIES;
            var own = hero.p.getData(abilities);
            hero.ok(Waymarks.stand(server, hero.p.getUUID(), hero.p), "The bearer's stand");
            hero.p.setData(abilities, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty().replaceWithUnlockedPower(NewPowers.REDSHIFT));
            hero.ok(!Waymarks.stand(server, hero.p.getUUID(), hero.p), "Not once they have another power");
            hero.p.setData(abilities, own);
            hero.ok(Waymarks.stand(server, hero.p.getUUID(), hero.p), "And again when it is back");
            hero.ok(!Waymarks.stand(server, new java.util.UUID(0, 1), null), "Nor for somebody who isn't here and doesn't have it");
        });
    }

    // ---- Signatures

    /** The cage's edges turn back whoever tries to walk out, and then every seam slams. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.cage", timeoutTicks = 120)
    public static void theCageHoldsAndSlams(GameTestHelper h) {
        NewHero cage = hero(h, 20, "closing_seams");
        Pillager caged = cage.foe(0, 5, false);
        // The cage's middle is where they stand as it is cast. Read later, it was wherever they had strolled to since, and
        // the edge measured from there was still well inside the cage: nothing cut them (3 runs in 100).
        Vec3 middle = caged.position();
        cage.check(() -> {
            cage.look(Casts.centre(caged));
            cage.ok(cage.press("worldwalking_closing_seams") == AbilityUseResult.SUCCESS, "Closing Seams"); cage.release("worldwalking_closing_seams");
        });
        float[] before = new float[1];
        double wide = cage(SHARDS.count(cage.p));
        cage.after(CAGE_CUTS, () -> { before[0] = hurt(caged); caged.setPos(middle.add(wide - .3, 0, 0)); });
        cage.after(CAGE_CUTS + 5, () -> {
            cage.ok(hurt(caged) > before[0], "Its edge cuts whoever tries to walk out");
            cage.ok(caged.position().subtract(middle).horizontalDistance() < wide + .3, "and they are put back: " + caged.position().subtract(middle).horizontalDistance() + " of " + wide);
        });
        cage.finish(CAGE_SLAMS + 6, () -> cage.ok(hurt(caged) > 10, "and it closes on them: " + hurt(caged)));
    }

    /** Old Self, seams in the air, strikes out of them for ten seconds. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.oldself", timeoutTicks = 320)
    public static void oldSelfStrikesOutOfTheSeams(GameTestHelper h) {
        NewHero self = hero(h, 28, "old_self");
        Pillager struck = self.foe(3, 3, true);
        self.check(() -> {
            hang(self, 2, 1.4, 3); hang(self, -2, 1.4, 3);
            self.ok(self.press("worldwalking_old_self") == AbilityUseResult.SUCCESS, "Old Self"); self.release("worldwalking_old_self");
        });
        self.finish(OLD_SELF_TICKS + 20, () -> self.ok(hurt(struck) > 6, "Old Self kept striking: " + hurt(struck)));
    }

    // ---- Kept

    /** What a Worldwalker keeps comes back as it was saved: their waymarks, where they stood, the pocket, and the day Unbroken was used. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.kept")
    public static void whatAWalkerKeepsIsSaved(GameTestHelper h) {
        var registries = h.getLevel().registryAccess();
        WalkerData data = new WalkerData();
        UUID id = UUID.randomUUID();
        data.mark(id, com.jayptucker.heroesevolved.newworld.NewWorld.WORLD, new BlockPos(100, 70, -40), net.minecraft.resources.ResourceLocation.withDefaultNamespace("taiga"), 3);
        data.of(id).pocket.set(4, new ItemStack(Items.DIAMOND, 7));
        data.of(id).unbroken = 12;
        WalkerData back = WalkerData.load(data.save(new net.minecraft.nbt.CompoundTag(), registries), registries);
        WalkerData.Walker w = back.of(id);
        h.assertTrue(w.marks.size() == 1 && w.marks.getFirst().at().equals(new BlockPos(100, 70, -40)) && w.marks.getFirst().level().equals(com.jayptucker.heroesevolved.newworld.NewWorld.WORLD), "The waymark");
        h.assertTrue(w.pocket.get(4).is(Items.DIAMOND) && w.pocket.get(4).getCount() == 7, "The pocket");
        h.assertTrue(w.unbroken == 12, "Unbroken's day");
        h.succeed();
    }

    /** Who the shards go into when nobody has Space-Time (WakingGameTests has the rest): whoever ran him through with Hiro's sword, else whoever had it, else whoever struck; once, and saved. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.bearer")
    public static void theShardsGoIntoWhoeverHeldTheSword(GameTestHelper h) {
        var server = h.getLevel().getServer();
        NewWorldData data = NewWorldData.get(server);
        UUID was = data.bearer();
        String name = data.bearerName();
        boolean chosen = WalkerData.get(server).chosen();
        NewHero stabber = hero(h, 1), holder = hero(h, 1);
        // Nobody in this world has Space-Time, or they would come first: another test may have left it an owner, or a player with it.
        var abilities = com.jayptucker.heroesevolved.data.ModDataAttachments.PLAYER_ABILITIES;
        var others = new java.util.HashMap<net.minecraft.server.level.ServerPlayer, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData>();
        for (var one : server.getPlayerList().getPlayers()) if (one.getData(abilities).hasAbility(com.jayptucker.heroesevolved.ability.registry.ModAbilities.TIME_MANIPULATION_ID)) others.put(one, one.getData(abilities));
        others.keySet().forEach(one -> one.setData(abilities, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty()));
        try {
            data.bearer(null, "");
            com.jayptucker.heroesevolved.data.PowerOwnershipSavedData.get(server).release(com.jayptucker.heroesevolved.ability.registry.ModAbilities.TIME_MANIPULATION_ID);
            Bearer.decide(server, stabber.p, true, List.of(holder.p));
            h.assertTrue(Bearer.is(stabber.p) && !Bearer.is(holder.p), "Hiro's sword in the stabber's hand: the stabber, not " + data.bearerName() + " (set aside: " + others.size() + ")");
            Bearer.decide(server, holder.p, true, List.of());
            h.assertTrue(Bearer.is(stabber.p), "Decided once");
            var saved = data.save(new net.minecraft.nbt.CompoundTag(), h.getLevel().registryAccess());
            h.assertTrue(saved.getUUID("bearer").equals(stabber.p.getUUID()), "and saved");
            Bearer.set(server, null);
            Bearer.decide(server, stabber.p, false, List.of(holder.p));
            h.assertTrue(Bearer.is(holder.p), "Another blade: whoever had Hiro's sword on them");
            Bearer.set(server, null);
            Bearer.decide(server, stabber.p, false, List.of());
            h.assertTrue(Bearer.is(stabber.p), "Nobody had it: whoever struck");
            Bearer.set(server, null);
            Bearer.decide(server, null, false, List.of());
            h.assertTrue(data.bearer() == null, "Nobody at all: nobody");
        } finally {
            data.bearer(was, name);
            WalkerData.get(server).chosen(chosen);
            others.forEach((one, had) -> one.setData(abilities, had));
            stabber.clean(); holder.clean();
        }
        h.succeed();
    }

    // ---- Small things in the world

    /** A bell struck with the hilt mends two cracks, not twice in ten seconds; End stone near by mends twice as fast. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.tune", timeoutTicks = 60)
    public static void aBellRingsTheShardsTrue(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        BlockPos bell = new BlockPos(6, 3, 5);
        h.setBlock(bell, Blocks.BELL);
        hero.finish(2, () -> {
            SHARDS.crackAll(hero.p);
            hero.ok(!WorldwalkingNodes.inTune(hero.p, h.absolutePos(bell)), "A bare hand does nothing");
            hero.p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HIRO_SWORD_SHARDS.get()));
            hero.ok(!WorldwalkingNodes.inTune(hero.p, h.absolutePos(bell).below()), "nor anything that isn't a bell");
            hero.ok(WorldwalkingNodes.inTune(hero.p, h.absolutePos(bell)) && SHARDS.cracked(hero.p) == 3, "Two of five cracks close: " + SHARDS.cracked(hero.p));
            hero.ok(!WorldwalkingNodes.inTune(hero.p, h.absolutePos(bell)), "Not again at once");
        });
    }

    /** Aurora's pull draws a seam to her. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.tow", timeoutTicks = 100)
    public static void auroraDrawsASeamToHer(GameTestHelper h) {
        NewHero hero = hero(h, 12), aurora = new NewHero(h, NewPowers.AURORA, 12, true);
        aurora.p.setPos(aurora.at(5, 2, 1));
        hero.p.setPos(hero.at(9, 2, 1));
        hero.ally(aurora);
        Seams.Seam seam = Seams.open(hero.p, aurora.at(5, 3.5, 10), new Vec3(0, 1, 0), THROWN_LENGTH, WIDEST, false, SHARDS.send(hero.p), SEAM_TICKS);
        double was = seam.at().distanceTo(aurora.p.position());
        hero.after(OPENS + 2, () -> { aurora.look(seam.at()); hero.ok(aurora.press("aurora_pull") == AbilityUseResult.SUCCESS, "Pull"); aurora.release("aurora_pull"); });
        hero.finish(40, () -> {
            double now = seam.at().distanceTo(aurora.p.position());
            hero.bothTold(aurora, "bring_it_here");
            aurora.clean();
            hero.ok(now < was - 3, "The seam came to her: " + was + " to " + now);
        });
    }

    /** Sunborn's shot goes into one seam and comes out of every other. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.light", timeoutTicks = 100)
    public static void lightComesOutOfEveryOtherSeam(GameTestHelper h) {
        NewHero hero = hero(h, 12), sun = new NewHero(h, NewPowers.SUNBORN, 12, true);
        hero.p.setPos(hero.at(9, 2, 1)); sun.p.setPos(sun.at(5, 2, 1));
        hero.ally(sun);
        com.jayptucker.heroesevolved.sunborn.Daylight.DAYLIGHT.fill(sun.p);
        Seams.Seam in = Seams.open(hero.p, sun.at(5, 3.6, 5), new Vec3(0, 1, 0), THROWN_LENGTH, WIDEST, false, SHARDS.send(hero.p), SEAM_TICKS);
        Seams.open(hero.p, sun.at(2, 3.6, 6), new Vec3(0, 1, 0), THROWN_LENGTH, WIDEST, false, SHARDS.send(hero.p), SEAM_TICKS);
        Seams.open(hero.p, sun.at(8, 3.6, 6), new Vec3(0, 1, 0), THROWN_LENGTH, WIDEST, false, SHARDS.send(hero.p), SEAM_TICKS);
        Pillager left = sun.foe(-3, 9, true), right = sun.foe(3, 9, true);
        hero.after(OPENS + 2, () -> { sun.look(in.at()); hero.ok(sun.press("sunborn_sunshot") == AbilityUseResult.SUCCESS, "Sunshot"); sun.release("sunborn_sunshot"); });
        hero.finish(30, () -> {
            float l = hurt(left), r = hurt(right);
            hero.bothTold(sun, "in_every_window");
            sun.clean();
            hero.ok(l > 0 && r > 0, "One shot, out of both: " + l + ", " + r);
        });
    }

    /** A Company needle breaks on the shards in them. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.needle")
    public static void aNeedleBreaksOnThem(GameTestHelper h) {
        NewHero hero = hero(h, 12);
        ServerPlayer p = hero.p;
        hero.check(() -> {
            ItemStack needles = new ItemStack(ModItems.EMPTY_SYRINGE.get(), 2);
            hero.ok(com.jayptucker.heroesevolved.formula.FormulaService.draw(p, p, needles) == com.jayptucker.heroesevolved.formula.FormulaService.Draw.BROKEN && needles.getCount() == 1, "The needle breaks");
        });
        hero.clean();
        h.succeed();
    }

    /** The seam maths both sides share: what passes within its opening goes in, what passes beside it doesn't. */
    @GameTest(template = "rewind_empty", batch = "worldwalking.maths")
    public static void theOpeningIsWhereItIsDrawn(GameTestHelper h) {
        Vec3 at = new Vec3(0, 5, 0), up = new Vec3(0, 1, 0), level = new Vec3(1, 0, 0);
        h.assertTrue(crossing(new Vec3(0, 5, -3), new Vec3(0, 5, 3), at, up, 2, .6, false) != null, "Through the middle");
        h.assertTrue(crossing(new Vec3(.5, 5, -3), new Vec3(.5, 5, 3), at, up, 2, .6, false) != null, "Through its side");
        h.assertTrue(crossing(new Vec3(.9, 5, -3), new Vec3(.9, 5, 3), at, up, 2, .6, false) == null, "Beside it");
        h.assertTrue(crossing(new Vec3(.5, 5.95, -3), new Vec3(.5, 5.95, 3), at, up, 2, .6, false) == null, "Past its narrow tip");
        h.assertTrue(crossing(new Vec3(0, 5, -3), new Vec3(0, 5, -1), at, up, 2, .6, false) == null, "Short of it");
        h.assertTrue(crossing(new Vec3(0, 6, 0), new Vec3(0, 4, 0), at, level, 3, 1, true) != null, "A flat one from above");
        h.assertTrue(crossing(new Vec3(0, 5.5, 0), new Vec3(2, 5.4, 0), at, level, 3, 1, true) == null, "Not over the top of a flat one");
        long now = Reserve.SAFE_TICKS;
        h.assertTrue(now == 160, "Shatterpoint is safe for eight seconds");
        h.succeed();
    }
}
