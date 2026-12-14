package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.compat.worn.WornGear;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/**
 * Rewind puts what you wore in other mods' slots (Curios, Accessories, a Traveler's Backpack) back as it was then
 * ({@code compat/worn/WornGear.snapshot} and {@code restore}). The Curios cases run only with {@code -- -Pcurios}, which
 * loads Curios and the test-only ring slot in {@code src/gametest/resources/data/heroesevolved/curios}; without it they
 * check that a rewind records no worn gear and leaves those slots alone.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class RewindWornGameTests {
    private static ServerPlayer rewinder(GameTestHelper helper) {
        ServerPlayer player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "worn-rewind-test")) {
            // FakePlayers ignore connection teleports; move them directly.
            @Override public void teleportTo(net.minecraft.server.level.ServerLevel level, double x, double y, double z, float yaw, float pitch) {
                absMoveTo(x, y, z, yaw, pitch);
            }
        };
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 2, 1))));
        helper.getLevel().addNewPlayer(player);
        player.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_INTRO_HISTORY,
                com.jayptucker.heroesevolved.intro.PowerIntroHistory.empty().with(ModAbilities.TIME_MANIPULATION_ID));
        PlayerAbilityService.replaceWithAbility(player, ModAbilities.TIME_MANIPULATION_ID);
        PlayerProgressionService.setLevel(player, 4);
        TimeRewindBlocks.track(player);
        return player;
    }

    private static void remove(ServerPlayer player) {
        com.jayptucker.heroesevolved.PowerOwnershipTestSupport.release(player);
        TimeRewindService.forget(player);
        player.serverLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
    }

    /** Wears {@code stack} in the first Curios slot, as {@link WornGear#give} would put it back; false if there is none. */
    private static boolean wear(ServerPlayer p, ItemStack stack) {
        CompoundTag e = new CompoundTag();
        e.putString("Kind", "curios");
        e.putInt("Box", 0);
        e.putInt("Slot", 0);
        e.put("Item", stack.save(p.registryAccess()));
        ListTag one = new ListTag();
        one.add(e);
        return WornGear.restore(p, one, p.registryAccess()).isEmpty();
    }

    /** How many of {@code item} {@code p} wears in other mods' slots. */
    private static int worn(ServerPlayer p, net.minecraft.world.item.Item item) {
        ListTag now = WornGear.snapshot(p, p.registryAccess());
        int n = 0;
        if (now != null) for (Tag t : now) {
            ItemStack s = ItemStack.parseOptional(p.registryAccess(), ((CompoundTag) t).getCompound("Item"));
            if (s.is(item)) n += s.getCount();
        }
        return n;
    }

    @GameTest(template = "rewind_empty", batch = "RewindWornGameTests.swapped")
    public static void rewindPutsBackTheBaubleWornThenAndTakesAwayTheOneWornNow(GameTestHelper helper) {
        ServerPlayer player = rewinder(helper);
        try {
            long now = helper.getLevel().getServer().overworld().getGameTime();
            if (!ModList.get().isLoaded("curios")) {
                // Without those mods nothing is recorded, and the rewind still puts the inventory back.
                player.getInventory().add(new ItemStack(Items.DIAMOND, 3));
                TimeRewindService.record(player, now - 300);
                helper.assertTrue(WornGear.snapshot(player, player.registryAccess()) == null, "No bauble mod: nothing to record");
                helper.assertTrue(!TimeRewindEntities.tag(player).contains(TimeRewindEntities.WORN), "The rewind keeps no worn gear");
                player.getInventory().clearContent();
                TimeRewindService.record(player, now - 5);
                helper.assertTrue(TimeRewindService.rewind(player), "Rewind");
                helper.assertTrue(player.getInventory().countItem(Items.DIAMOND) == 3, "The inventory comes back as before");
                helper.succeed();
                return;
            }
            // Fifteen seconds ago: a gold "ring" in the ring slot.
            helper.assertTrue(wear(player, new ItemStack(Items.GOLD_INGOT)), "The test ring slot takes it (is the slot loaded?)");
            helper.assertTrue(worn(player, Items.GOLD_INGOT) == 1, "Wearing the gold ring");
            TimeRewindService.record(player, now - 300);
            helper.assertTrue(TimeRewindEntities.tag(player).contains(TimeRewindEntities.WORN), "The rewind records what is worn");
            // Since then the gold ring was swapped for an emerald one.
            helper.assertTrue(wear(player, new ItemStack(Items.EMERALD)), "Swapped for the emerald ring");
            TimeRewindService.record(player, now - 5);
            helper.assertTrue(TimeRewindService.rewind(player), "Rewind");
            helper.assertTrue(worn(player, Items.GOLD_INGOT) == 1, "The gold ring is back in its slot");
            helper.assertTrue(worn(player, Items.EMERALD) == 0 && player.getInventory().countItem(Items.EMERALD) == 0,
                    "And the emerald ring is gone again, not duplicated into the inventory");
            helper.succeed();
        } finally { remove(player); }
    }

    @GameTest(template = "rewind_empty", batch = "RewindWornGameTests.emptied")
    public static void aBaubleTakenOffSinceIsWornAgainAndOneOnlyPutOnSinceComesOff(GameTestHelper helper) {
        ServerPlayer player = rewinder(helper);
        try {
            if (!ModList.get().isLoaded("curios")) { helper.succeed(); return; }
            long now = helper.getLevel().getServer().overworld().getGameTime();
            // Then: nothing worn in the slot.
            TimeRewindService.record(player, now - 300);
            helper.assertTrue(worn(player, Items.GOLD_INGOT) == 0, "Nothing worn then");
            // Since then: a ring put on.
            helper.assertTrue(wear(player, new ItemStack(Items.GOLD_INGOT)), "Put a ring on");
            TimeRewindService.record(player, now - 150);
            // And then taken off and left in the inventory.
            helper.assertTrue(WornGear.restore(player, new ListTag(), player.registryAccess()).isEmpty(), "Took it off");
            player.getInventory().add(new ItemStack(Items.GOLD_INGOT));
            TimeRewindService.record(player, now - 5);
            helper.assertTrue(TimeRewindService.rewind(player, 15), "Rewind fifteen seconds");
            helper.assertTrue(worn(player, Items.GOLD_INGOT) == 0 && player.getInventory().countItem(Items.GOLD_INGOT) == 0,
                    "Back before the ring was put on: not worn, not carried");
            helper.succeed();
        } finally { remove(player); }
    }
}
