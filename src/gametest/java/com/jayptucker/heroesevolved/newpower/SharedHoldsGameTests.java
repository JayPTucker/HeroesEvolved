package com.jayptucker.heroesevolved.newpower;

import com.jayptucker.heroesevolved.cryo.TemporaryBlocks;
import com.jayptucker.heroesevolved.newpower.Captives.How;
import com.jayptucker.heroesevolved.sunborn.SunbornNodes;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * What two powers do to one body, or one block, at once: each holds what it holds for as long as it said, whatever the
 * other does ({@link Captives}), and what only stands there for a while always goes back ({@link TemporaryBlocks}).
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class SharedHoldsGameTests {
    private static NewHero aurora(GameTestHelper h) { return new NewHero(h, NewPowers.AURORA, 10); }
    private static NewHero sunborn(GameTestHelper h) { return new NewHero(h, NewPowers.SUNBORN, 10); }

    /** Dazzling whoever a friend is holding used to set them free: they were blind, and could walk away. */
    @GameTest(template = "rewind_empty", batch = "holds.flash", timeoutTicks = 80)
    public static void aFlashNeverFreesWhoeverAFriendIsHolding(GameTestHelper h) {
        NewHero one = aurora(h), two = sunborn(h);
        Pillager foe = one.foe(0, 3, false);
        one.check(() -> {
            Captives.hold(one.p, foe, How.HELD, 40);
            Captives.hold(two.p, foe, How.BLIND, 20);
            one.ok(Captives.is(foe, How.HELD) && Captives.bound(foe) && Captives.is(foe, How.BLIND), "Held, and dazzled too");
            foe.setTarget(one.p);
            one.ok(foe.getTarget() == null, "and it finds nobody");
        });
        one.after(30, () -> one.ok(Captives.is(foe, How.HELD) && !Captives.is(foe, How.BLIND), "It sees again, and is still held"));
        one.finish(44, () -> { one.ok(Captives.of(foe) == null, "until the hold is up"); two.clean(); });
    }

    /** One player's move ending lets go of their own hold, not a friend's; thrown, a body is out of everyone's hands. */
    @GameTest(template = "rewind_empty", batch = "holds.own", timeoutTicks = 80)
    public static void lettingGoLetsGoOfYourOwnHoldOnly(GameTestHelper h) {
        NewHero one = aurora(h), two = sunborn(h);
        Pillager foe = one.foe(0, 3, false);
        one.finish(1, () -> {
            Captives.hold(one.p, foe, How.ROOTED, 100);
            Captives.hold(two.p, foe, How.HUNG, 10);
            one.ok(Captives.of(foe).how == How.HUNG && Captives.of(foe).owner == two.p, "The firmest hold is the one that counts");
            Captives.free(foe, two.p);
            one.ok(Captives.of(foe) != null && Captives.of(foe).how == How.ROOTED && Captives.of(foe).owner == one.p, "The other's is still there");
            one.ok(foe.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "and it is still slowed");
            Captives.hold(two.p, foe, How.HELD, 100);
            Captives.hold(two.p, foe, How.BLIND, 100);
            Captives.free(foe);
            one.ok(!Captives.bound(foe), "Thrown, nobody holds it");
            one.ok(Captives.is(foe, How.BLIND), "and it is no less dazzled");
            two.clean();
        });
    }

    /** A short, firm hold on somebody rooted for longer used to be all that was left of it. */
    @GameTest(template = "rewind_empty", batch = "holds.longer", timeoutTicks = 80)
    public static void aShortHoldNeverCutsALongerOneShort(GameTestHelper h) {
        NewHero one = aurora(h), two = sunborn(h);
        Pillager foe = one.foe(0, 3, false);
        one.check(() -> { Captives.hold(one.p, foe, How.ROOTED, 50); Captives.hold(two.p, foe, How.HUNG, 6); Captives.hold(one.p, foe, How.ROOTED, 10); });
        one.after(12, () -> one.ok(Captives.is(foe, How.ROOTED) && !Captives.is(foe, How.HUNG), "Down again, and rooted still"));
        one.after(44, () -> one.ok(Captives.is(foe, How.ROOTED), "for all of the fifty ticks"));
        one.finish(54, () -> { one.ok(Captives.of(foe) == null, "and not one more"); two.clean(); });
    }

    /** Of two who hang the same body up, whoever took it last has it; when they let go, the other still does. */
    @GameTest(template = "rewind_empty", batch = "holds.hung", timeoutTicks = 80)
    public static void whoeverTakesItLastHasIt(GameTestHelper h) {
        NewHero one = aurora(h), two = sunborn(h);
        Pillager foe = one.foe(0, 3, false);
        Vec3 up = foe.position().add(0, 2, 0), aside = foe.position().add(2, 2, 0);
        one.check(() -> {
            Captives.hold(one.p, foe, How.HUNG, 60).at = up;
            Captives.hold(two.p, foe, How.HUNG, 30).at = aside;
        });
        one.after(26, () -> one.ok(foe.position().distanceTo(aside) < .9, "Where the second has it: " + foe.position().subtract(aside)));
        one.finish(56, () -> { one.ok(foe.position().distanceTo(up) < .9, "and back with the first: " + foe.position().subtract(up)); two.clean(); });
    }

    // ---- Blocks

    /** What stands for a while is nobody's to keep, however good a block it is a copy of; what is really there still is. */
    @GameTest(template = "rewind_empty", batch = "borrowed.drops", timeoutTicks = 60)
    public static void aBorrowedBlockDropsNothing(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos copy = h.absolutePos(new BlockPos(4, 2, 4)), real = h.absolutePos(new BlockPos(7, 2, 4));
        h.assertTrue(TemporaryBlocks.place(level, copy, Blocks.DIAMOND_BLOCK.defaultBlockState(), 30, null), "The copy stands");
        level.setBlockAndUpdate(real, Blocks.DIAMOND_BLOCK.defaultBlockState());
        level.destroyBlock(copy, true); level.destroyBlock(real, true);
        h.runAfterDelay(2, () -> {
            var dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(copy).minmax(new AABB(real)).inflate(2));
            int n = dropped.stream().mapToInt(i -> i.getItem().getCount()).sum();
            dropped.forEach(ItemEntity::discard);
            h.assertTrue(n == 1, "One block of diamond, from the one that was real: " + n);
            h.succeed();
        });
    }

    /** Earth greens beside grass, and grass dies under a bank of it: neither is somebody's change, and it all goes back. */
    @GameTest(template = "rewind_empty", batch = "borrowed.earth", timeoutTicks = 80)
    public static void borrowedEarthGoesBackThoughGrassHasGrownOnIt(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos turf = h.absolutePos(new BlockPos(4, 2, 4)), bank = turf.above(), top = bank.above();
        level.setBlockAndUpdate(turf, Blocks.GRASS_BLOCK.defaultBlockState());
        h.assertTrue(TemporaryBlocks.place(level, bank, Blocks.GRASS_BLOCK.defaultBlockState(), 20, null) && TemporaryBlocks.place(level, top, Blocks.DIRT.defaultBlockState(), 20, null), "Two blocks of bank");
        // What random ticks do, sooner or later.
        level.setBlockAndUpdate(turf, Blocks.DIRT.defaultBlockState());
        level.setBlockAndUpdate(bank, Blocks.DIRT.defaultBlockState());
        level.setBlockAndUpdate(top, Blocks.GRASS_BLOCK.defaultBlockState());
        h.assertTrue(TemporaryBlocks.isTemporary(level, bank) && TemporaryBlocks.isTemporary(level, top), "Still borrowed");
        h.runAfterDelay(26, () -> {
            h.assertTrue(level.getBlockState(bank).isAir() && level.getBlockState(top).isAir(), "Gone: " + level.getBlockState(bank) + ", " + level.getBlockState(top));
            h.assertTrue(level.getBlockState(turf).is(Blocks.GRASS_BLOCK), "and it is green underneath: " + level.getBlockState(turf));
            h.succeed();
        });
    }

    /** What somebody put in its place is theirs, as ever. */
    @GameTest(template = "rewind_empty", batch = "borrowed.changed", timeoutTicks = 60)
    public static void whatSomebodyBuiltInItsPlaceStays(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(4, 2, 4));
        h.assertTrue(TemporaryBlocks.place(level, at, Blocks.DIRT.defaultBlockState(), 10, null), "Down it goes");
        level.setBlockAndUpdate(at, Blocks.OAK_PLANKS.defaultBlockState());
        h.runAfterDelay(16, () -> {
            boolean kept = level.getBlockState(at).is(Blocks.OAK_PLANKS);
            level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
            h.assertTrue(kept, "The planks are still there");
            h.succeed();
        });
    }

    /** Ground raised where a Sunborn's light hung put the light back for good when it sank: nothing was left to put it out. */
    @GameTest(template = "rewind_empty", batch = "borrowed.light", timeoutTicks = 80)
    public static void aLightCoveredByBorrowedGroundStillGoesOut(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(4, 3, 4));
        SunbornNodes.lightBlock(level, Vec3.atCenterOf(at), 10, 15);
        h.assertTrue(level.getBlockState(at).is(Blocks.LIGHT), "It is lit");
        h.assertTrue(TemporaryBlocks.place(level, at, Blocks.DIRT.defaultBlockState(), 30, null), "and the ground comes up through it");
        h.runAfterDelay(40, () -> { h.assertTrue(level.getBlockState(at).isAir(), "Dark, and nothing there: " + level.getBlockState(at)); h.succeed(); });
    }
}
