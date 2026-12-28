package com.jayptucker.heroesevolved.harness;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

import java.util.Arrays;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import java.util.function.BooleanSupplier;

/**
 * Ground a test uses past its own arena. Only the arena's chunks are held loaded for it, and a mob put into a chunk that
 * hasn't loaded is there but found by nothing ({@code getEntitiesOfClass} skips it). A run starts at a random spot and
 * chunks load in real time, so a mob a dozen blocks out is found in most runs and missed in others.
 */
public final class LoadedGround {
    private LoadedGround() { }

    /**
     * Loads the chunk of every one of {@code at}, and waits until they are all entity-ticking. Don't let them go when the
     * test is over: the runner lets go of every forced chunk after each batch, and it has started the next batch before it
     * tells a test's own listeners. Letting go of them there took the next test's ground from under it, and the run hung.
     */
    public static void hold(GameTestHelper h, BlockPos... at) {
        ServerLevel level = h.getLevel();
        for (BlockPos p : at) level.setChunkForced(p.getX() >> 4, p.getZ() >> 4, true);
        h.assertTrue(ticking(level, at), "The ground this test uses is loaded and ticking");
    }

    /**
     * Pumps chunk work until every one of {@code at} is entity-ticking (or 30 s pass), without moving the test's clock:
     * under the full suite forced chunks can take seconds of wall-clock time.
     */
    public static boolean ticking(ServerLevel level, BlockPos... at) {
        return until(level, () -> Arrays.stream(at).allMatch(level::isPositionEntityTicking));
    }

    /**
     * The same until {@code done}. A chunk that {@code getChunk} has just handed over is all there but for its creatures and pictures: they are only found
     * once the chunk source has got to letting them in, which it does with work of its own that is still waiting then ({@code ChunkHolder.scheduleFullChunkPromotion}).
     * A test that loads land and looks for what stands or hangs on it in the same tick finds nothing, whenever that land was among the last to be made.
     */
    public static boolean until(ServerLevel level, BooleanSupplier done) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(30);
        level.getServer().managedBlock(() -> {
            if (done.getAsBoolean() || System.nanoTime() >= deadline) return true;
            level.getChunkSource().pollTask();
            return false;
        });
        return done.getAsBoolean();
    }

    /**
     * For a test about land the server makes while it goes on ticking: each of the test's ticks lasts at least 20 ms. A game test's ticks don't
     * wait for one another, so 1,200 of them can go by in a second or two, and the land is made on threads that need real time.
     */
    public static void giveItTime(GameTestHelper h) { h.onEachTick(() -> LockSupport.parkNanos(20_000_000)); }

    /**
     * Waits until the light has caught up with every block changed so far in the chunks of {@code changed}, without moving
     * the test's clock. Light is worked out on another thread in real time: right after a roof goes on, {@code canSeeSky}
     * still says the sky is open, and a wait of a few ticks is over too soon on a busy machine. Name the changed blocks,
     * not only the spot that is read, since they can be in the next chunk.
     */
    public static void lit(GameTestHelper h, BlockPos... changed) {
        ServerLevel level = h.getLevel();
        CompletableFuture<?> done = CompletableFuture.allOf(Arrays.stream(changed).map(ChunkPos::new).distinct()
                .map(c -> level.getChunkSource().getLightEngine().waitForPendingTasks(c.x, c.z)).toArray(CompletableFuture[]::new));
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(30);
        level.getServer().managedBlock(() -> {
            if (done.isDone() || System.nanoTime() >= deadline) return true;
            level.getChunkSource().pollTask();
            return false;
        });
        h.assertTrue(done.isDone(), "The light has caught up with the blocks this test changed");
    }
}
