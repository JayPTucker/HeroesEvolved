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

    private static final Set<net.minecraft.world.level.ChunkPos> SPOILT = new java.util.HashSet<>();
    private static ServerLevel SPOILT_IN;
    /** The last one chosen, and those whose land has been made since, longest ago first. */
    private static FirstTown.Found last;
    private static final java.util.ArrayDeque<FirstTown.Found> MADE = new java.util.ArrayDeque<>();
    /** There are no more to find. Looking everywhere again to learn that took each test half a minute, and all of them half of GitHub's run (December 2026). */
    private static boolean noMore;

    public FirstTownTestSupport(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        world = NewWorld.world(server);
        turning = TurningData.get(server);
        home = turning.home; hint = turning.hint; town = turning.town;
        TownGameTests.structures(world, true);
        FirstTown.forget(world);
        // (Another test may have made the land of the first choice: the next one, then, as the game itself does.)
        // They are kept for the whole run: looking for one again for every test took most of a minute each by the tenth, and then found none.
        if (SPOILT_IN != world) { SPOILT.clear(); MADE.clear(); last = null; noMore = false; SPOILT_IN = world; }
        boolean chosen = last != null && FirstTown.settle(world, last);
        if (!chosen && last != null) { MADE.add(last); SPOILT.add(last.chunk()); last = null; }
        if (!chosen) {
            // With its barn, which half of what uses this looks for. A world has only a dozen of those near its middle, and
            // once they are all made the one used longest ago does again.
            FirstTown.Found f;
            if (!noMore) do {
                f = FirstTown.Search.of(world, SPOILT).run(() -> false);
                noMore = f == null || f.barn() == null;
                if (noMore) break;
                chosen = FirstTown.settle(world, f);
                // (Made by a test that chooses for itself, as FirstTownGameTests does: passed over, and the next one looked for.)
                if (chosen) last = f; else SPOILT.add(f.chunk());
            } while (!chosen);
            if (!chosen && !MADE.isEmpty()) { f = MADE.poll(); MADE.add(f); last = null; chosen = FirstTown.settle(world, f, true); }
        }
        if (!chosen) close();
        h.assertTrue(chosen, "A first town is chosen");
        plan = FirstTown.plan(world);
    }

    /**
     * The land Peter's barn waits for before it goes up, for a test to hold and so to have made there and then. Other threads make it in their own time, and a
     * test's ticks go by as fast as they can: on a busy machine 3,000 of them were over with some of it still to make, and he never lay in his barn (December 2026).
     */
    public java.util.List<net.minecraft.core.BlockPos> barnLand() {
        Barn.Spot barn = FirstTown.barn(world);
        return barn == null ? java.util.List.of() : Barn.needs(barn).stream().map(c -> new net.minecraft.world.level.ChunkPos(c).getMiddleBlockPosition(64)).toList();
    }

    /** How it stands with Peter's barn, for a test that waited for it in vain. */
    public String barn() {
        Barn.Spot barn = FirstTown.barn(world);
        if (barn == null) return "no barn";
        java.util.List<net.minecraft.world.level.ChunkPos> missing = Barn.needs(barn).stream().map(net.minecraft.world.level.ChunkPos::new)
                .filter(c -> !com.jayptucker.heroesevolved.village.VillageTickets.there(world, c.x, c.z)).toList();
        return "barn " + (FirstTown.barnUp(world) ? "up" : "not up") + " at " + barn.door().toShortString() + (world.isPositionEntityTicking(barn.door()) ? "" : ", its land asleep") + ", land still to make " + missing;
    }

    /** The land had no room for Peter's barn, until what it returns is run. */
    public Runnable barnless() {
        FirstTown.Data d = FirstTown.Data.of(world);
        Barn.Spot was = d.barn;
        d.barn = null;
        return () -> d.barn = was;
    }

    /** The picture house as the console's showing draws it ({@code STANDING}, {@code FALLING}, {@code FALLEN}): what differs, by its place in the drawing. */
    public static java.util.Map<net.minecraft.core.BlockPos, net.minecraft.world.level.block.state.BlockState> looks(String seen) { return PictureHouse.looks(PictureHouse.Seen.valueOf(seen)); }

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
