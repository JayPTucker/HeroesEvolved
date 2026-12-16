package com.jayptucker.heroesevolved.village;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.gifted.Renegades;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/** Villages that grow: the score, moods, havens, building a house of the village's kind, wearing and losing people. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class VillageGrowthGameTests {
    private static BlockPos at(GameTestHelper h, int x, int z) { return h.absolutePos(new BlockPos(x, 2, z)); }

    private static BlockPos bell(GameTestHelper h, BlockPos bell) {
        h.getLevel().setBlockAndUpdate(bell, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.FLOOR));
        return bell;
    }

    private static Villager villager(GameTestHelper h, BlockPos at) {
        Villager v = EntityType.VILLAGER.create(h.getLevel());
        v.moveTo(Vec3.atBottomCenterOf(at));
        v.getPersistentData().putBoolean(GiftedMobs.ROLLED, true);
        v.setNoAi(true);
        h.getLevel().addFreshEntity(v);
        return v;
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 40, batch = "growth.score")
    public static void theScoreCountsWhatHappenedAndWhatItHas(GameTestHelper h) {
        BlockPos bell = bell(h, at(h, 6, 6));
        Villager g = villager(h, at(h, 3, 3));
        try {
            var v = VillageMemory.of(h.getLevel(), bell);
            int start = Growth.score(h.getLevel(), v);
            VillageMemory.record(h.getLevel(), bell, "the wildfire", VillageMemory.Outcome.SAVED, null, List.of(), 3, 3);
            int saved = Growth.score(h.getLevel(), v);
            h.assertTrue(saved >= 3 + start - 5, "Saved counts for it: " + start + " -> " + saved);
            Renegades.guard(g, ModAbilities.HYDROKINESIS_ID);
            h.assertTrue(Growth.score(h.getLevel(), v) == saved + 2, "A guardian counts for it");
            Growth.kindness(h.getLevel(), bell);
            Growth.sheltered(h.getLevel(), bell);
            int helped = Growth.score(h.getLevel(), v);
            h.assertTrue(helped == saved + 2 + 1 + 2, "A favour and a family taken in count for it: " + helped);
            h.assertTrue(Growth.mood(h.getLevel(), v) == Growth.Mood.THRIVING && Growth.haven(h.getLevel(), v), "Thriving, and with a guardian a haven");
            VillageMemory.record(h.getLevel(), bell, "a renegade", VillageMemory.Outcome.HIT, null, List.of(), 2, 3);
            VillageMemory.record(h.getLevel(), bell, "the Company", VillageMemory.Outcome.HIT, null, List.of(), 2, 3);
            h.assertTrue(Growth.score(h.getLevel(), v) < helped - 6, "Hit, and robbed by the Company, count against it");
            h.succeed();
        } finally {
            g.discard();
            VillageMemory.forget(h.getLevel(), bell);
        }
    }

    /**
     * December 2026: a tree or a berry bush on a site is cut down, not a reason there's no room. The heightmap stops at a
     * trunk, so a village in a wood found nowhere to build and its board said "Finding room" for good.
     */
    @GameTest(template = "rewind_empty", timeoutTicks = 40, batch = "growth.trees")
    public static void aTreeOnTheSiteIsCutDownNotInTheWay(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos corner = h.absolutePos(new BlockPos(2, 0, 2)).atY(290);
        var size = new net.minecraft.core.Vec3i(5, 6, 5);
        BlockPos bell = corner.offset(-1, 1, -1);
        try {
            for (int dx = -2; dx <= 7; dx++) for (int dz = -2; dz <= 7; dz++)
                level.setBlock(corner.offset(dx, 0, dz), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            BlockPos trunk = corner.offset(2, 1, 2);
            for (int y = 0; y < 8; y++) level.setBlock(trunk.above(y), Blocks.OAK_LOG.defaultBlockState(), 2);
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++)
                level.setBlock(trunk.above(8).offset(dx, 0, dz), Blocks.OAK_LEAVES.defaultBlockState(), 2);
            level.setBlock(corner.offset(4, 1, 1), Blocks.SWEET_BERRY_BUSH.defaultBlockState(), 2);

            BlockPos fit = Growth.fits(level, corner.getX(), corner.getZ(), size, 1);
            h.assertTrue(fit != null && fit.getY() == corner.getY(), "A wooded site fits, on its ground: " + fit);
            var v = VillageMemory.of(level, bell(h, bell));
            List<BlockPos> dig = new ArrayList<>(), fill = new ArrayList<>();
            List<BlockState> fillStates = new ArrayList<>();
            Growth.grade(level, v, fit, size, dig, fill, fillStates);
            for (int y = 0; y < 8; y++) h.assertTrue(dig.contains(trunk.above(y)), "The whole trunk is cut down: " + trunk.above(y) + " in " + dig);
            h.assertTrue(dig.contains(corner.offset(4, 1, 1)), "and the bush");

            level.setBlock(corner.offset(5, 1, 5), Blocks.COBBLESTONE.defaultBlockState(), 2);
            PlayerBuilt.mark(level, corner.offset(5, 1, 5));
            h.assertTrue(Growth.fits(level, corner.getX(), corner.getZ(), size, 1) == null, "What a player built still keeps a site clear");
            h.succeed();
        } finally {
            for (BlockPos p : BlockPos.betweenClosed(corner.offset(-3, 0, -3), corner.offset(8, 12, 8)))
                if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
            VillageMemory.forget(level, bell);
        }
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 100, batch = "growth.house")
    public static void aThrivingVillageBuildsOneOfItsOwnHouses(GameTestHelper h) {
        var level = h.getLevel();
        // An open meadow in the sky, nothing above it: room for a house the way a real village has.
        BlockPos center = h.absolutePos(new BlockPos(6, 0, 6)).atY(300);
        int r = 40;
        // Held loaded, as a village is around the players watching it: the meadow reaches past the test's own chunks,
        // and a newcomer who walks into a chunk nobody holds isn't found (in the full suite it sometimes wasn't).
        List<net.minecraft.world.level.ChunkPos> held = new ArrayList<>();
        for (int cx = (center.getX() - r - 16) >> 4; cx <= (center.getX() + r + 16) >> 4; cx++)
            for (int cz = (center.getZ() - r - 16) >> 4; cz <= (center.getZ() + r + 16) >> 4; cz++) {
                if (level.setChunkForced(cx, cz, true)) held.add(new net.minecraft.world.level.ChunkPos(cx, cz));
            }
        // A forced chunk's entities are reachable once the ticket has been processed, a tick or two on.
        h.runAfterDelay(5, () -> buildOneHouse(h, center, r, held));
    }

    private static void buildOneHouse(GameTestHelper h, BlockPos center, int r, List<net.minecraft.world.level.ChunkPos> held) {
        var level = h.getLevel();
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) level.setBlock(center.offset(dx, 0, dz), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
        BlockPos bell = bell(h, center.above());
        List<Villager> people = new ArrayList<>();
        try {
            var v = VillageMemory.of(level, bell);
            int before = level.getEntitiesOfClass(Villager.class, new AABB(center).inflate(r, 20, r)).size();
            Rebuild.Site site = Growth.grow(level, v);
            h.assertTrue(site != null && site.growth() && site.size() > 30, "A house planned: " + (site == null ? "none" : site.size() + " blocks"));
            h.assertTrue(site.center().distSqr(bell) >= (Growth.NEAREST - 8) * (Growth.NEAREST - 8), "Out from the bell");
            Rebuild.hurry(level, site, 100_000);
            h.assertTrue(!Rebuild.all(level).contains(site) && v.houses() == 1, "Built, and counted");
            boolean bed = false;
            for (BlockPos p : BlockPos.betweenClosed(site.center().offset(-8, -1, -8), site.center().offset(8, 10, 8)))
                if (level.getBlockState(p).getBlock() instanceof net.minecraft.world.level.block.BedBlock) bed = true;
            h.assertTrue(bed, "A house with a bed in it, so the village can grow on its own");
            people.addAll(level.getEntitiesOfClass(Villager.class, new AABB(center).inflate(r, 20, r)));
            h.assertTrue(people.size() == before + 1, "And a newcomer moves in: " + before + " -> " + people.size()
                    + " (project " + v.project() + ", villagers within 200 at any height "
                    + level.getEntitiesOfClass(Villager.class, new AABB(center).inflate(200, 400, 200)).stream()
                        .map(x -> x.blockPosition().subtract(center).toShortString()).toList() + ")");
            h.succeed();
        } finally {
            for (Villager p : people) p.discard();
            for (BlockPos p : BlockPos.betweenClosed(center.offset(-r, 0, -r), center.offset(r, 14, r)))
                if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
            VillageMemory.forget(level, bell);
            for (var c : held) level.setChunkForced(c.x, c.z, false);
        }
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 40, batch = "growth.decline")
    public static void aStrugglingVillageWearsAndLosesPeopleButNeverTooMany(GameTestHelper h) {
        BlockPos bell = bell(h, at(h, 6, 6));
        List<Villager> people = new ArrayList<>();
        for (int i = 0; i < 5; i++) people.add(villager(h, at(h, 1 + i * 2, 2)));
        for (int i = 0; i < 4; i++) {
            h.getLevel().setBlockAndUpdate(at(h, 2 + i, 9), Blocks.GLASS_PANE.defaultBlockState());
            h.getLevel().setBlockAndUpdate(at(h, 2 + i, 10), Blocks.COBBLESTONE.defaultBlockState());
        }
        try {
            var v = VillageMemory.of(h.getLevel(), bell);
            VillageMemory.record(h.getLevel(), bell, "a renegade", VillageMemory.Outcome.HIT, null, List.of(), 4, 6);
            VillageMemory.record(h.getLevel(), bell, "a meltdown", VillageMemory.Outcome.HIT, null, List.of(), 3, 4);
            h.assertTrue(Growth.mood(h.getLevel(), v) == Growth.Mood.STRUGGLING, "Struggling: " + Growth.score(h.getLevel(), v));
            int changed = 0;
            for (int i = 0; i < 20 && changed == 0; i++) changed += Growth.wear(h.getLevel(), bell);
            h.assertTrue(changed > 0, "It looks worn");
            int left = 0;
            for (int i = 0; i < 5; i++) if (Growth.leave(h.getLevel(), bell)) left++;
            h.assertTrue(left == 2 && people.stream().filter(Villager::isAlive).count() == Growth.FEWEST, "People leave, down to " + Growth.FEWEST + ": " + left);
            h.succeed();
        } finally {
            for (Villager p : people) p.discard();
            VillageMemory.forget(h.getLevel(), bell);
        }
    }
}
