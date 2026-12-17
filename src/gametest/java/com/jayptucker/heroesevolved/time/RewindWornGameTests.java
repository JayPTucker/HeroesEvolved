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
 * Rewind puts what you wore in other mods' slots (Curios, Accessories, a Traveler's Backpack, Backpacked's backpacks) back
 * as it was then ({@code compat/worn/WornGear.snapshot} and {@code restore}). The Curios cases run only with
 * {@code -- -Pcurios}, which loads Curios and the test-only ring slot in
 * {@code src/gametest/resources/data/heroesevolved/curios}; without it they check that a rewind records no worn gear and
 * leaves those slots alone. The Backpacked cases (a death drops the backpack, or its Recall augment sends it to a shelf)
 * run only with {@code -- -Pbackpacked}, which loads the real Backpacked and Framework.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class RewindWornGameTests {
    private static ServerPlayer rewinder(GameTestHelper helper) {
        ServerPlayer player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "worn-rewind-test")) {
            @Override public boolean isInvulnerableTo(net.minecraft.world.damagesource.DamageSource source) { return false; }
            // FakePlayers skip death entirely; a real player's death starts with this event.
            @Override public void die(net.minecraft.world.damagesource.DamageSource source) {
                net.neoforged.neoforge.common.CommonHooks.onLivingDeath(this, source);
            }
            // FakePlayers ignore connection teleports; move them directly.
            @Override public void teleportTo(net.minecraft.server.level.ServerLevel level, double x, double y, double z, float yaw, float pitch) {
                absMoveTo(x, y, z, yaw, pitch);
            }
        };
        try {
            // New players are briefly protected from harm after spawning; the death cases need them mortal at once.
            var grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true); grace.setInt(player, 0);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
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
                // With Backpacked loaded (-Pbackpacked) its empty slots are recorded as an empty list.
                ListTag none = WornGear.snapshot(player, player.registryAccess());
                helper.assertTrue(ModList.get().isLoaded("backpacked") ? none.isEmpty() : none == null, "No bauble mod: nothing to record");
                helper.assertTrue(TimeRewindEntities.tag(player).getList(TimeRewindEntities.WORN, Tag.TAG_COMPOUND).isEmpty(), "The rewind keeps no worn gear");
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

    // ------------------------------------------------------------------
    // Backpacked (-Pbackpacked): what the play pack wears its backpacks in
    // ------------------------------------------------------------------

    /** A Backpacked backpack holding three diamonds; with a Recall augment bound to the shelf at {@code shelf} if given. */
    private static ItemStack backpack(ServerPlayer p, BlockPos shelf) {
        String recall = shelf == null ? "" : ",\"backpacked:unlockable_augment_bays\":{slots:[0],maxSlots:3},"
                + "\"backpacked:augments\":{first:{type:\"backpacked:recall\",shelf_key:{key:\""
                + p.level().dimension().location() + "\",position:" + shelf.asLong() + "L}}}";
        try {
            return ItemStack.parse(p.registryAccess(), net.minecraft.nbt.TagParser.parseTag("{id:\"backpacked:backpack\",count:1,"
                    + "components:{\"minecraft:container\":[{slot:0,item:{id:\"minecraft:diamond\",count:3}}]" + recall + "}}")).orElseThrow();
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) { throw new AssertionError(e); }
    }

    /** Equips {@code pack} in Backpacked's first backpack slot, as {@link WornGear#give} would put it back. */
    private static boolean equip(ServerPlayer p, ItemStack pack) {
        CompoundTag e = new CompoundTag();
        e.putString("Kind", "backpacked");
        e.putInt("Slot", 0);
        e.put("Item", pack.save(p.registryAccess()));
        ListTag one = new ListTag();
        one.add(e);
        return WornGear.restore(p, one, p.registryAccess()).isEmpty();
    }

    /** How many diamonds are inside the backpacks {@code p} has equipped. */
    private static int diamondsWorn(ServerPlayer p) {
        ListTag now = WornGear.snapshot(p, p.registryAccess());
        int n = 0;
        if (now != null) for (Tag t : now) {
            ItemStack s = ItemStack.parseOptional(p.registryAccess(), ((CompoundTag) t).getCompound("Item"));
            var contents = s.get(net.minecraft.core.component.DataComponents.CONTAINER);
            if (contents != null) n += contents.nonEmptyStream().filter(i -> i.is(Items.DIAMOND)).mapToInt(ItemStack::getCount).sum();
        }
        return n;
    }

    private static net.minecraft.world.item.Item backpackItem() {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("backpacked:backpack"));
    }

    /** The backpack on the Backpacked shelf at {@code at}, read from its saved data. */
    private static ItemStack onShelf(net.minecraft.server.level.ServerLevel level, BlockPos at) {
        var shelf = level.getBlockEntity(at);
        return shelf == null ? ItemStack.EMPTY
                : ItemStack.parseOptional(level.registryAccess(), shelf.saveWithoutMetadata(level.registryAccess()).getCompound("Backpack"));
    }

    /** Places a Backpacked shelf at {@code at}. */
    private static void shelf(net.minecraft.server.level.ServerLevel level, BlockPos at) {
        level.setBlockAndUpdate(at, net.minecraft.core.registries.BuiltInRegistries.BLOCK
                .get(net.minecraft.resources.ResourceLocation.parse("backpacked:oak_backpack_shelf")).defaultBlockState());
    }

    /**
     * Wears {@code pack}, records fifteen seconds ago, then dies the way a real death goes: the death event, then the loot
     * (where Backpacked takes the backpack off and drops or recalls it), the drops landing in the world.
     */
    private static java.util.List<net.minecraft.world.entity.item.ItemEntity> wearAndDie(GameTestHelper helper, ServerPlayer player, ItemStack pack) {
        long now = helper.getLevel().getServer().overworld().getGameTime();
        helper.assertTrue(equip(player, pack), "Backpacked takes the backpack in its first slot");
        helper.assertTrue(diamondsWorn(player) == 3, "Wearing the backpack with three diamonds in it");
        TimeRewindService.record(player, now - 300);
        TimeRewindService.record(player, now - 5);
        var source = helper.getLevel().damageSources().generic();
        player.hurt(source, 1000);
        helper.assertTrue(TimeRewindService.canRewindDeath(player), "The death can be rewound");
        var drops = new java.util.ArrayList<net.minecraft.world.entity.item.ItemEntity>();
        net.neoforged.neoforge.common.CommonHooks.onLivingDrops(player, source, drops, true);
        drops.forEach(helper.getLevel()::addFreshEntity);
        helper.assertTrue(worn(player, backpackItem()) == 0, "Backpacked took the backpack off as the body dropped its loot");
        player.setHealth(player.getMaxHealth());
        TimeRewindService.respawned(player);
        return drops;
    }

    @GameTest(template = "rewind_empty", batch = "RewindWornGameTests.backpackDropped")
    public static void aBackpackDroppedByADeathIsWornAgainWithItsContents(GameTestHelper helper) {
        if (!ModList.get().isLoaded("backpacked")) { helper.succeed(); return; }
        ServerPlayer player = rewinder(helper);
        try {
            var drops = wearAndDie(helper, player, backpack(player, null));
            helper.assertTrue(drops.stream().anyMatch(d -> d.getItem().is(backpackItem())), "With no Recall, the backpack is dropped");
            helper.assertTrue(TimeRewindService.rewind(player), "Rewind undoes the death");
            helper.assertTrue(worn(player, backpackItem()) == 1 && diamondsWorn(player) == 3, "The backpack is on their back again, diamonds and all");
            helper.assertTrue(drops.stream().allMatch(net.minecraft.world.entity.Entity::isRemoved), "And the dropped one is gone, not duplicated");
            helper.assertTrue(player.getInventory().countItem(backpackItem()) == 0, "Nor is a second one in the inventory");
            helper.succeed();
        } finally { remove(player); }
    }

    @GameTest(template = "rewind_empty", batch = "RewindWornGameTests.backpackQueued")
    public static void aBackpackStillOnItsWayToTheShelfIsCalledBack(GameTestHelper helper) {
        if (!ModList.get().isLoaded("backpacked")) { helper.succeed(); return; }
        ServerPlayer player = rewinder(helper);
        BlockPos shelf = helper.absolutePos(new BlockPos(3, 2, 3));
        try {
            shelf(helper.getLevel(), shelf);
            var drops = wearAndDie(helper, player, backpack(player, shelf));
            helper.assertTrue(drops.stream().noneMatch(d -> d.getItem().is(backpackItem())), "With Recall, the backpack is sent to the shelf, not dropped");
            // Recall delivers on the next tick: rewinding now finds it still queued.
            helper.assertTrue(TimeRewindService.rewind(player), "Rewind undoes the death");
            helper.assertTrue(worn(player, backpackItem()) == 1 && diamondsWorn(player) == 3, "The backpack is on their back again, diamonds and all");
        } catch (RuntimeException | AssertionError e) { remove(player); throw e; }
        helper.runAfterDelay(10, () -> {
            try {
                helper.assertTrue(onShelf(helper.getLevel(), shelf).isEmpty(), "The queued copy never reaches the shelf, so it isn't doubled");
                helper.assertTrue(worn(player, backpackItem()) == 1, "And they still wear theirs");
                helper.succeed();
            } finally { remove(player); }
        });
    }

    @GameTest(template = "rewind_empty", batch = "RewindWornGameTests.backpackShelved")
    public static void aBackpackRecalledToAFarShelfIsTakenOffIt(GameTestHelper helper) {
        if (!ModList.get().isLoaded("backpacked")) { helper.succeed(); return; }
        var level = helper.getLevel();
        ServerPlayer player = rewinder(helper);
        // Far beyond what the rewind records, so only the Recall undo can take it back.
        BlockPos shelf = helper.absolutePos(new BlockPos(1, 2, 1)).offset(160, 0, 0);
        net.minecraft.world.level.ChunkPos chunk = new net.minecraft.world.level.ChunkPos(shelf);
        try {
            level.setChunkForced(chunk.x, chunk.z, true);
            shelf(level, shelf);
            wearAndDie(helper, player, backpack(player, shelf));
            // Recall delivers on the level's next tick; run it now, so the rewind's recorded moments still line up.
            Object recall = level.getClass().getMethod("backpacked$getRecall").invoke(level);
            recall.getClass().getMethod("tick").invoke(recall);
            helper.assertTrue(onShelf(level, shelf).is(backpackItem()), "Recall put the backpack on the far shelf");
            helper.assertTrue(TimeRewindService.rewind(player), "Rewind undoes the death");
            helper.assertTrue(worn(player, backpackItem()) == 1 && diamondsWorn(player) == 3, "The backpack is on their back again, diamonds and all");
            helper.assertTrue(onShelf(level, shelf).isEmpty(), "And off the shelf, so it isn't doubled");
            helper.succeed();
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        } finally {
            remove(player);
            level.setBlockAndUpdate(shelf, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            level.setChunkForced(chunk.x, chunk.z, false);
        }
    }
}
