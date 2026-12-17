package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.radiation.NuclearFallout;
import com.jayptucker.heroesevolved.village.VillagerMeltdown;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * Rewinding over a villager's meltdown (Barry, December 2026: "When using rewind after villager meltdown, server
 * crashes"). His blast carves a crater of radius {@link NuclearFallout#CRATER_RADIUS}, a hundred thousand blocks or more,
 * all in the rewind's journal; the rewind must put it back without stalling the server tick.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class RewindMeltdownGameTests {
    /** Top of the stone the village stands on: high over the test's own structures, so nothing below is touched. */
    private static final int GROUND = 280, DEPTH = 24, HALF = 48;

    @GameTest(template = "rewind_empty", batch = "rewind_meltdown.crater", timeoutTicks = 400)
    public static void rewindingAMeltdownsCraterPutsItBackWithoutStallingTheServer(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos center = h.absolutePos(new BlockPos(4, 0, 4)).atY(GROUND);
        var griefing = level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING);
        boolean wasGriefing = griefing.get();
        griefing.set(true, level.getServer());
        List<ChunkPos> forced = new ArrayList<>();
        for (int cx = (center.getX() - HALF - 16) >> 4; cx <= (center.getX() + HALF + 16) >> 4; cx++)
            for (int cz = (center.getZ() - HALF - 16) >> 4; cz <= (center.getZ() + HALF + 16) >> 4; cz++)
                if (!level.getForcedChunks().contains(ChunkPos.asLong(cx, cz))) { level.setChunkForced(cx, cz, true); forced.add(new ChunkPos(cx, cz)); }
        // A village's worth of ground for the crater to take, laid before anyone records.
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = -HALF; x <= HALF; x++) for (int z = -HALF; z <= HALF; z++) for (int y = 1; y <= DEPTH; y++)
            level.setBlock(pos.setWithOffset(center, x, -y, z), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        BlockPos underHim = center.below(), rim = center.offset(30, -3, 0);

        Villager him = EntityType.VILLAGER.create(level);
        if (him == null) throw new AssertionError("No villager");
        him.moveTo(Vec3.atBottomCenterOf(center));
        him.setNoGravity(true);
        level.addFreshEntity(him);
        ServerPlayer traveller = SecondSelfGameTests.traveller(h, new BlockPos(4, 2, 1));
        traveller.moveTo(Vec3.atBottomCenterOf(center.offset(10, 0, 0)));
        traveller.setNoGravity(true);
        // Creative, so neither the shock waves nor the blast throw them out of their own recording.
        traveller.setGameMode(GameType.CREATIVE);
        AtomicInteger breaks = new AtomicInteger();
        Consumer<BlockEvent.BreakEvent> counter = event -> { if (event.getPlayer() == traveller) breaks.incrementAndGet(); };
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, BlockEvent.BreakEvent.class, counter);
        Runnable cleanup = () -> {
            NeoForge.EVENT_BUS.unregister(counter);
            VillagerMeltdown.cancel(him);
            if (!him.isRemoved()) him.discard();
            // The rewind may have put him back as a new body.
            var back = level.getEntity(him.getUUID());
            if (back != null) { VillagerMeltdown.cancel(back); back.discard(); }
            NuclearFallout.clear();
            SecondSelfGameTests.remove(traveller);
            griefing.set(wasGriefing, level.getServer());
            for (int x = -HALF; x <= HALF; x++) for (int z = -HALF; z <= HALF; z++) for (int y = -DEPTH - 1; y <= 2; y++)
                level.setBlock(pos.setWithOffset(center, x, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            for (ChunkPos chunk : forced) level.setChunkForced(chunk.x, chunk.z, false);
        };
        try {
            h.assertTrue(VillagerMeltdown.start(him, 30) != null, "He wakes");
            // Thirty seconds of history with him glowing (a real fuse is minutes), then a sample every five ticks.
            long now = level.getGameTime();
            for (int t = 31 * 20; t >= 5; t -= 5) TimeRewindService.record(traveller, now - t);
            h.onEachTick(() -> { if (level.getGameTime() % 5 == 0) TimeRewindService.record(traveller, level.getGameTime()); });
        } catch (RuntimeException | AssertionError e) { cleanup.run(); throw e; }
        h.runAfterDelay(30 + NuclearFallout.WAVE_TICKS + 15, () -> {
            try {
                h.assertTrue(level.getBlockState(underHim).isAir() && level.getBlockState(rim).isAir(),
                        "His blast carved the crater: " + NuclearFallout.lastCarveBlocks() + " blocks");
                int carved = NuclearFallout.lastCarveBlocks();
                breaks.set(0);
                long began = System.nanoTime();
                boolean rewound = TimeRewindService.rewind(traveller, 15);
                double millis = (System.nanoTime() - began) / 1.0e6;
                HeroesEvolved.LOGGER.info("REWIND over a meltdown crater of {} blocks took {} ms and posted {} break events",
                        carved, String.format("%.0f", millis), breaks.get());
                h.assertTrue(rewound, "The rewind goes through");
                h.assertTrue(level.getBlockState(underHim).is(Blocks.STONE) && level.getBlockState(rim).is(Blocks.STONE),
                        "The crater is put back");
                h.assertTrue(millis < 5_000, "A rewind over a crater of " + carved + " blocks stalls the server tick for " + Math.round(millis) + " ms");
            } catch (RuntimeException | AssertionError e) { cleanup.run(); throw e; }
            // Undone, he is back as he was then: still glowing, his countdown running again (a second chance to stop him).
            h.runAfterDelay(2, () -> {
                try {
                    var back = level.getEntity(him.getUUID());
                    h.assertTrue(back instanceof Villager && back.isAlive() && VillagerMeltdown.critical(back),
                            "He is back, and his meltdown with him: " + back);
                    h.succeed();
                } finally { cleanup.run(); }
            });
        });
    }
}
