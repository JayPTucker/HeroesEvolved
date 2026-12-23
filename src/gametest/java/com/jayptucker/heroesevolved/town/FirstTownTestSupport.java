package com.jayptucker.heroesevolved.town;

import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.turning.TurningData;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

import java.util.Set;
import java.util.UUID;

/** For the tests of other packages: a new world with a first town chosen in it (not made: nothing is built until somebody loads it). */
public final class FirstTownTestSupport implements AutoCloseable {
    private final ServerLevel world;
    private final TurningData turning;
    private final Observatory.Dome home, hint;
    private final net.minecraft.core.BlockPos town;
    public final TownPlan plan;

    public FirstTownTestSupport(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        world = NewWorld.world(server);
        turning = TurningData.get(server);
        home = turning.home; hint = turning.hint; town = turning.town;
        TownGameTests.structures(world, true);
        FirstTown.forget(world);
        // (Another test may have made the land of the first choice: the next one, then, as the game itself does.)
        Set<net.minecraft.world.level.ChunkPos> spoilt = new java.util.HashSet<>();
        boolean chosen = false;
        for (int i = 0; i < 6 && !chosen; i++) {
            FirstTown.Found f = FirstTown.Search.of(world, spoilt).run(() -> false);
            if (f == null) break;
            chosen = FirstTown.settle(world, f);
            spoilt.add(f.chunk());
        }
        if (!chosen) close();
        h.assertTrue(chosen, "A first town is chosen");
        plan = FirstTown.plan(world);
    }

    /** {@code id} has been in the town. */
    public void arrive(UUID id) { FirstTown.arrive(world, id); }

    @Override public void close() {
        FirstTown.forget(world);
        turning.home = home; turning.hint = hint; turning.town = town;
        TownGameTests.structures(world, false);
    }

    /** Everything the townspeople say about the tall ones. */
    public static java.util.List<String> tales() {
        java.util.List<String> all = new java.util.ArrayList<>(java.util.List.of(TownTalk.TALL_TALES));
        all.addAll(java.util.List.of(TownTalk.TALL_CHILD));
        all.addAll(java.util.List.of(TownTalk.TALL_POLICE));
        return all;
    }
}
