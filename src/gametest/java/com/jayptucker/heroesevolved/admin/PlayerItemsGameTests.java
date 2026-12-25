package com.jayptucker.heroesevolved.admin;

import com.jayptucker.heroesevolved.compat.worn.WornGear;
import com.jayptucker.heroesevolved.network.AdminActionPayload;
import com.jayptucker.heroesevolved.network.AdminActionPayload.Action;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static com.jayptucker.heroesevolved.admin.OfflineAdminGameTests.*;

/**
 * An admin opens somebody's inventory and takes from it: every slot, what they wear in other mods' slots, nothing made or lost on
 * the way, and nothing taken from a body the server has let go of. {@code -- -Pcurios} runs it on a real Curios slot too (the
 * test-only ring in {@code src/gametest/resources/data/heroesevolved/curios}).
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class PlayerItemsGameTests {
    private static final int HOTBAR = 27, HEAD = 36, OFF_HAND = 40, WORN = PlayerItemsMenu.THEIRS, MINE = PlayerItemsMenu.MINE;

    private record Two(MinecraftServer server, ServerPlayer admin, ServerPlayer other) implements AutoCloseable {
        @Override public void close() {
            server.getPlayerList().getOps().remove(admin.getGameProfile());
            remove(server, admin);
            remove(server, other);
        }
    }
    private static Two two(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        var other = online(h, new GameProfile(UUID.randomUUID(), "items-other"));
        index(server).put(other.getUUID(), other);
        listed(server).add(other);
        return new Two(server, operator(h), other);
    }
    private static PlayerItemsMenu open(Two t, List<WornGear.Kind> kinds, java.util.function.Supplier<List<WornGear.Place>> worn) {
        var menu = new PlayerItemsMenu(1, t.admin.getInventory(), t.other, kinds, worn);
        t.admin.containerMenu = menu;
        return menu;
    }
    private static PlayerItemsMenu open(Two t) { return open(t, WornGear.kinds(t.other), () -> WornGear.places(t.other)); }
    /** {@code count} slots of a mod's, over {@code box}, that take nothing but diamonds. */
    private static List<WornGear.Place> places(Container box, int count) {
        List<WornGear.Place> out = new ArrayList<>();
        for (int i = 0; i < count; i++) out.add(new WornGear.Place("test:ring", i == count - 1, box, i, s -> s.is(Items.DIAMOND)));
        return out;
    }
    private static final List<WornGear.Kind> RINGS = List.of(new WornGear.Kind("test:ring", "test.ring", null));

    private static int count(Item item, Container... boxes) {
        int n = 0;
        for (Container box : boxes) n += box.countItem(item);
        return n;
    }
    private static void shift(PlayerItemsMenu menu, int slot, ServerPlayer p) { menu.clicked(slot, 0, ClickType.QUICK_MOVE, p); }
    private static void click(PlayerItemsMenu menu, int slot, ServerPlayer p) { menu.clicked(slot, 0, ClickType.PICKUP, p); }

    @GameTest(template = "rewind_empty", batch = "admin.items", timeoutTicks = 40)
    public static void everySlotOfTheirsCanBeTakenAndPutBack(GameTestHelper h) {
        try (Two t = two(h)) {
            var theirs = t.other.getInventory();
            var mine = t.admin.getInventory();
            theirs.setItem(9, new ItemStack(Items.DIAMOND, 40));
            theirs.setItem(0, new ItemStack(Items.IRON_SWORD));
            theirs.setItem(39, new ItemStack(Items.IRON_HELMET));
            theirs.setItem(36, new ItemStack(Items.IRON_BOOTS));
            theirs.setItem(40, new ItemStack(Items.SHIELD));
            var menu = open(t);
            h.assertTrue(menu.getSlot(HEAD).getItem().is(Items.IRON_HELMET) && menu.getSlot(HEAD + 3).getItem().is(Items.IRON_BOOTS) && menu.getSlot(HOTBAR).getItem().is(Items.IRON_SWORD), "Armor from the head down, and the hotbar");
            for (int slot : new int[] {0, HOTBAR, HEAD, HEAD + 3, OFF_HAND}) shift(menu, slot, t.admin);
            h.assertTrue(theirs.isEmpty(), "Shift-click takes from every one of their slots");
            h.assertTrue(count(Items.DIAMOND, mine) == 40 && count(Items.IRON_SWORD, mine) == 1 && count(Items.IRON_HELMET, mine) == 1 && count(Items.IRON_BOOTS, mine) == 1 && count(Items.SHIELD, mine) == 1, "And it is all with the admin");

            // Half a stack by right-click, put in their hotbar by hand; the rest dropped back in their pack.
            int from = MINE + mine.findSlotMatchingItem(new ItemStack(Items.DIAMOND)) - 9;
            menu.clicked(from, 1, ClickType.PICKUP, t.admin);
            click(menu, HOTBAR + 3, t.admin);
            h.assertTrue(theirs.getItem(3).getCount() == 20 && count(Items.DIAMOND, mine) == 20 && menu.getCarried().isEmpty(), "Put back where the admin clicks");
            shift(menu, from, t.admin);
            h.assertTrue(count(Items.DIAMOND, theirs) == 40 && count(Items.DIAMOND, mine) == 0, "Shift-click on the admin's own gives it to them");

            menu.setCarried(new ItemStack(Items.STICK));
            click(menu, HEAD, t.admin);
            h.assertTrue(theirs.getItem(39).isEmpty() && menu.getCarried().is(Items.STICK), "A stick is no helmet");
            menu.setCarried(new ItemStack(Items.IRON_HELMET));
            click(menu, HEAD, t.admin);
            h.assertTrue(theirs.getItem(39).is(Items.IRON_HELMET), "A helmet is");
        }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "admin.items", timeoutTicks = 40)
    public static void aFullPackTakesWhatFitsAndLosesNothing(GameTestHelper h) {
        try (Two t = two(h)) {
            var mine = t.admin.getInventory();
            for (int i = 0; i < 36; i++) mine.setItem(i, new ItemStack(Items.DIRT, 64));
            mine.setItem(12, new ItemStack(Items.DIAMOND, 60));
            var box = new SimpleContainer(3);
            box.setItem(1, new ItemStack(Items.DIAMOND, 9));
            t.other.getInventory().setItem(20, new ItemStack(Items.DIAMOND, 10));
            var menu = open(t, RINGS, () -> places(box, 3));
            shift(menu, 11, t.admin);
            h.assertTrue(mine.getItem(12).getCount() == 64 && t.other.getInventory().getItem(20).getCount() == 6, "Four more fit; six stay theirs");
            shift(menu, 11, t.admin);
            shift(menu, WORN + 1, t.admin);
            h.assertTrue(count(Items.DIAMOND, mine, t.other.getInventory(), box) == 79 && box.getItem(1).getCount() == 9, "With no room nothing moves, and nothing is lost");
            menu.clicked(WORN + 1, 0, ClickType.THROW, t.admin);
            h.assertTrue(box.getItem(1).getCount() == 8, "One thrown out of a worn slot leaves the rest");
            menu.setCarried(new ItemStack(Items.DIAMOND, 50));
            menu.clicked(WORN + 2, 0, ClickType.PICKUP_ALL, t.admin);
            h.assertTrue(menu.getCarried().getCount() == 64 && count(Items.DIAMOND, mine, t.other.getInventory(), box) == 64, "A double-click gathers without making any");
        }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "admin.items", timeoutTicks = 40)
    public static void whatTheyWearInOtherModsSlots(GameTestHelper h) {
        try (Two t = two(h)) {
            var box = new SimpleContainer(40);
            int[] size = {40};
            box.setItem(0, new ItemStack(Items.DIAMOND));
            box.setItem(35, new ItemStack(Items.EMERALD));
            var menu = open(t, RINGS, () -> places(box, size[0]));
            h.assertTrue(menu.wears() && menu.pages() == 2 && menu.called(menu.getSlot(WORN)).getString().equals("Ring"), "Two pages, and each slot by its name");
            shift(menu, WORN, t.admin);
            h.assertTrue(box.getItem(0).isEmpty() && count(Items.DIAMOND, t.admin.getInventory()) == 1, "Taken off them");

            menu.clickMenuButton(t.admin, PlayerItemsMenu.ON);
            menu.clickMenuButton(t.admin, PlayerItemsMenu.ON);
            menu.broadcastChanges();
            h.assertTrue(menu.page() == 1 && menu.getSlot(WORN + 5).getItem().is(Items.EMERALD), "The second page, and no further");
            h.assertTrue(menu.getSlot(WORN + 9).isActive() && !menu.getSlot(WORN + 10).isActive() && menu.called(menu.getSlot(WORN + 10)) == null, "It ends where their slots do");
            h.assertTrue(menu.called(menu.getSlot(WORN + 9)).getString().equals("Ring (only for looks)"), "One only for looks says so");
            click(menu, WORN + 5, t.admin);
            h.assertTrue(menu.getCarried().is(Items.EMERALD) && box.getItem(35).isEmpty(), "Picked up by hand");
            click(menu, WORN + 5, t.admin);
            h.assertTrue(menu.getCarried().is(Items.EMERALD) && box.isEmpty(), "The mod says what may be worn there");
            menu.setCarried(new ItemStack(Items.DIAMOND, 5));
            click(menu, WORN + 5, t.admin);
            h.assertTrue(box.getItem(35).getCount() == 1 && menu.getCarried().getCount() == 4, "One goes in a slot");
            click(menu, WORN + 10, t.admin);
            h.assertTrue(menu.getCarried().getCount() == 4, "Nothing goes in a slot that isn't there");

            // A belt taken off took slots with it: the page that had them is gone.
            size[0] = 3;
            menu.broadcastChanges();
            h.assertTrue(menu.pages() == 1 && menu.page() == 0 && menu.getSlot(WORN + 2).isActive() && !menu.getSlot(WORN + 3).isActive(), "The slots follow what they have now");
        }
        h.succeed();
    }

    /** Taking from a body the server has replaced would double everything in it: the new one holds the same stacks. */
    @GameTest(template = "rewind_empty", batch = "admin.items", timeoutTicks = 40)
    public static void itClosesWhenTheyAreGone(GameTestHelper h) {
        try (Two t = two(h)) {
            var menu = open(t);
            h.assertTrue(menu.stillValid(t.admin), "Open while they are here, however far away");
            index(t.server).put(t.other.getUUID(), t.admin);
            h.assertFalse(menu.stillValid(t.admin), "Another body has their name now (they came back from a death or the End)");
            index(t.server).remove(t.other.getUUID());
            h.assertFalse(menu.stillValid(t.admin), "They left");
            index(t.server).put(t.other.getUUID(), t.other);
            t.other.setHealth(0);
            h.assertFalse(menu.stillValid(t.admin), "They died");
            h.assertTrue(PlayerItemsMenu.open(t.admin, t.other).contains("is dead"), "And it won't open on them");
            t.other.setHealth(20);
            t.server.getPlayerList().getOps().remove(t.admin.getGameProfile());
            h.assertFalse(menu.stillValid(t.admin), "An admin who no longer is one");
        }
        h.succeed();
    }

    /** Their open backpack would write what was in it back into a stack that has left them. */
    @GameTest(template = "rewind_empty", batch = "admin.items", timeoutTicks = 40)
    public static void whatTheyHaveOpenIsClosedBeforeABagIsTaken(GameTestHelper h) {
        try (Two t = two(h)) {
            t.other.getInventory().setItem(9, new ItemStack(Items.DIRT, 5));
            t.other.getInventory().setItem(10, new ItemStack(Items.SHULKER_BOX));
            t.other.containerMenu = ChestMenu.threeRows(7, t.other.getInventory());
            var menu = open(t);
            shift(menu, 0, t.admin);
            h.assertTrue(t.other.containerMenu != t.other.inventoryMenu, "Dirt holds nothing: they aren't disturbed");
            shift(menu, 1, t.admin);
            h.assertTrue(t.other.containerMenu == t.other.inventoryMenu && count(Items.SHULKER_BOX, t.admin.getInventory()) == 1, "Theirs is closed first, then the box taken");
        }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "admin.items", timeoutTicks = 40)
    public static void onlyAnAdminAndOnlySomebodyElseWhoIsHere(GameTestHelper h) throws Exception {
        MinecraftServer server = h.getLevel().getServer();
        GameProfile away = saved(h, "ItemsAway");
        try (Two t = two(h)) {
            AdminService.handle(t.other, AdminActionPayload.of(Action.OPEN_INVENTORY, t.admin.getUUID()));
            h.assertTrue(t.other.containerMenu == t.other.inventoryMenu, "Nobody else opens anything");
            // (The operator must be found by UUID, as anybody online is.)
            index(server).put(t.admin.getUUID(), t.admin);
            h.assertTrue(AdminService.request(server, t.admin, "op", AdminActionPayload.of(Action.OPEN_INVENTORY, t.admin.getUUID())).startsWith("That's you"), "Not one's own: a stack moved onto itself would double");
            h.assertTrue(AdminService.request(server, null, "console", AdminActionPayload.of(Action.OPEN_INVENTORY, t.other.getUUID())).contains("operator"), "The console has nowhere to put it");
            String said = AdminService.request(server, t.admin, "op", AdminActionPayload.of(Action.OPEN_INVENTORY, away.getId()));
            h.assertTrue(said.contains("offline") && OfflineEdits.get(server).pending(away.getId()).isEmpty(), "Somebody offline can't be opened, and nothing waits for them: " + said);
            var rows = new AdminLayout.Rows() {
                @Override public String title(String row) { return null; }
                @Override public List<String> buttons(String row) { return List.of(); }
            };
            for (String words : new String[] {"open inventory", "baubles", "take items"})
                h.assertTrue(AdminLayout.find(words, AdminLayout.Side.NEW, rows).stream().anyMatch(f -> f.part() == AdminLayout.Part.TRAVEL), "The search finds it by \"" + words + "\"");
        } finally { cleanUp(server, away); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "admin.items", timeoutTicks = 40)
    public static void aRealCuriosSlot(GameTestHelper h) {
        try (Two t = two(h)) {
            if (!ModList.get().isLoaded("curios")) {
                h.assertTrue(WornGear.kinds(t.other).isEmpty() && WornGear.places(t.other).isEmpty() && !open(t).wears(), "Without such a mod there is only their inventory");
                h.succeed();
                return;
            }
            var kinds = WornGear.kinds(t.other);
            h.assertTrue(kinds.stream().anyMatch(k -> k.id().equals("curios:rewind_ring") && k.icon() != null), "The ring slot, with its picture: " + kinds);
            var ring = WornGear.places(t.other).stream().filter(p -> p.kind().equals("curios:rewind_ring") && !p.looks()).findFirst().orElseThrow();
            var gold = new ItemStack(Items.GOLD_NUGGET);
            gold.set(DataComponents.CUSTOM_NAME, Component.literal("Their ring"));
            ring.set(gold.copy());
            var menu = open(t);
            int at = -1;
            for (int i = 0; i < PlayerItemsMenu.WORN; i++) if (menu.getSlot(WORN + i).getItem().is(Items.GOLD_NUGGET)) at = WORN + i;
            h.assertTrue(at > 0 && menu.called(menu.getSlot(at)) != null, "Shown among what they wear");
            click(menu, at, t.admin);
            h.assertTrue(ring.get().isEmpty() && ItemStack.matches(menu.getCarried(), gold), "Off them, with its name, and in the admin's hand");
            h.assertTrue(WornGear.worn(t.other).isEmpty(), "Curios itself has nothing left on them");
            menu.setCarried(new ItemStack(Items.DIRT));
            click(menu, at, t.admin);
            h.assertTrue(ring.get().isEmpty() && menu.getCarried().is(Items.DIRT), "Curios says dirt is no ring");
        }
        h.succeed();
    }
}
