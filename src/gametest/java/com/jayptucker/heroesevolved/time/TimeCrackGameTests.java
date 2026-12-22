package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.energy.StaminaDrain;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Sylar's dying strike (2.0 part one; docs/relics.md, docs/space-time-manipulation.md): Hiro's sword shatters wherever
 * it is, the shards stay, and time is cracked for good: the way back is closed, Freeze gives out early and stutters, and
 * slowed time costs more.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class TimeCrackGameTests {
    private static ItemStack sword() { return new ItemStack(ModItems.HIRO_SWORD.get()); }
    private static boolean shards(ItemStack stack) { return stack.is(ModItems.HIRO_SWORD_SHARDS.get()); }

    @GameTest(template = "rewind_empty", batch = "time.crack.everywhere")
    public static void theStrikeShattersTheSwordWhereverItIs(GameTestHelper h) {
        var server = h.getLevel().getServer();
        TimeCrack.mend(server);
        try (var scene = new TimeJoinGameTests.Scene(h)) {
            ServerPlayer holder = scene.traveller(2, 2);
            holder.getInventory().setItem(5, sword());
            ServerPlayer keeper = scene.traveller(5, 2);
            keeper.getEnderChestInventory().setItem(3, sword());
            ServerPlayer packer = scene.traveller(8, 2);
            ItemStack box = new ItemStack(Items.SHULKER_BOX);
            NonNullList<ItemStack> inside = NonNullList.withSize(27, ItemStack.EMPTY);
            inside.set(11, sword());
            inside.set(12, new ItemStack(Items.DIAMOND, 4));
            box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(inside));
            packer.getInventory().setItem(0, box);
            // In a bundle, and in a bundle in a box.
            ItemStack bundle = new ItemStack(Items.BUNDLE), deep = new ItemStack(Items.SHULKER_BOX);
            bundle.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(java.util.List.of(sword())));
            NonNullList<ItemStack> boxed = NonNullList.withSize(27, ItemStack.EMPTY);
            boxed.set(2, bundle.copy());
            deep.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(boxed));
            ServerPlayer bundler = scene.traveller(8, 5);
            bundler.getInventory().setItem(1, bundle);
            bundler.getInventory().setItem(2, deep);
            ItemEntity lying = new ItemEntity(h.getLevel(), h.absolutePos(new BlockPos(3, 2, 6)).getX() + .5, h.absolutePos(new BlockPos(3, 2, 6)).getY(),
                    h.absolutePos(new BlockPos(3, 2, 6)).getZ() + .5, sword());
            lying.setNeverPickUp();
            h.getLevel().addFreshEntity(lying);
            h.assertTrue(TimeCrack.carries(holder) && TimeCrack.carries(packer) && TimeCrack.carries(bundler) && !TimeCrack.carries(keeper),
                    "The strike reaches for whoever carries it (a bag in the pack counts; the ender chest is not carried)");

            var reached = TimeCrack.crack(server);
            h.assertTrue(TimeCrack.cracked(server), "Time is cracked");
            h.assertTrue(reached.contains(holder) && reached.contains(packer) && reached.contains(keeper), "Everyone whose sword it was: " + reached.size());
            h.assertTrue(shards(holder.getInventory().getItem(5)), "In the pack: shards in the same slot");
            h.assertTrue(shards(keeper.getEnderChestInventory().getItem(3)), "In the ender chest too");
            var after = packer.getInventory().getItem(0).get(DataComponents.CONTAINER);
            NonNullList<ItemStack> now = NonNullList.withSize(27, ItemStack.EMPTY);
            after.copyInto(now);
            h.assertTrue(shards(now.get(11)) && now.get(12).is(Items.DIAMOND) && now.get(12).getCount() == 4,
                    "In a bag, slot for slot, and nothing else in it touched");
            h.assertTrue(shards(bundler.getInventory().getItem(1).get(DataComponents.BUNDLE_CONTENTS).getItemUnsafe(0)), "In a bundle");
            h.assertTrue(shards(bundler.getInventory().getItem(2).get(DataComponents.CONTAINER).getStackInSlot(2).get(DataComponents.BUNDLE_CONTENTS).getItemUnsafe(0)),
                    "In a bundle in a box");
            h.assertTrue(shards(lying.getItem()), "On the ground, where it lies");
            h.assertTrue(TimeCrack.crack(server).isEmpty(), "Once a world");

            // A chest that held it, opened for the first time since.
            var chest = new SimpleContainer(27);
            chest.setItem(4, sword());
            var menu = ChestMenu.threeRows(1, holder.getInventory(), chest);
            TimeCrack.opened(new PlayerContainerEvent.Open(holder, menu));
            h.assertTrue(shards(chest.getItem(4)), "In a chest, the first time it is opened");
            lying.discard();
        } finally {
            TimeCrack.mend(server);
        }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "time.crack.away")
    public static void anOwnerAwayFindsItInPiecesAtLogin(GameTestHelper h) {
        var server = h.getLevel().getServer();
        TimeCrack.mend(server);
        try (var scene = new TimeJoinGameTests.Scene(h)) {
            TimeCrack.crack(server);
            ServerPlayer away = scene.traveller(2, 2);
            away.getInventory().setItem(7, sword());
            TimeCrack.login(new PlayerEvent.PlayerLoggedInEvent(away));
            h.assertTrue(shards(away.getInventory().getItem(7)), "Their sword is in pieces as they come back");
            h.assertTrue(TimeCrack.status(server).startsWith("Time is cracked"), "The console says so");
            h.assertTrue(TimeCrack.mend(server) && !TimeCrack.cracked(server) && shards(away.getInventory().getItem(7)),
                    "Mending time (for testing) leaves the shards shards");
        } finally {
            TimeCrack.mend(server);
        }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "time.crack.power")
    public static void crackedTimeClosesTheWayBackAndWeakensTheRest(GameTestHelper h) {
        var server = h.getLevel().getServer();
        TimeCrack.mend(server);
        try (var scene = new TimeJoinGameTests.Scene(h)) {
            ServerPlayer p = scene.traveller(2, 2);
            com.jayptucker.heroesevolved.progression.PlayerProgressionService.setPowerLevel(p, 12);
            TimeStopService.start(p, 5);
            int whole = TimeStopService.remaining(p);
            TimeStopService.stop(p);
            TimeSlowService.start(p, 0);
            double slowWhole = StaminaDrain.rate(p);
            TimeSlowService.stop(p);

            TimeCrack.crack(server);
            String refused = com.jayptucker.heroesevolved.time.wayback.WayBack.begin(p, true);
            h.assertTrue(refused != null && refused.contains("cracked"), "The way back is closed, even from the console: " + refused);
            TimeStopService.start(p, 5);
            int cracked = TimeStopService.remaining(p);
            h.assertTrue(cracked == Math.max(20, (int) (whole * TimeGeometry.CRACKED_SHORT)) && cracked < whole,
                    "Freeze gives out early: " + cracked + " of " + whole + " ticks");
            TimeStopService.stop(p);
            int lapses = 0;
            for (int age = 1; age <= TimeGeometry.CRACKED_STUTTER_EVERY * 4; age++) if (TimeGeometry.lapsing(age)) lapses++;
            h.assertTrue(lapses == 4 * TimeGeometry.CRACKED_STUTTER_TICKS && !TimeGeometry.lapsing(1), "And it stutters, a few ticks in every "
                    + TimeGeometry.CRACKED_STUTTER_EVERY);
            TimeSlowService.start(p, 0);
            double slowCracked = StaminaDrain.rate(p);
            TimeSlowService.stop(p);
            h.assertTrue(Math.abs(slowCracked - slowWhole * TimeGeometry.CRACKED_SLOW_COST) < 1e-6,
                    "Slowed time costs more: " + slowCracked + " against " + slowWhole);
        } finally {
            TimeCrack.mend(server);
        }
        h.succeed();
    }
}
