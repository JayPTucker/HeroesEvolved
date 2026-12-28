package com.jayptucker.heroesevolved.village;

import com.jayptucker.heroesevolved.town.TownPlan;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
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

        // The board hangs in the hall, not by the bell, and is a whole one: signs on both walls and a chest.
        Projects.consider(level, v);
        Projects.Board b = v.board();
        h.assertTrue(b != null && Projects.whole(level, v), "Its board is up");
        TownPlan.Lot hall = plan.lots().stream().filter(l -> l.design() != null && l.design().id().endsWith("town_hall")).findFirst().orElseThrow();
        h.assertTrue(plan.box(hall.rect(), b.origin().getY(), b.origin().getY()).isInside(b.origin()), "In its hall: " + b.origin());
        // Asked of the heightmap: canSeeSky waits for the light's own thread, and on a busy machine it hadn't seen the new roof yet.
        int roof = level.getHeight(Heightmap.Types.MOTION_BLOCKING, b.origin().getX(), b.origin().getZ());
        h.assertTrue(roof > b.origin().getY() + 4, "Under its roof: the board is at " + b.origin().toShortString() + ", the highest block over it below " + roof);
        BlockPos green = bell.subtract(b.origin());
        h.assertTrue(green.getX() * b.facing().getStepX() + green.getZ() * b.facing().getStepZ() > 0, "It is measured from the doors and the green");
        onTheWalls(h, level, b);
        anOldBoardMovesToTheWalls(h, level, v);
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

    /** Every sign on one of the lobby's side walls, over boards let into it, the middle of the lobby open and the chest under the list. */
    private static void onTheWalls(GameTestHelper h, ServerLevel level, Projects.Board b) {
        h.assertTrue(b.walls(), "On the walls of the hall");
        for (int i = 0; i < 14; i++) {
            BlockPos at = i < 6 ? b.sign(i) : i < 12 ? b.statusSign(i - 6) : b.postSign(i - 12);
            Direction faces = i < 6 ? b.front() : i < 12 ? b.back() : b.postFacing();
            BlockState s = level.getBlockState(at);
            h.assertTrue(s.getBlock() instanceof WallSignBlock && s.getValue(WallSignBlock.FACING) == faces && s.canSurvive(level, at), "Sign " + i + " at " + at.toShortString() + ": " + s);
            h.assertTrue(level.getBlockState(at.relative(faces.getOpposite())).is(Blocks.DARK_OAK_PLANKS), "Sign " + i + " has a board behind it: " + level.getBlockState(at.relative(faces.getOpposite())));
            for (int out = 1; out <= 7; out++) h.assertTrue(level.getBlockState(at.relative(faces, out)).isAir(), "Nothing stands between sign " + i + " and the other wall, " + out + " out");
        }
        h.assertTrue(b.chest().equals(b.sign(4).below()), "The chest is under the middle of the list");
        h.assertTrue(level.getBlockState(b.chest()).is(Blocks.CHEST) && level.getBlockState(b.chest()).getValue(ChestBlock.FACING) == b.front(), "And opens into the lobby");
        h.assertTrue(level.getBlockState(b.counter()).isAir() && level.getBlockState(b.counter().above()).isAir(), "With room to stand at it");
        h.assertTrue(Projects.Board.load(b.save()).walls(), "And is saved so");
    }

    /** A hall whose board stood in the middle, as every one did before December 28, 2026: it moves, and nothing in its chest is lost. */
    private static void anOldBoardMovesToTheWalls(GameTestHelper h, ServerLevel level, VillageMemory.Village v) {
        Projects.Board now = v.board;
        Towns.takeDown(level, now, Growth.TOWN, null);
        var saved = now.save();
        saved.remove("walls");
        Projects.Board old = v.board = Projects.Board.load(saved);
        h.assertTrue(!old.walls(), "One saved before then stands in the middle");
        Projects.build(level, v);
        h.assertTrue(Projects.whole(level, v) && level.getBlockState(old.at(0, 1, 0)).is(Blocks.DARK_OAK_PLANKS), "It stands there, whole");
        // Half filled, with a player's own chest joined to it.
        BlockPos joined = old.chest().relative(old.facing().getClockWise());
        level.setBlock(joined, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, old.facing()).setValue(ChestBlock.TYPE, ChestType.RIGHT), 2);
        level.setBlock(old.chest(), level.getBlockState(old.chest()).setValue(ChestBlock.TYPE, ChestType.LEFT), 2);
        PlayerBuilt.mark(level, joined);
        ((ChestBlockEntity) level.getBlockEntity(joined)).setItem(0, new ItemStack(Items.EMERALD, 5));
        ((ChestBlockEntity) level.getBlockEntity(old.chest())).setItem(3, new ItemStack(Items.DIAMOND, 7));
        // Somebody's barrel is where the new chest goes: it waits, and everything stays where it was.
        level.setBlock(now.chest(), Blocks.BARREL.defaultBlockState(), 3);
        Projects.consider(level, v);
        h.assertTrue(v.board == old && Projects.whole(level, v) && level.getBlockState(now.chest()).is(Blocks.BARREL), "It waits for room for its chest");
        level.setBlock(now.chest(), Blocks.AIR.defaultBlockState(), 3);
        Projects.consider(level, v);
        h.assertTrue(v.board != old && Projects.whole(level, v), "It moved");
        for (Projects.Cell c : Projects.layout(old, Projects.wood(Growth.TOWN)))
            h.assertTrue(level.getBlockState(c.pos()).isAir(), "Nothing of the old one is left: " + level.getBlockState(c.pos()) + " at " + c.pos().toShortString());
        ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(v.board.chest());
        h.assertTrue(chest.countItem(Items.DIAMOND) == 7, "What was in its chest is in the new one: " + chest.countItem(Items.DIAMOND));
        h.assertTrue(level.getEntitiesOfClass(ItemEntity.class, new AABB(old.chest()).inflate(6)).isEmpty(), "Nothing dropped on the floor");
        h.assertTrue(level.getBlockEntity(joined) instanceof ChestBlockEntity theirs && theirs.countItem(Items.EMERALD) == 5
                && level.getBlockState(joined).getValue(ChestBlock.TYPE) == ChestType.SINGLE, "The player's own chest stays, single again: " + level.getBlockState(joined));
        ((ChestBlockEntity) level.getBlockEntity(joined)).clearContent();
        level.setBlock(joined, Blocks.AIR.defaultBlockState(), 3);
        onTheWalls(h, level, v.board);
        chest.clearContent();
    }

    public static void clean(ServerLevel level, BlockPos bell) {
        for (Villager x : level.getEntitiesOfClass(Villager.class, new AABB(bell).inflate(140, 40, 140))) x.discard();
        for (Rebuild.Site s : Rebuild.all(level)) if (s.bell().equals(bell)) Rebuild.drop(level, s);
        VillageMemory.forget(level, bell);
    }
}
