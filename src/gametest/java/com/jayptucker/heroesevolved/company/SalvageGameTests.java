package com.jayptucker.heroesevolved.company;

import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The salvage race: a recovery team digs a crater's meteorite out and carries it off; downed, the carrier drops it; let
 * go, the Company has it for its next raid; an emptied crater is searched and given up. Game tests never queue a team
 * by themselves (a team for a test's meteor would walk through other tests).
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class SalvageGameTests {
    private static BlockPos at(GameTestHelper h, int x, int z) { return h.absolutePos(new BlockPos(x, 2, z)); }

    private static void cleanup(GameTestHelper h, Salvage s, BlockPos rock, Vec3 dropped) {
        if (s != null && !s.over()) s.callOff();
        h.getLevel().setBlockAndUpdate(rock, Blocks.AIR.defaultBlockState());
        for (Vec3 at : new Vec3[] {Vec3.atBottomCenterOf(rock), dropped})
            if (at != null)
                for (ItemEntity item : h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(at, at).inflate(Salvage.PICKUP)))
                    if (item.getItem().is(ModItems.HELIXITE_METEORITE.get())) item.discard();
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 40, batch = "company.salvage.dig")
    public static void theTeamDigsItOutAndTheCarrierDropsItWhenDowned(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos rock = at(h, 6, 6);
        level.setBlockAndUpdate(rock, ModBlocks.HELIXITE_METEORITE.get().defaultBlockState());
        Vec3 site = Vec3.atBottomCenterOf(rock);
        Salvage s = Salvage.start(level, site);
        Vec3[] fell = {null};
        try {
            h.assertTrue(s != null && s.stage() == Salvage.Stage.COMING, "A recovery team is coming");
            h.assertTrue(s.agents().size() == Salvage.AGENTS && s.carrier() != null, "Three agents, one to carry it");
            h.assertTrue(s.drones().size() == 2, "and two drones ahead of them: " + s.drones().size());
            h.assertTrue(Salvage.remaining(level, site) == 1, "The meteorite is in the crater");
            // They have walked in to the crater (the test doesn't wait for the walk).
            for (CompanyAgentEntity a : s.agents()) a.teleportTo(site.x + 1.5, site.y, site.z + 1.5);
            s.hurry();
        } catch (RuntimeException | AssertionError e) { cleanup(h, s, rock, null); throw e; }
        h.runAfterDelay(3, () -> {
            try {
                h.assertTrue(s.stage() == Salvage.Stage.LEAVING, "Dug out, they leave with it: " + s.stage());
                h.assertTrue(level.getBlockState(rock).isAir() && Salvage.remaining(level, site) == 0, "Gone from the crater");
                h.assertTrue(s.haul().stream().anyMatch(i -> i.is(ModItems.HELIXITE_METEORITE.get())), "In the carrier's haul: " + s.haul());
                h.assertTrue(s.carrier().getMainHandItem().is(ModItems.HELIXITE_METEORITE.get()), "Carried in his arms");
                fell[0] = s.carrier().position();
                s.carrier().hurt(level.damageSources().generic(), 1000);
            } catch (RuntimeException | AssertionError e) { cleanup(h, s, rock, fell[0]); throw e; }
        });
        h.runAfterDelay(6, () -> {
            try {
                h.assertTrue(s.haul().isEmpty(), "Downed, he carries nothing: " + s.haul());
                boolean dropped = !level.getEntitiesOfClass(ItemEntity.class, new AABB(fell[0], fell[0]).inflate(3),
                        i -> i.getItem().is(ModItems.HELIXITE_METEORITE.get())).isEmpty();
                h.assertTrue(dropped, "The meteorite rolls out of his arms where he fell");
                h.succeed();
            } finally { cleanup(h, s, rock, fell[0]); }
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 40, batch = "company.salvage.away")
    public static void letGoTheCompanyHasItForItsNextRaid(GameTestHelper h) {
        var level = h.getLevel();
        var server = level.getServer();
        BlockPos rock = at(h, 6, 6);
        level.setBlockAndUpdate(rock, ModBlocks.HELIXITE_METEORITE.get().defaultBlockState());
        int before = CompanyAttention.helixite(server);
        Salvage s = Salvage.start(level, Vec3.atBottomCenterOf(rock));
        try {
            h.assertTrue(s != null, "A recovery team is coming");
            s.hurry();
        } catch (RuntimeException | AssertionError e) { cleanup(h, s, rock, null); throw e; }
        h.runAfterDelay(3, () -> {
            try {
                h.assertTrue(s.stage() == Salvage.Stage.LEAVING, "Leaving with it: " + s.stage());
                s.hurry();
            } catch (RuntimeException | AssertionError e) { cleanup(h, s, rock, null); throw e; }
        });
        h.runAfterDelay(6, () -> {
            try {
                h.assertTrue(s.over(), "Out of reach, gone with it");
                int after = CompanyAttention.helixite(server);
                h.assertTrue(after == Math.min(CompanyAttention.MOST_HELIXITE, before + 1), "The Company has it: " + before + " to " + after);
                if (after > before) CompanyAttention.spendHelixite(server);
                h.succeed();
            } finally { cleanup(h, s, rock, null); }
        });
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 40, batch = "company.salvage.empty")
    public static void anEmptiedCraterIsSearchedAndGivenUp(GameTestHelper h) {
        var level = h.getLevel();
        var server = level.getServer();
        BlockPos rock = at(h, 6, 6);
        Vec3 site = Vec3.atBottomCenterOf(rock);
        int queued = Salvage.pending();
        Salvage.landed(level, site);
        h.assertTrue(Salvage.pending() == queued, "A game test's meteor never brings a team by itself");
        int before = CompanyAttention.helixite(server);
        Salvage s = Salvage.start(level, site);
        try {
            h.assertTrue(s != null, "A recovery team is coming");
            s.hurry();
            h.assertTrue(s.stage() == Salvage.Stage.SEARCHING, "Somebody got here first: they search: " + s.stage());
            s.hurry();
        } catch (RuntimeException | AssertionError e) { cleanup(h, s, rock, null); throw e; }
        h.runAfterDelay(3, () -> {
            try {
                h.assertTrue(s.over(), "It's gone; they pack it up");
                h.assertTrue(CompanyAttention.helixite(server) <= before, "and the Company has nothing to show for it");
                h.succeed();
            } finally { cleanup(h, s, rock, null); }
        });
    }
}
