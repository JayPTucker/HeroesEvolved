package com.jayptucker.heroesevolved.dungeon;

import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.newworld.Starts;
import com.jayptucker.heroesevolved.town.FirstTownTestSupport;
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

    /** One freighter in ten was put on top of a town, a relay station or Noonday: a level place by the water is where they are too (December 2026). */
    @GameTest(template = "rewind_empty", batch = "dungeon_siting", timeoutTicks = 2000)
    public static void aDungeonGoesWhereNothingStands(GameTestHelper h) {
        ServerLevel world = NewWorld.world(h.getLevel().getServer());
        FirstTownTestSupport town = new FirstTownTestSupport(h);
        try {
            Vec3 from = Vec3.atCenterOf(town.plan.bell());
            Rammer ship = new Rammer(Starts.now(world, new BoundingBox(town.plan.bell()), Dungeons.FURTHEST + 150));
            BlockPos now = Dungeons.placeNow(world, ship, from);
            h.assertTrue(ship.offered > 0, "She was offered something to lie on, " + ship.standing.size() + " of them standing");
            h.assertTrue(now != null && ship.on(now, Dungeons.BESIDE - 1) == null, "At once: clear of everything, and she is at " + now);
            int[] before = {ship.offered};
            DungeonData data = new DungeonData();
            h.onEachTick(() -> {
                if (before[0] < 0) return;
                try {
                    Dungeons.search(world, ship, data, from);
                    DungeonData.Site site = data.sites.get(ship.name());
                    if (site == null) return;
                    h.assertTrue(ship.offered > before[0], "She was offered one again");
                    before[0] = -1;
                    h.assertTrue(ship.on(site.origin, Dungeons.BESIDE - 1) == null, "Looking about: clear of everything, and she is at " + site.origin + " by " + ship.on(site.origin, Dungeons.BESIDE - 1));
                } catch (RuntimeException | Error broken) { before[0] = -1; town.close(); throw broken; }
                town.close();
                h.succeed();
            });
        } catch (RuntimeException | Error broken) { town.close(); throw broken; }
    }
}
