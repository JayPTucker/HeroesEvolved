package com.jayptucker.heroesevolved.admin;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.compat.worn.WornGear;
import com.jayptucker.heroesevolved.registry.ModMenus;
import com.mojang.datafixers.util.Pair;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Another player's belongings, open in front of an admin ({@code OPEN_INVENTORY}): pack, hotbar, armor, off hand, and every slot
 * Curios and Accessories give them ({@link WornGear#places}). These are the items themselves, not copies: what is taken is gone
 * from them in the same moment. (A telepath's look, {@code telepathy/MindsEyeMenu}, is the one made of copies.)
 * <p>
 * It never works on a body the server has let go of. A player who dies, leaves or comes back from the End is a new
 * {@link ServerPlayer} holding the same stacks, and taking from the old one would double them ({@link #here}).
 * <p>
 * Slots of other mods come and go with what is worn, so the {@link #WORN} slots here are windows onto a page of the list as it
 * is now. What kind each window shows is synced with them ({@link #kind}): the client needs neither mod to draw it.
 */
public final class PlayerItemsMenu extends AbstractContainerMenu {
    /** Their pack (27), hotbar (9), then head, chest, legs, feet and off hand; then the worn slots; then the admin's own 36. */
    public static final int THEIRS = 41, COLUMNS = 5, WORN = COLUMNS * 6, MINE = THEIRS + WORN;
    /** Where everything is on the screen, which draws round the slots. */
    public static final int LEFT = 8, OFF_HAND = LEFT + 4 * 18 + 9, ARMOR_Y = 21, PACK_Y = 43, HOTBAR_Y = 101, MINE_Y = 137, WORN_X = 183, WORN_Y = 33;
    public static final int BACK = 0, ON = 1;
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final ResourceLocation[] EMPTY = {InventoryMenu.EMPTY_ARMOR_SLOT_HELMET, InventoryMenu.EMPTY_ARMOR_SLOT_CHESTPLATE, InventoryMenu.EMPTY_ARMOR_SLOT_LEGGINGS, InventoryMenu.EMPTY_ARMOR_SLOT_BOOTS};

    /** Null on the client, which only draws what it is sent. */
    private final @Nullable ServerPlayer target;
    private final List<WornGear.Kind> kinds;
    private final Supplier<List<WornGear.Place>> worn;
    private List<WornGear.Place> places = List.of();
    /** The page, how many there are, then for each worn slot 0 (none) or 1 + twice its kind, + 1 for one only for looks. */
    private final ContainerData shown = new SimpleContainerData(2 + WORN);

    /** The client's. */
    public PlayerItemsMenu(int id, Inventory mine, RegistryFriendlyByteBuf buf) {
        this(id, mine, null, buf.readList(b -> new WornGear.Kind(b.readUtf(), b.readUtf(), b.readNullable(x -> x.readResourceLocation()))), List::of);
    }

    PlayerItemsMenu(int id, Inventory mine, @Nullable ServerPlayer target, List<WornGear.Kind> kinds, Supplier<List<WornGear.Place>> worn) {
        super(ModMenus.PLAYER_ITEMS.get(), id);
        this.target = target;
        this.kinds = kinds;
        this.worn = worn;
        Container theirs = target == null ? new SimpleContainer(THEIRS) : target.getInventory();
        LivingEntity wearer = target == null ? mine.player : target;
        for (int i = 0; i < 27; i++) addSlot(new Slot(theirs, 9 + i, LEFT + i % 9 * 18, PACK_Y + i / 9 * 18));
        for (int i = 0; i < 9; i++) addSlot(new Slot(theirs, i, LEFT + i * 18, HOTBAR_Y));
        for (int i = 0; i < 4; i++) addSlot(new ArmorPlace(theirs, wearer, i));
        addSlot(new Slot(theirs, 40, OFF_HAND, ARMOR_Y) {
            @Override public Pair<ResourceLocation, ResourceLocation> getNoItemIcon() { return Pair.of(InventoryMenu.BLOCK_ATLAS, InventoryMenu.EMPTY_ARMOR_SLOT_SHIELD); }
        });
        Container window = target == null ? new SimpleContainer(WORN) : new Window();
        for (int i = 0; i < WORN; i++) addSlot(new WornPlace(window, i));
        for (int i = 0; i < 27; i++) addSlot(new Slot(mine, 9 + i, LEFT + i % 9 * 18, MINE_Y + i / 9 * 18));
        for (int i = 0; i < 9; i++) addSlot(new Slot(mine, i, LEFT + i * 18, MINE_Y + 58));
        addDataSlots(shown);
        refresh();
    }

    /** Opens {@code target}'s belongings in front of {@code admin}. Returns what the menu says about it. */
    static String open(ServerPlayer admin, ServerPlayer target) {
        String name = target.getName().getString();
        // (Both halves would be one inventory, and a stack moved onto itself doubles.)
        if (admin == target) return "That's you: open your own inventory instead.";
        if (!target.isAlive()) return name + " is dead. What they carried is where they fell, unless they keep it.";
        List<WornGear.Kind> kinds = WornGear.kinds(target);
        boolean opened = admin.openMenu(new SimpleMenuProvider((id, mine, p) -> new PlayerItemsMenu(id, mine, target, kinds, () -> WornGear.places(target)), Component.literal(name)),
                buf -> buf.writeCollection(kinds, (b, kind) -> {
                    b.writeUtf(kind.id());
                    b.writeUtf(kind.name());
                    b.writeNullable(kind.icon(), (x, icon) -> x.writeResourceLocation(icon));
                })).isPresent();
        return !opened ? "Couldn't open " + name + "'s inventory."
                : "Opened " + name + "'s inventory" + (admin.isSpectator() ? ". You are in Spectator, so you can only look." : ".");
    }

    // ------------------------------------------------------------------
    // What is shown
    // ------------------------------------------------------------------

    public int page() { return shown.get(0); }
    public int pages() { return Math.max(1, shown.get(1)); }
    /** Whether this server has a mod that gives players more to wear. */
    public boolean wears() { return !kinds.isEmpty(); }

    /** What a worn slot is called, or null for one that isn't there. */
    public @Nullable Component called(Slot slot) {
        if (!(slot instanceof WornPlace place) || !place.isActive()) return null;
        WornGear.Kind kind = kind(place.getContainerSlot());
        String id = kind == null ? "" : kind.id().substring(kind.id().indexOf(':') + 1);
        id = id.substring(id.indexOf(':') + 1).replace('_', ' ').trim();
        Component name = kind == null || id.isEmpty() ? Component.literal("Worn")
                : Component.translatableWithFallback(kind.name(), Character.toUpperCase(id.charAt(0)) + id.substring(1));
        return shown.get(2 + place.getContainerSlot()) % 2 == 0 ? Component.empty().append(name).append(" (only for looks)") : name;
    }

    /** The kind of worn slot {@code i} shows, or null: none, or one that wasn't among them when this was opened. */
    private @Nullable WornGear.Kind kind(int i) {
        int at = (shown.get(2 + i) - 1) / 2;
        return shown.get(2 + i) > 0 && at < kinds.size() ? kinds.get(at) : null;
    }

    /** Asks again which slots they have: a belt taken off can take a ring's slot with it. */
    private void refresh() {
        if (target == null) return;
        places = worn.get();
        int pages = Math.max(1, (places.size() + WORN - 1) / WORN);
        shown.set(0, Math.min(page(), pages - 1));
        shown.set(1, pages);
        for (int i = 0; i < WORN; i++) {
            WornGear.Place place = place(i);
            int kind = kinds.size();
            for (int k = 0; place != null && k < kinds.size(); k++) if (kinds.get(k).id().equals(place.kind())) kind = k;
            shown.set(2 + i, place == null ? 0 : 1 + kind * 2 + (place.looks() ? 1 : 0));
        }
    }

    private @Nullable WornGear.Place place(int i) {
        int at = page() * WORN + i;
        return at < places.size() ? places.get(at) : null;
    }

    @Override public void broadcastChanges() {
        refresh();
        super.broadcastChanges();
    }

    @Override public boolean clickMenuButton(Player player, int button) {
        if (button != BACK && button != ON) return false;
        shown.set(0, Math.clamp(page() + (button == ON ? 1 : -1), 0, pages() - 1));
        return true;
    }

    // ------------------------------------------------------------------
    // Taking and putting back
    // ------------------------------------------------------------------

    /** Whether the player this was opened on is still that player, alive and here. */
    private boolean here() {
        return target == null || target.isAlive() && !target.hasDisconnected() && target.server.getPlayerList().getPlayer(target.getUUID()) == target;
    }

    @Override public boolean stillValid(Player player) {
        return target == null || here() && player instanceof ServerPlayer admin && AdminService.isAdmin(admin);
    }

    @Override public void removed(Player player) {
        super.removed(player);
        if (!here()) player.sendSystemMessage(Component.literal(target.getName().getString() + " died or left, so their inventory closed."));
    }

    @Override public void clicked(int slot, int button, ClickType type, Player player) {
        if (target == null) { super.clicked(slot, button, type, player); return; }
        refresh();
        // A backpack they have open writes what is in it back into its stack: it is closed before that stack can go anywhere.
        if (slot >= 0 && slot < MINE && slots.get(slot).hasItem() && !slots.get(slot).getItem().isStackable() && target.containerMenu != target.inventoryMenu)
            target.closeContainer();
        List<ItemStack> before = belongings();
        super.clicked(slot, button, type, player);
        log(player, before, belongings());
    }

    /** Straight to the other side: theirs into the admin's pack, the admin's into theirs (never onto what they wear). */
    @Override public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack was = slot.getItem().copy(), moving = was.copy();
        // It leaves its slot first: a mod that won't let go of it must not leave one on each side.
        slot.setByPlayer(ItemStack.EMPTY);
        if (slot.hasItem()) return ItemStack.EMPTY;
        boolean moved = index < MINE ? moveItemStackTo(moving, MINE, slots.size(), false) : moveItemStackTo(moving, 0, 36, false);
        if (!moving.isEmpty()) slot.setByPlayer(moving);
        return moved ? was : ItemStack.EMPTY;
    }

    /** Copies of everything {@code target} has, as this menu reaches it. */
    private List<ItemStack> belongings() {
        List<ItemStack> all = new ArrayList<>();
        for (int i = 0; i < THEIRS; i++) count(all, slots.get(i).getItem());
        for (WornGear.Place place : places) count(all, place.get());
        return all;
    }

    /** Adds {@code stack} to a list with one entry for each different item. */
    private static void count(List<ItemStack> all, ItemStack stack) {
        if (stack.isEmpty()) return;
        for (ItemStack seen : all) if (ItemStack.isSameItemSameComponents(seen, stack)) { seen.grow(stack.getCount()); return; }
        all.add(stack.copy());
    }

    /** The server's log says what changed hands, as it does of every button in the menu. */
    private void log(Player admin, List<ItemStack> before, List<ItemStack> after) {
        for (ItemStack had : before) {
            int left = after.stream().filter(s -> ItemStack.isSameItemSameComponents(s, had)).mapToInt(ItemStack::getCount).sum();
            if (left < had.getCount()) say(admin, "took", had, had.getCount() - left, "from");
        }
        for (ItemStack has : after) {
            int had = before.stream().filter(s -> ItemStack.isSameItemSameComponents(s, has)).mapToInt(ItemStack::getCount).sum();
            if (had < has.getCount()) say(admin, "gave", has, has.getCount() - had, "to");
        }
    }
    private void say(Player admin, String did, ItemStack stack, int count, String way) {
        HeroesEvolved.LOGGER.info("[Admin] {} {} {} x {} ({}) {} {}", admin.getName().getString(), did, count, BuiltInRegistries.ITEM.getKey(stack.getItem()),
                stack.getHoverName().getString(), way, target.getName().getString());
    }

    // ------------------------------------------------------------------
    // Slots
    // ------------------------------------------------------------------

    /** (Without vanilla's refusal to let go of a cursed piece: an admin can take that too.) */
    private static final class ArmorPlace extends Slot {
        private final LivingEntity wearer;
        private final int piece;
        ArmorPlace(Container theirs, LivingEntity wearer, int piece) {
            super(theirs, 39 - piece, LEFT + piece * 18, ARMOR_Y);
            this.wearer = wearer;
            this.piece = piece;
        }
        @Override public int getMaxStackSize() { return 1; }
        @Override public boolean mayPlace(ItemStack stack) { return stack.canEquip(ARMOR[piece], wearer); }
        @Override public Pair<ResourceLocation, ResourceLocation> getNoItemIcon() { return Pair.of(InventoryMenu.BLOCK_ATLAS, EMPTY[piece]); }
    }

    private final class WornPlace extends Slot {
        WornPlace(Container window, int i) { super(window, i, WORN_X + i % COLUMNS * 18, WORN_Y + i / COLUMNS * 18); }
        @Override public boolean isActive() { return shown.get(2 + getContainerSlot()) != 0; }
        /** One at a time, but never fewer than are there already (a mod may let more be worn). */
        @Override public int getMaxStackSize() { return Math.max(1, getItem().getCount()); }
        /** The mod decides, on the server; the client leaves it to be told. */
        @Override public boolean mayPlace(ItemStack stack) {
            WornGear.Place place = target == null ? null : place(getContainerSlot());
            return place != null && place.fits().test(stack.copyWithCount(1));
        }
        @Override public @Nullable Pair<ResourceLocation, ResourceLocation> getNoItemIcon() {
            WornGear.Kind kind = kind(getContainerSlot());
            return kind == null || kind.icon() == null ? null : Pair.of(InventoryMenu.BLOCK_ATLAS, kind.icon());
        }
    }

    /** The worn slots on this page, as a container. What a slot won't give up isn't handed over. */
    private final class Window implements Container {
        @Override public int getContainerSize() { return WORN; }
        @Override public boolean isEmpty() { for (int i = 0; i < WORN; i++) if (!getItem(i).isEmpty()) return false; return true; }
        @Override public ItemStack getItem(int i) { WornGear.Place place = place(i); return place == null ? ItemStack.EMPTY : place.get(); }
        @Override public void setItem(int i, ItemStack stack) { WornGear.Place place = place(i); if (place != null) place.set(stack); }
        @Override public ItemStack removeItem(int i, int amount) {
            ItemStack now = getItem(i);
            if (now.isEmpty() || amount <= 0) return ItemStack.EMPTY;
            ItemStack out = now.copyWithCount(Math.min(amount, now.getCount()));
            int left = now.getCount() - out.getCount();
            setItem(i, left == 0 ? ItemStack.EMPTY : now.copyWithCount(left));
            return getItem(i).getCount() == left ? out : ItemStack.EMPTY;
        }
        @Override public ItemStack removeItemNoUpdate(int i) { return removeItem(i, Integer.MAX_VALUE); }
        @Override public void setChanged() {}
        @Override public boolean stillValid(Player player) { return true; }
        @Override public void clearContent() {}
    }
}
