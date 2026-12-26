package com.jayptucker.heroesevolved.village;

import com.jayptucker.heroesevolved.town.TownPlan;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/** What {@code town/TownGameTests} asks of a placed town as a village: this package's own questions. */
public final class TownVillage {
    private TownVillage() {}

    public static void check(GameTestHelper h, ServerLevel level, BlockPos bell, TownPlan plan) {
        h.assertTrue(Villages.inVillage(level, bell), "It is a village");
        VillageMemory.Village v = VillageMemory.of(level, bell);
        h.assertTrue(Growth.kind(level, bell).equals(Growth.TOWN), "Of a town's own kind: " + Growth.kind(level, bell));
        h.assertTrue(Projects.homes(level, v).size() >= 5, "Its houses are homes: " + Projects.homes(level, v).size());
        Villages.measure(level, v, java.util.List.of());
        for (TownPlan.Lot l : plan.lots()) {
            BlockPos at = plan.box(l.rect(), bell.getY(), bell.getY()).getCenter();
            h.assertTrue(at.distSqr(bell) <= (long) v.reach * v.reach, "Its reach (" + v.reach + ") takes in every lot: " + l);
        }

        // The board stands in the hall, not by the bell, and is a whole one: signs both sides and a chest.
        Projects.consider(level, v);
        Projects.Board b = v.board();
        h.assertTrue(b != null && Projects.whole(level, v), "Its board is up");
        TownPlan.Lot hall = plan.lots().stream().filter(l -> l.design() != null && l.design().id().endsWith("town_hall")).findFirst().orElseThrow();
        h.assertTrue(plan.box(hall.rect(), b.origin().getY(), b.origin().getY()).isInside(b.origin()), "In its hall: " + b.origin());
        // Asked of the heightmap: canSeeSky waits for the light's own thread, and on a busy machine it hadn't seen the new roof yet.
        int roof = level.getHeight(Heightmap.Types.MOTION_BLOCKING, b.origin().getX(), b.origin().getZ());
        h.assertTrue(roof > b.origin().getY() + 4, "Under its roof: the board is at " + b.origin().toShortString() + ", the highest block over it below " + roof);
        BlockPos green = bell.subtract(b.origin());
        h.assertTrue(green.getX() * b.facing().getStepX() + green.getZ() * b.facing().getStepZ() > 0, "Its signs face the doors and the green");
        for (int i = 0; i < 6; i++) h.assertTrue(level.getBlockEntity(b.sign(i)) instanceof SignBlockEntity, "Sign " + i);
        h.assertTrue(v.project() != null && v.project().title().equals("A new house") && v.project().template.getPath().startsWith("town/"),
                "It wants a house of its own kind: " + (v.project() == null ? null : v.project().template));
        for (TownPlan.Welcome w : plan.welcomes())
            h.assertTrue(level.getBlockEntity(w.sign(1)) instanceof SignBlockEntity s && s.getFrontText().getMessage(1, false).getString().equals(v.name()),
                    "The sign at the end of main street has its name");

        // Market day fits round its green, and leaves it as it was.
        h.assertTrue(Markets.open(level, v, Projects.Tier.TOWN) && v.market().stalls.size() == 4, "Room for four stalls: " + (v.market() == null ? null : v.market().stalls));
        Markets.close(level, v, true);
        h.assertTrue(v.market() == null, "Packed up");

        // Its first house goes on an empty lot, its front to the street.
        Rebuild.Site site = Growth.grow(level, v);
        h.assertTrue(site != null, "There is room for a house");
        TownPlan.Site lot = plan.vacant().stream().filter(s -> s.box().isInside(site.center().atY(s.box().minY()))).findFirst().orElse(null);
        h.assertTrue(lot != null, "On one of the lots left for it: " + site.center());
        h.assertTrue(site.home().rotation() == lot.turn(), "Facing the street");
        Rebuild.hurry(level, site, 1_000_000);
        h.assertTrue(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, site.center().getX(), site.center().getZ()) > bell.getY() + 3, "It stands");
        h.assertTrue(Projects.homes(level, v).contains(site.home()), "And is one of its homes");
        Direction front = lot.turn().rotate(Direction.NORTH);
        BlockPos walk = site.center().relative(front, 12).atY(lot.box().minY());
        h.assertTrue(!lot.box().isInside(walk), "The street is that way");
        h.assertTrue(!Paths.route(level, bell, site.home()).isEmpty(), "Someone can walk from its door to the street");
        BlockPos step = Paths.doorstep(level, bell, site.home());
        h.assertTrue(step != null && !level.getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class, new net.minecraft.world.phys.AABB(step.above())).isEmpty(), "Its people arrive at the door, not on the roof");

        // With every lot built on, it lays a new lane with more of them, waits for it, and goes on building there.
        for (int i = 0; i < 40 && Rebuild.laying(level, bell) == null; i++) {
            Rebuild.Site next = Growth.grow(level, v);
            if (next == null) break;
            h.assertTrue(plan.vacant().stream().anyMatch(s -> s.box().isInside(next.center().atY(s.box().minY()))), "On its lots while there are any: " + next.center() + ", house " + i + " of " + plan.vacant().size() + " lots");
            Rebuild.hurry(level, next, 1_000_000);
        }
        Rebuild.Site street = Rebuild.laying(level, bell);
        h.assertTrue(street != null && street.size() > 1000, "It lays a new street");
        h.assertTrue(Growth.grow(level, v) == null, "And builds nothing until that is down");
        Rebuild.hurry(level, street, 1_000_000);
        TownPlan bigger = com.jayptucker.heroesevolved.town.TownStructure.planAt(level, bell);
        h.assertTrue(Rebuild.laying(level, bell) == null && bigger.streets().size() == plan.streets().size() + 1, "Its plan has the lane");
        Rebuild.Site far = Growth.grow(level, v);
        h.assertTrue(far != null && plan.vacant().stream().noneMatch(s -> s.box().isInside(far.center().atY(s.box().minY())))
                && bigger.vacant().stream().anyMatch(s -> s.box().isInside(far.center().atY(s.box().minY()))), "Its next house stands on the lane");
        Rebuild.hurry(level, far, 1_000_000);
        h.assertTrue(!Paths.route(level, bell, far.home()).isEmpty(), "Someone can walk from its door to the lane");
    }

    public static void clean(ServerLevel level, BlockPos bell) {
        for (Villager x : level.getEntitiesOfClass(Villager.class, new AABB(bell).inflate(140, 40, 140))) x.discard();
        for (Rebuild.Site s : Rebuild.all(level)) if (s.bell().equals(bell)) Rebuild.drop(level, s);
        VillageMemory.forget(level, bell);
    }
}
