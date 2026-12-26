package com.jayptucker.heroesevolved.village;

import com.jayptucker.heroesevolved.admin.AdminEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/**
 * One village, one town (village/Towns). A village with two bells in its meeting place (vanilla's plains_meeting_point_3,
 * or a modded tower's bell beside it) was made into two towns with two notice boards side by side. A second bell must
 * join the town already there, and towns already made twice must fold into one: the larger keeps its progress, the
 * other's board comes down (never a player's block) and its chest's things move over, and it happens only once.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class TownMergeGameTests {
    private static final int R = 40, APART = 8;

    /**
     * An open meadow in the sky with two bells {@link #APART} blocks apart, like the two in one meeting place. Both stand
     * over the test's own 12 blocks, which it keeps loaded: the second, 8 blocks east of the middle, was outside them, in
     * a chunk that was loaded but not ticking when the run fell on that chunk border, so the fold "waits for both bells to
     * be loaded" (CI, December 2026).
     */
    private static BlockPos meadow(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos center = h.absolutePos(new BlockPos(2, 0, 6)).atY(300);
        PlayerBuilt.clear(level, center.offset(-R - 16, -2, -R - 16), center.offset(R + 16, 30, R + 16));
        for (int dx = -R; dx <= R; dx++) for (int dz = -R; dz <= R; dz++) level.setBlock(center.offset(dx, 0, dz), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
        for (BlockPos bell : new BlockPos[]{center.above(), center.above().east(APART)})
            level.setBlockAndUpdate(bell, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.FLOOR));
        return center.above();
    }

    private static AABB box(BlockPos bell) { return new AABB(bell).inflate(R, 32, R); }

    private static void clear(GameTestHelper h, BlockPos bell, AABB trial) {
        ServerLevel level = h.getLevel();
        Towns.endTrial(trial);
        for (Rebuild.Site s : Rebuild.all(level)) if (trial.contains(s.bell().getCenter())) Rebuild.drop(level, s);
        BlockPos center = bell.below();
        PlayerBuilt.clear(level, center.offset(-R - 2, 0, -R - 2), center.offset(R + 2, 20, R + 2));
        for (BlockPos p : BlockPos.betweenClosed(center.offset(-R - 2, 0, -R - 2), center.offset(R + 2, 20, R + 2)))
            if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
        while (VillageMemory.near(level, bell) != null && trial.contains(VillageMemory.near(level, bell).bell().getCenter()))
            VillageMemory.forget(level, bell);
    }

    private static long remembered(ServerLevel level, AABB trial) {
        return VillageMemory.all(level).stream().filter(v -> trial.contains(v.bell().getCenter())).count();
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 60, batch = "towns.prevent")
    public static void aSecondBellInTheSameVillageJoinsTheTownAlreadyThere(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos bell = meadow(h), second = bell.east(APART);
        AABB trial = box(bell);
        Towns.trial(trial);
        try {
            h.assertTrue(Towns.same(level, bell, second), "Bells eight blocks apart with no structure between them are one village");
            h.assertFalse(Towns.same(level, bell, bell.east(Towns.NEAR + 6)), "A bell thirty blocks off is another village's");
            var town = VillageMemory.of(level, bell);
            Projects.consider(level, town);
            h.assertTrue(town.board() != null, "The village put up its board");
            // The player walks over to the other bell: discovery and every event ask for the village by that bell.
            var again = VillageMemory.of(level, second);
            h.assertTrue(again == town, "The second bell is the same town, not " + again.name());
            h.assertTrue(VillageMemory.find(level, second) == town && !VillageMemory.remembers(level, second),
                    "Nothing new is remembered at the second bell");
            Projects.consider(level, again);
            h.assertTrue(remembered(level, trial) == 1, "One village, one town: " + remembered(level, trial));
            h.assertTrue(Towns.duplicates(level).stream().noneMatch(p -> trial.contains(p.keep().bell().getCenter())), "Nothing to merge");
            h.succeed();
        } finally {
            clear(h, bell, trial);
        }
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 60, batch = "towns.merge")
    public static void twoTownsMadeForOneVillageFoldIntoTheLargerOnce(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos bell = meadow(h), second = bell.east(APART);
        AABB trial = box(bell);
        UUID friend = UUID.randomUUID();
        Towns.trial(trial);
        try {
            // The world as older versions saved it: each bell remembered as a town of its own.
            var big = VillageMemory.of(level, bell);
            var small = VillageMemory.rememberApart(level, second);
            h.assertTrue(big != small && remembered(level, trial) == 2, "Two towns for one village, as on the reporting world");
            Projects.consider(level, big);
            Projects.consider(level, small);
            Projects.Board kept = big.board(), extra = small.board();
            h.assertTrue(kept != null && extra != null && Projects.whole(level, big) && Projects.whole(level, small), "Two boards");
            h.assertTrue(Math.sqrt(kept.origin().distSqr(extra.origin())) < 20, "Standing side by side");
            // The larger town: it built more. The smaller has friends, gathered wood and something left in its chest.
            big.setBuiltForPreview(2);
            small.standing.put(friend, 3);
            small.names.put(friend, "Friend");
            small.project.have.put(Projects.Material.PLANKS, 4F);
            var smallProject = small.project;
            ((ChestBlockEntity) level.getBlockEntity(extra.chest())).setItem(0, new ItemStack(Items.DIAMOND, 2));
            // A player built on its board: a lantern of theirs where the board's own would be is never taken.
            BlockPos lantern = extra.at(2, 3, 0);
            PlayerBuilt.mark(level, lantern);
            // A hero's statue stands in the smaller town, and its mayor owes the hero thanks.
            UUID hero = UUID.randomUUID();
            Statues.Statue statue = Statues.place(level, small, hero, "Hero", "heroesevolved:phasing", second.south(14).below(), Direction.NORTH);
            small.office.thanks.add(new Mayors.Thanks("the siege", level.getGameTime() + Mayors.WINDOW, hero, "Hero"));

            var found = Towns.duplicates(level).stream().filter(p -> trial.contains(p.keep().bell().getCenter())).toList();
            h.assertTrue(found.size() == 1 && found.getFirst().keep() == big && found.getFirst().fold() == small
                    && found.getFirst().waiting() == null, "The admin sees one town made twice, ready to fold into the larger: "
                    + found.stream().map(f -> f.keep().name() + " > " + f.fold().name() + (f.waiting() == null ? "" : " (" + f.waiting() + ")")).toList());
            var row = AdminEvents.describe(level.getServer(), null).stream().filter(e -> e.id().equals(AdminEvents.TOWNS)).findFirst().orElseThrow();
            h.assertTrue(row.active() && row.canStart() && row.status().contains(small.name()), "The console row shows it: " + row.status());

            String said = AdminEvents.start(level.getServer(), null, AdminEvents.TOWNS, 0);
            h.assertTrue(said.startsWith("Folded") && !VillageMemory.remembers(level, second), "Merge now folds it: " + said);
            h.assertTrue(VillageMemory.of(level, second) == big && remembered(level, trial) == 1, "The second bell answers to the kept town");
            h.assertTrue(big.board() == kept && Projects.whole(level, big), "The kept board stands");
            for (int i = 0; i < 6; i++) h.assertTrue(level.getBlockState(extra.sign(i)).isAir(), "The extra board's signs are gone");
            h.assertTrue(level.getBlockState(extra.chest()).isAir() && level.getBlockState(extra.at(0, 1, 0)).isAir()
                    && level.getBlockState(extra.at(-2, 0, 0)).isAir(), "The extra board's chest, backboard and posts are gone");
            h.assertTrue(level.getBlockState(lantern).is(Blocks.LANTERN), "The player's block stays");
            var chest = (ChestBlockEntity) level.getBlockEntity(kept.chest());
            int diamonds = 0;
            for (int i = 0; i < chest.getContainerSize(); i++) if (chest.getItem(i).is(Items.DIAMOND)) diamonds += chest.getItem(i).getCount();
            h.assertTrue(diamonds == 2, "What was left in its chest moved to the kept board's: " + diamonds);
            h.assertTrue(big.standing(friend) == 3 && big.houses() == 2, "The kept town owes the friend and keeps what it built");
            h.assertTrue(big.paused == smallProject && smallProject.have(Projects.Material.PLANKS) == 4F,
                    "The folded town's project and its gathered wood wait their turn: " + big.paused);
            h.assertTrue(Statues.of(big, hero) == statue && level.getEntity(statue.figure()) instanceof HeroStatue figure
                    && figure.bell().equals(bell) && Statues.remembered(level, figure), "Its hero's statue stands for the kept town, figure and all");
            h.assertTrue(big.office().thanks().stream().anyMatch(t -> hero.equals(t.hero())), "and the thanks it owed are the kept mayor's to give");
            // Only once: there is nothing left to fold, and the row says so.
            h.assertTrue(Towns.mergeAll(level) == 0 && Towns.duplicates(level).stream().noneMatch(p -> trial.contains(p.keep().bell().getCenter())),
                    "Nothing is folded twice");
            row = AdminEvents.describe(level.getServer(), null).stream().filter(e -> e.id().equals(AdminEvents.TOWNS)).findFirst().orElseThrow();
            h.assertFalse(row.status().contains(small.name() + " (bell"), "The console row no longer lists it");
            h.succeed();
        } finally {
            level.getEntitiesOfClass(HeroStatue.class, trial).forEach(net.minecraft.world.entity.Entity::discard);
            clear(h, bell, trial);
        }
    }
}
