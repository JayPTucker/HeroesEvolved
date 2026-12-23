package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Rewind's container captures save a block entity again only when it said it changed (December 2026 performance audit):
 * {@code mixin/BlockEntityChangedMixin} hears {@code setChanged}, and untouched data is shared between frames.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class RewindContainerGameTests {
    @GameTest(template = "rewind_empty", batch = "RewindContainerGameTests.aChangedChestIsSavedAgainAndAQuietOneIsShared")
    public static void aChangedChestIsSavedAgainAndAQuietOneIsShared(GameTestHelper helper) {
        helper.setBlock(2, 1, 2, Blocks.CHEST);
        helper.setBlock(4, 1, 4, Blocks.CHEST);
        BlockPos changed = helper.absolutePos(new BlockPos(2, 1, 2)), quiet = helper.absolutePos(new BlockPos(4, 1, 4));
        ((ChestBlockEntity) helper.getLevel().getBlockEntity(quiet)).setItem(0, new ItemStack(Items.APPLE, 2));
        // A tick later: while another test's captures are still being listened for, the apple just put in is a change, and a
        // capture in that very tick rightly saves the chest once more.
        helper.runAfterDelay(2, () -> {
            ServerPlayer player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "rewind-containers"));
            player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 2, 1))));
            helper.getLevel().addNewPlayer(player);
            try {
                TimeRewindContainers.Frame first = TimeRewindContainers.capture(player);
                helper.assertTrue(first.complete() && first.cells().containsKey(changed) && first.cells().containsKey(quiet),
                        "The first capture holds both chests");
                ((ChestBlockEntity) helper.getLevel().getBlockEntity(changed)).setItem(0, new ItemStack(Items.DIAMOND, 3));
                TimeRewindContainers.Frame second = TimeRewindContainers.capture(player);
                helper.assertTrue(second.cells().get(changed).data() != first.cells().get(changed).data()
                                && second.cells().get(changed).data().toString().contains("diamond"),
                        "A chest that changed is saved again, with what it holds now");
                helper.assertTrue(second.cells().get(quiet).data() == first.cells().get(quiet).data(),
                        "A chest that did not change shares the data it was saved with");
                helper.succeed();
            } finally {
                TimeRewindService.forget(player);
                TimeRewindContainers.forget(player.getUUID());
                player.serverLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
            }
        });
    }

    /**
     * A rewind refills containers in the world its frame was recorded in while the rewinder may still stand in another.
     * {@code WorldMutationPolicy.mayUse} asks claims with a right-click, which takes its world from the player, so for a
     * block in another world it refuses without asking: a claimed Overworld chest was reset from the Nether.
     */
    @GameTest(template = "rewind_empty", batch = "RewindContainerGameTests.anotherWorldsBlockIsRefusedWithoutAskingClaims")
    public static void anotherWorldsBlockIsRefusedWithoutAskingClaims(GameTestHelper helper) {
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        helper.assertTrue(nether != null, "Test requires a Nether");
        ServerPlayer player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "rewind-worlds"));
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 2, 1))));
        helper.getLevel().addNewPlayer(player);
        BlockPos there = new BlockPos(player.getBlockX(), 64, player.getBlockZ());
        ChunkPos chunk = new ChunkPos(there);
        boolean wasForced = nether.getForcedChunks().contains(chunk.toLong());
        nether.setChunkForced(chunk.x, chunk.z, true);
        nether.getChunk(chunk.x, chunk.z); // loaded, so only the world check can refuse it
        int[] clicks = {0};
        java.util.function.Consumer<PlayerInteractEvent.RightClickBlock> count = event -> { if (event.getEntity() == player) clicks[0]++; };
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, PlayerInteractEvent.RightClickBlock.class, count);
        try {
            helper.assertTrue(nether.hasChunkAt(there), "The Nether spot is loaded");
            helper.assertTrue(!WorldMutationPolicy.mayUse(player, nether, there), "A block in another world than the player's is refused");
            helper.assertTrue(clicks[0] == 0, "and no right-click was forged for the player's own world: " + clicks[0]);
            helper.succeed();
        } finally {
            NeoForge.EVENT_BUS.unregister(count);
            if (!wasForced) nether.setChunkForced(chunk.x, chunk.z, false);
            player.serverLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
        }
    }
}
