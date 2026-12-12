package com.jayptucker.heroesevolved.helix;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Eclipse's soak looks only in chunks whose palettes hold Helixite (December 2026 performance audit), and still
 * finds every open-sky block near a player, and none under a roof.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class EclipseChargingGameTests {
    @GameTest(template = "rewind_empty", batch = "helix.eclipse_charging.soak")
    public static void anOpenSkyBlockSoaksAndARoofedOneDoesNot(GameTestHelper helper) {
        // On top of whatever the template has overhead: one open to the sky, one with a block over it.
        var level = helper.getLevel();
        BlockPos open = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, helper.absolutePos(new BlockPos(2, 2, 2)));
        BlockPos roofed = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, helper.absolutePos(new BlockPos(5, 2, 5)));
        level.setBlockAndUpdate(open, HelixItems.HELIXITE_BLOCK.get().defaultBlockState());
        level.setBlockAndUpdate(roofed, HelixItems.HELIXITE_BLOCK.get().defaultBlockState());
        level.setBlockAndUpdate(roofed.above(2), Blocks.STONE.defaultBlockState());
        ServerPlayer player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "eclipse-soak"));
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 2, 1))));
        helper.getLevel().addNewPlayer(player);
        try {
            int before = EclipseCharging.soaking();
            EclipseCharging.soak(helper.getLevel());
            helper.assertTrue(EclipseCharging.soaking() == before + 1,
                    "Only the block under open sky soaks: " + before + " then " + EclipseCharging.soaking());
            helper.succeed();
        } finally {
            level.setBlockAndUpdate(open, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(roofed, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(roofed.above(2), Blocks.AIR.defaultBlockState());
            player.serverLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
        }
    }
}
