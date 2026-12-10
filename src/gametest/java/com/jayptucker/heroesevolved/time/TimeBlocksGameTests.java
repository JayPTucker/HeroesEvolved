package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.ticks.ScheduledTick;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/**
 * Bent time changes the place's own clock, not only its creatures': flowing water, machines and growth wait where time is
 * stopped and crawl where it is slowed ({@link TimeBlocks}), and a blast is held whole in stopped time or goes off as a
 * front spreading from its heart in slowed time ({@link TimeBlasts}). Each test is its own batch.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class TimeBlocksGameTests {
    private static ServerPlayer traveller(GameTestHelper h, String name) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), name));
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(1, 2, 1))));
        p.setData(ModDataAttachments.PLAYER_ABILITIES,
                PlayerAbilityData.empty().assignDormant(ModAbilities.TIME_MANIPULATION_ID).unlock(ModAbilities.TIME_MANIPULATION_ID));
        PlayerProgressionService.setLevel(p, 5);
        PlayerEnergyService.restore(p, 999);
        return p;
    }

    private static Pillager pillager(GameTestHelper h, Vec3 at) {
        Pillager mob = EntityType.PILLAGER.create(h.getLevel());
        mob.setPos(at);
        mob.setNoAi(true);
        h.getLevel().addFreshEntity(mob);
        return mob;
    }

    private static void done(ServerPlayer traveller, Entity... others) {
        TimeStopService.stop(traveller);
        TimeSlowService.stop(traveller);
        TimeVeil.forget(traveller);
        TimeHeld.forget(traveller);
        TimeBlasts.clear();
        for (Entity e : others) if (e != null) e.discard();
    }

    private static int interval(GameTestHelper h, BlockPos relative) {
        BlockPos at = h.absolutePos(relative);
        return TimeFlow.interval(h.getLevel(), at.getX() + 0.5, at.getZ() + 0.5);
    }

    private static boolean hurt(Pillager mob) { return mob.isDeadOrDying() || mob.getHealth() < mob.getMaxHealth(); }

    @GameTest(template = "rewind_empty", batch = "time.blocks_held", timeoutTicks = 80)
    public static void stoppedTimeHoldsFlowingWaterAndMachinesUntilItRuns(GameTestHelper h) {
        ServerPlayer traveller = traveller(h, "blocks-held");
        BlockPos water = new BlockPos(6, 3, 6), below = water.below(), hopper = new BlockPos(5, 3, 2), chest = hopper.below();
        try {
            TimeStopService.start(traveller, 5);
            h.assertTrue(interval(h, water) == 0, "Inside Still World the place's clock is stopped");
            h.setBlock(chest, Blocks.CHEST);
            h.setBlock(hopper, Blocks.HOPPER);
            ((HopperBlockEntity) h.getBlockEntity(hopper)).setItem(0, new ItemStack(Items.COBBLESTONE));
            h.setBlock(water, Blocks.WATER);
            BlockPos outside = h.absolutePos(water).offset((int) TimeFlow.radius() + 20, 0, 0);
            h.assertTrue(TimeFlow.skips(h.getLevel(), h.absolutePos(hopper)) && !TimeFlow.skips(h.getLevel(), outside),
                    "A machine inside skips every tick; one beyond the edge never does");
        } catch (RuntimeException e) { done(traveller); throw e; }
        h.runAfterDelay(20, () -> {
            try {
                h.assertTrue(!h.getLevel().getFluidState(h.absolutePos(below)).is(Fluids.FLOWING_WATER)
                                && !h.getLevel().getFluidState(h.absolutePos(below)).is(Fluids.WATER),
                        "Water doesn't flow in stopped time (it would have in 5 ticks)");
                h.assertTrue(((HopperBlockEntity) h.getBlockEntity(hopper)).getItem(0).is(Items.COBBLESTONE),
                        "and a hopper holds what it was about to pass on");
                TimeStopService.stop(traveller);
            } catch (RuntimeException e) { done(traveller); throw e; }
        });
        h.runAfterDelay(45, () -> {
            try {
                h.assertTrue(!h.getLevel().getFluidState(h.absolutePos(below)).isEmpty(), "Time runs again: the water flows");
                h.assertTrue(((ChestBlockEntity) h.getBlockEntity(chest)).getItem(0).is(Items.COBBLESTONE),
                        "and the hopper passes its stone on");
                h.succeed();
            } finally { done(traveller); }
        });
    }

    @GameTest(template = "rewind_empty", batch = "time.blocks_slowed", timeoutTicks = 100)
    public static void slowedTimeStretchesScheduledTicksAndSkipsMachines(GameTestHelper h) {
        ServerPlayer traveller = traveller(h, "blocks-slowed");
        BlockPos water = new BlockPos(6, 3, 6), below = water.below(), machine = new BlockPos(2, 2, 6);
        int[] runs = {0, 0};
        int n;
        try {
            TimeSlowService.start(traveller, 1);
            n = interval(h, water);
            h.assertTrue(n > 1 && n * 5 + 15 < 100, "Between Seconds slows the place's clock to one tick in n: " + n);
            BlockPos at = h.absolutePos(water);
            long now = h.getLevel().getLevelData().getGameTime();
            ScheduledTick<Block> stretched = TimeBlocks.stretch(h.getLevel(), new ScheduledTick<>(Blocks.STONE, at, now + 4, 0L));
            ScheduledTick<Block> beyond = TimeBlocks.stretch(h.getLevel(),
                    new ScheduledTick<>(Blocks.STONE, at.offset((int) TimeFlow.radius() + 20, 0, 0), now + 4, 0L));
            h.assertTrue(stretched.triggerTick() == now + 4L * n && beyond.triggerTick() == now + 4,
                    "A tick set inside waits n times as long (" + (stretched.triggerTick() - now) + "); one beyond the edge doesn't");
            h.setBlock(water, Blocks.WATER);
        } catch (RuntimeException e) { done(traveller); throw e; }
        int interval = n;
        h.onEachTick(() -> {
            if (runs[1] >= interval * 2) return;
            runs[1]++;
            if (!TimeFlow.skips(h.getLevel(), h.absolutePos(machine))) runs[0]++;
        });
        h.runAfterDelay(12, () -> {
            try {
                h.assertTrue(h.getLevel().getFluidState(h.absolutePos(below)).isEmpty(),
                        "Slowed water hasn't flowed yet (it would have in 5 ticks)");
            } catch (RuntimeException e) { done(traveller); throw e; }
        });
        h.runAfterDelay(interval * 5 + 12, () -> {
            try {
                h.assertTrue(runs[0] == 2, "A machine runs once every n ticks: " + runs[0] + " in " + runs[1]);
                h.assertTrue(!h.getLevel().getFluidState(h.absolutePos(below)).isEmpty(), "Slowed water flows in the end");
                h.succeed();
            } finally { done(traveller); }
        });
    }

    @GameTest(template = "rewind_empty", batch = "time.blast_held", timeoutTicks = 60)
    public static void aBlastInStoppedTimeHangsUntilTimeRuns(GameTestHelper h) {
        ServerPlayer traveller = traveller(h, "blast-held");
        Vec3 c = Vec3.atCenterOf(h.absolutePos(new BlockPos(6, 2, 6)));
        BlockPos glass = new BlockPos(7, 2, 6);
        h.setBlock(glass, Blocks.GLASS);
        Pillager near = pillager(h, c.add(0, -0.5, 1.8));
        try {
            TimeStopService.start(traveller, 5);
            h.getLevel().explode(null, c.x, c.y, c.z, 2.0F, Level.ExplosionInteraction.TNT);
            h.assertTrue(TimeBlasts.held() == 1 && TimeBlasts.going() == 0, "Stopped time holds the blast: " + TimeFlow.status(h.getLevel().getServer()));
            h.assertBlockPresent(Blocks.GLASS, glass);
            h.assertTrue(!hurt(near), "Nothing is struck yet");
        } catch (RuntimeException e) { done(traveller, near); throw e; }
        h.runAfterDelay(10, () -> {
            try {
                h.assertBlockPresent(Blocks.GLASS, glass);
                h.assertTrue(!hurt(near) && TimeBlasts.held() == 1, "It hangs as long as time is stopped");
                TimeStopService.stop(traveller);
            } catch (RuntimeException e) { done(traveller, near); throw e; }
        });
        h.runAfterDelay(13, () -> {
            try {
                h.assertTrue(TimeBlasts.held() == 0, "Time runs: the blast goes off");
                h.assertBlockPresent(Blocks.AIR, glass);
                h.assertTrue(hurt(near), "whole, at once");
                h.succeed();
            } finally { done(traveller, near); }
        });
    }

    @GameTest(template = "rewind_empty", batch = "time.blast_paced", timeoutTicks = 80)
    public static void aBlastInSlowedTimeSpreadsFromItsHeart(GameTestHelper h) {
        ServerPlayer traveller = traveller(h, "blast-paced");
        Vec3 c = Vec3.atCenterOf(h.absolutePos(new BlockPos(6, 2, 6)));
        BlockPos close = new BlockPos(7, 2, 6), far = new BlockPos(3, 2, 6);
        h.setBlock(close, Blocks.DIRT);
        h.setBlock(far, Blocks.DIRT);
        Pillager nearMob = pillager(h, c.add(0, -0.5, 1.5)), farMob = pillager(h, c.add(0, -0.5, -3.5));
        int reached;
        try {
            TimeSlowService.start(traveller, 2); // Slower, one tick in 10: Slow's front (0.4 a tick) is too quick to outrun
            int n = interval(h, new BlockPos(6, 2, 6));
            double step = TimeGeometry.blastStep(1.0 / n);
            h.assertTrue(step < 0.3, "Slowed enough to watch: " + step + " blocks a tick");
            // The front at about 2.2 blocks (a tick either way still lies between the near things and the far ones).
            reached = (int) Math.ceil(2.2 / step);
            h.getLevel().explode(null, c.x, c.y, c.z, 4.0F, Level.ExplosionInteraction.TNT);
            h.assertTrue(TimeBlasts.going() == 1, "Slowed time paces the blast");
            h.assertBlockPresent(Blocks.DIRT, close);
            h.assertTrue(!hurt(nearMob) && !hurt(farMob), "Nothing is struck at the start");
        } catch (RuntimeException e) { done(traveller, nearMob, farMob); throw e; }
        h.runAfterDelay(reached, () -> {
            try {
                h.assertBlockPresent(Blocks.AIR, close);
                h.assertTrue(hurt(nearMob), "The front breaks what is near and strikes who is near");
                h.assertBlockPresent(Blocks.DIRT, far);
                h.assertTrue(!hurt(farMob), "and hasn't reached what is further off");
                TimeSlowService.stop(traveller);
            } catch (RuntimeException e) { done(traveller, nearMob, farMob); throw e; }
        });
        h.runAfterDelay(reached + 3, () -> {
            try {
                h.assertTrue(TimeBlasts.going() == 0, "Time runs: the rest goes off at once");
                h.assertBlockPresent(Blocks.AIR, far);
                h.assertTrue(hurt(farMob), "striking whoever it hadn't reached");
                h.succeed();
            } finally { done(traveller, nearMob, farMob); }
        });
    }
}
