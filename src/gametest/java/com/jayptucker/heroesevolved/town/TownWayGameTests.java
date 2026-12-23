package com.jayptucker.heroesevolved.town;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** The way on foot through a town somebody of the story walks ({@link TownWay}), over many towns: none of them is laid out like another. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class TownWayGameTests {
    private static final List<String> CALLS = List.of("shops/grocer", "shops/post_office", "civic/town_hall", "shops/diner", "shops/general_store", "civic/police_station");

    /** From any building's door to any other's: short steps, always on paving, never through a lot, and it gets there. */
    @GameTest(template = "rewind_empty", batch = "town.way", timeoutTicks = 200)
    public static void thereIsAWayBetweenAnyTwoDoors(GameTestHelper h) {
        TownPlan.Land flat = (x, z) -> 70, hills = (x, z) -> 80 + (int) Math.round(6 * Math.sin(x / 40.0) + 5 * Math.cos(z / 33.0));
        int walked = 0;
        for (int seed = 0; seed < 40; seed++) {
            TownPlan p = TownPlan.draw(seed * 700, -seed * 300, seed % 2 == 0 ? flat : hills, RandomSource.create(seed));
            if (p == null) continue;
            for (TownPlan next; (next = p.grown(seed % 2 == 0 ? flat : hills)) != null; ) p = next;
            List<BlockPos> doors = new java.util.ArrayList<>();
            for (String d : CALLS) {
                BlockPos at = TownWay.front(p, d);
                boolean has = p.lots().stream().anyMatch(l -> l.design() != null && l.design().id().equals(d));
                h.assertTrue(has == (at != null), "Seed " + seed + ": a sidewalk before the " + d + " it " + (has ? "has" : "hasn't"));
                if (at != null) doors.add(at);
            }
            for (BlockPos a : doors) for (BlockPos b : doors) {
                if (a == b) continue;
                List<BlockPos> way = TownWay.between(p, a, b);
                h.assertTrue(way.getLast().equals(b), "Seed " + seed + ": it ends at the door");
                BlockPos last = a;
                for (BlockPos s : way) {
                    BlockPos in = p.in(s.getX(), s.getZ());
                    String at = "Seed " + seed + ", " + a.toShortString() + " to " + b.toShortString() + ": " + s.toShortString();
                    h.assertTrue(p.streets().stream().anyMatch(t -> t.along(in.getX(), in.getZ()) >= t.from() && t.along(in.getX(), in.getZ()) <= t.to() && Math.abs(t.across(in.getX(), in.getZ())) <= t.half() + TownPlan.WALK), at + " is off every street");
                    for (TownPlan.Lot l : p.lots()) h.assertTrue(!l.rect().holds(in.getX(), in.getZ()), at + " is in " + l);
                    // (Over a corner: across a street and round.)
                    h.assertTrue(Math.max(Math.abs(s.getX() - last.getX()), Math.abs(s.getZ() - last.getZ())) <= 14 && Math.abs(s.getY() - last.getY()) <= 5, at + " is a long step from " + last.toShortString());
                    last = s;
                }
                walked++;
            }
        }
        h.assertTrue(walked > 400, "Plenty of ways walked: " + walked);
        h.succeed();
    }

    /** The first town has everywhere the tour stops, and the lot of the picture house. */
    @GameTest(template = "rewind_empty", batch = "town.firstway", timeoutTicks = 1200)
    public static void theFirstTownHasEveryStopOfTheTour(GameTestHelper h) {
        try (FirstTownTestSupport town = new FirstTownTestSupport(h)) {
            for (String d : List.of("shops/grocer", "shops/post_office", "civic/town_hall", "shops/diner", "shops/general_store"))
                h.assertTrue(TownWay.front(town.plan, d) != null, "The first town has a " + d);
            BlockPos site = TownWay.held(town.plan, TownPlan.SITE);
            h.assertTrue(site != null, "and a building site");
            h.assertTrue(TownWay.between(town.plan, TownWay.front(town.plan, "shops/general_store"), site).size() > 1, "with a way to it");
        }
        h.succeed();
    }
}
