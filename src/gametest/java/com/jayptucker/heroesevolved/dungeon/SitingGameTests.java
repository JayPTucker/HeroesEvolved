package com.jayptucker.heroesevolved.dungeon;

import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.newworld.Starts;
import com.jayptucker.heroesevolved.town.FirstTownTestSupport;
import com.jayptucker.heroesevolved.village.PlayerHomes;
import com.jayptucker.heroesevolved.village.PlayerHomesTestSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.concurrent.TimeUnit;

/** Where a dungeon is put in the new world ({@link Dungeons}): never on top of anything. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class SitingGameTests {
    private SitingGameTests() {}

    /** For the tests of other packages: the ship has been given a place in the new world and isn't built yet, until what this returns is run. */
    public static Runnable given(MinecraftServer server, BlockPos origin) {
        DungeonData data = DungeonData.get(server);
        DungeonData.Site was = data.sites.put(Freighter.NAME, new DungeonData.Site(Freighter.NAME, origin));
        return () -> { if (was == null) data.sites.remove(Freighter.NAME); else data.sites.put(Freighter.NAME, was); };
    }

    /** The ship, if she liked nothing better than to lie across a town, a relay station or a Noonday. */
    private static final class Rammer extends Dungeon {
        private static final Freighter SHIP = new Freighter();
        private final List<BoundingBox> standing;
        /** How many times she was offered one. */
        int offered;
        Rammer(List<BoundingBox> standing) { this.standing = standing; }
        @Override public String name() { return "siting_test"; }
        @Override public String blueprint() { return SHIP.blueprint(); }
        @Override public ResourceKey<Level> dimension() { return SHIP.dimension(); }
        @Override public List<Room> rooms() { return SHIP.rooms(); }
        @Override public BlockState gate(int room, int x, int y, int z) { return SHIP.gate(room, x, y, z); }
        @Override public Fight wake(Run run, int room) { return null; }
        @Override public Vec3 doorstep() { return SHIP.doorstep(); }
        @Override public void ground(ServerLevel level, BlockPos origin) {}
        @Override public Component title() { return SHIP.title(); }
        @Override public Component welcome() { return SHIP.welcome(); }
        @Override public BlockPos anchor(ServerLevel level, BlockPos at) { return at.offset(-FreighterGeometry.LENGTH / 2, 0, -FreighterGeometry.WIDTH / 2); }
        @Override public Double judge(ServerLevel level, BlockPos at) {
            boolean on = on(anchor(level, at), 0) != null;
            if (on) offered++;
            return on ? 100.0 : 1.0;
        }
        BoundingBox on(BlockPos origin, int r) {
            BoundingBox ship = Dungeons.box(this, origin).inflatedBy(r);
            for (BoundingBox b : standing) if (b.intersects(ship.minX(), ship.minZ(), ship.maxX(), ship.maxZ())) return b;
            return null;
        }
    }

    /** Asking what stands on a spot finds it, right out to its corners: a town's corner was once missed, and the ship put on it. */
    @GameTest(template = "rewind_empty", batch = "dungeon_siting.corners", timeoutTicks = 200)
    public static void whatStandsOnASpotIsFoundByAskingThere(GameTestHelper h) {
        ServerLevel world = NewWorld.world(h.getLevel().getServer());
        try (FirstTownTestSupport town = new FirstTownTestSupport(h)) {
            List<BoundingBox> standing = Starts.now(world, new BoundingBox(town.plan.bell()), 1000);
            h.assertTrue(standing.size() > 3, "Something stands round the first town: " + standing.size());
            for (BoundingBox b : standing) for (int x : new int[] {b.minX(), b.maxX()}) for (int z : new int[] {b.minZ(), b.maxZ()})
                h.assertTrue(Starts.now(world, new BoundingBox(new BlockPos(x, 70, z)), 0).contains(b), "Found at its corner " + x + " " + z + ": " + b);
        }
        h.succeed();
    }

    /** Nor within sight of anybody's door (the user, December 27, 2026): neither when a place is chosen, nor if somebody has moved in before it is built. */
    @GameTest(template = "rewind_empty", batch = "dungeon_siting.homes", timeoutTicks = 200)
    public static void aDungeonKeepsAwayFromWhereSomebodyLives(GameTestHelper h) {
        ServerLevel world = NewWorld.world(h.getLevel().getServer());
        Rammer ship = new Rammer(List.of());
        BlockPos origin = new BlockPos(30_000, 80, 30_000);
        BoundingBox box = Dungeons.box(ship, origin);
        h.assertTrue(Dungeons.clear(world, ship, origin, List.of()), "Open country");
        for (int off : new int[] {PlayerHomes.FAR - 4, PlayerHomes.FAR + 8}) {
            BoundingBox house = PlayerHomesTestSupport.house(world, new BlockPos(box.maxX() + off, 250, origin.getZ()));
            try { h.assertTrue(Dungeons.clear(world, ship, origin, List.of()) == off > PlayerHomes.FAR, "Somebody lives " + off + " blocks off"); }
            finally { PlayerHomesTestSupport.clear(world, house); }
        }
        h.succeed();
    }

    /** One freighter in ten was put on top of a town, a relay station or Noonday: a level place by the water is where they are too (December 2026). */
    @GameTest(template = "rewind_empty", batch = "dungeon_siting", timeoutTicks = 200)
    public static void aDungeonGoesWhereNothingStands(GameTestHelper h) {
        ServerLevel world = NewWorld.world(h.getLevel().getServer());
        try (FirstTownTestSupport town = new FirstTownTestSupport(h)) {
            Vec3 from = Vec3.atCenterOf(town.plan.bell());
            Rammer ship = new Rammer(Starts.now(world, new BoundingBox(town.plan.bell()), Dungeons.FURTHEST + 150));
            for (int i = 0; i < 10; i++) {
                BlockPos now = Dungeons.placeNow(world, ship, from);
                h.assertTrue(now != null && ship.on(now, Dungeons.BESIDE - 1) == null, "At once: clear of everything, and she is at " + now + " by " + (now == null ? null : ship.on(now, Dungeons.BESIDE - 1)));
            }
            h.assertTrue(ship.offered > 0, "She was offered something to lie on, " + ship.standing.size() + " of them standing");
            // (Waited for here, not from tick to tick: a game test's ticks wait for no other thread, and two thousand of them were once over in two seconds.)
            // (She looks about at random, and now and then none of the places she looks at has anything on it: that proves nothing, so she looks again.)
            int before = ship.offered;
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
            do {
                DungeonData data = new DungeonData();
                world.getServer().managedBlock(() -> {
                    Dungeons.search(world, ship, data, from);
                    if (data.sites.containsKey(ship.name()) || System.nanoTime() >= deadline) return true;
                    world.getChunkSource().pollTask();
                    return false;
                });
                DungeonData.Site site = data.sites.get(ship.name());
                h.assertTrue(site != null, "Looking about, she finds a place");
                h.assertTrue(ship.on(site.origin, Dungeons.BESIDE - 1) == null, "Looking about: clear of everything, and she is at " + site.origin + " by " + ship.on(site.origin, Dungeons.BESIDE - 1));
            } while (ship.offered == before && System.nanoTime() < deadline);
            h.assertTrue(ship.offered > before, "She was offered one again");
        } finally { Dungeons.stopSearch("siting_test"); }
        h.succeed();
    }
}
