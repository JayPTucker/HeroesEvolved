package com.jayptucker.heroesevolved.compat.worn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * What a player wears beyond vanilla's slots: Curios and Accessories ("baubles"), a Traveler's Backpack on the back, and
 * the backpacks Backpacked equips (up to its {@code maxEquipable}, kept in its own synced data, not the inventory).
 * The Company takes all of it with the rest of a captured player's gear ({@code capture/Capture}) and gives it back from
 * the same slots, and Rewind puts back what was worn at the moment it returns to ({@link #snapshot}, {@link #restore}).
 * An admin who opens somebody's inventory sees the Curios and Accessories slots one by one ({@link #places}).
 * None of these mods is needed: each is reached by reflection, every call is caught, and a mod whose
 * API has changed is marked broken and skipped (its gear then stays on the player rather than being lost).
 */
public final class WornGear {
    private WornGear() {}

    private static boolean curiosBroken, accessoriesBroken, backpackBroken, backpackedBroken;

    /** What {@code p} wears in Curios and Accessories slots: the stacks themselves, not copies. */
    public static List<ItemStack> worn(Player p) {
        List<ItemStack> out = new ArrayList<>();
        List<Container> boxes = new ArrayList<>();
        if (!curiosBroken && ModList.get().isLoaded("curios")) try { boxes.addAll(curios(p)); } catch (Throwable t) { curiosBroken = broke("Curios", t); }
        if (!accessoriesBroken && ModList.get().isLoaded("accessories")) try { boxes.addAll(accessories(p)); } catch (Throwable t) { accessoriesBroken = broke("Accessories", t); }
        for (Container box : boxes) for (int i = 0; i < box.getContainerSize(); i++) if (!box.getItem(i).isEmpty()) out.add(box.getItem(i));
        return out;
    }

    /**
     * A kind of slot one of those mods has, for whoever draws it.
     *
     * @param id   the mod and its own name for it, "curios:ring"
     * @param name the translation key the mod names it by
     * @param icon what the mod draws in it while it is empty, or null
     */
    public record Kind(String id, String name, @Nullable ResourceLocation icon) {}

    /**
     * One slot {@code p} has in Curios or Accessories, live: what is in it now, not a copy.
     *
     * @param kind  its {@link Kind#id}
     * @param looks whether it only changes how they look (a cosmetic slot)
     * @param fits  whether the mod lets them wear this there
     */
    public record Place(String kind, boolean looks, Container box, int slot, Predicate<ItemStack> fits) {
        public ItemStack get() { return box.getItem(slot); }
        public void set(ItemStack stack) { box.setItem(slot, stack); box.setChanged(); }
    }

    /**
     * Every Curios and Accessories slot {@code p} has now, those only for looks last. A slot the mod itself hides is
     * here only while something is in it. (Slots come and go with what is worn, so ask again rather than keep the list.)
     */
    public static List<Place> places(Player p) {
        List<Place> out = new ArrayList<>(), looks = new ArrayList<>();
        if (!curiosBroken && ModList.get().isLoaded("curios")) try {
            for (var e : curioSlots(p).entrySet()) {
                Object stacks = e.getValue();
                boolean shown = (Boolean) stacks.getClass().getMethod("isVisible").invoke(stacks), dresses = (Boolean) stacks.getClass().getMethod("hasCosmetic").invoke(stacks);
                add(out, "curios:" + e.getKey(), false, shown, (IItemHandlerModifiable) stacks.getClass().getMethod("getStacks").invoke(stacks));
                add(looks, "curios:" + e.getKey(), true, shown && dresses, (IItemHandlerModifiable) stacks.getClass().getMethod("getCosmeticStacks").invoke(stacks));
            }
        } catch (Throwable t) { curiosBroken = broke("Curios", t); }
        if (!accessoriesBroken && ModList.get().isLoaded("accessories")) try {
            for (var e : accessorySlots(p).entrySet()) {
                Object container = e.getValue();
                for (boolean only : new boolean[] {false, true}) {
                    if (!(container.getClass().getMethod(only ? "getCosmeticAccessories" : "getAccessories").invoke(container) instanceof Container box)) continue;
                    for (int i = 0; i < box.getContainerSize(); i++) {
                        int slot = i;
                        (only ? looks : out).add(new Place("accessories:" + e.getKey(), only, box, slot, stack -> accessoryFits(container, slot, stack)));
                    }
                }
            }
        } catch (Throwable t) { accessoriesBroken = broke("Accessories", t); }
        out.addAll(looks);
        return out;
    }

    private static void add(List<Place> out, String kind, boolean looks, boolean shown, IItemHandlerModifiable items) {
        for (int i = 0; i < items.getSlots(); i++) {
            int slot = i;
            if (shown || !items.getStackInSlot(i).isEmpty()) out.add(new Place(kind, looks, new HandlerBox(items), slot, stack -> items.isItemValid(slot, stack)));
        }
    }

    /** Every kind of slot those mods could give {@code p}, whether or not they have one now. */
    public static List<Kind> kinds(Player p) {
        List<Kind> out = new ArrayList<>();
        if (!curiosBroken && ModList.get().isLoaded("curios")) try {
            Map<?, ?> types = Map.of();
            try { types = (Map<?, ?>) Class.forName(CURIOS + "CuriosApi").getMethod("getPlayerSlots", Player.class).invoke(null, p); } catch (Throwable ignored) {}
            for (Object id : curioSlots(p).keySet()) out.add(new Kind("curios:" + id, "curios.identifier." + id, icon(CURIOS + "type.ISlotType", "getIcon", types.get(id))));
        } catch (Throwable t) { curiosBroken = broke("Curios", t); }
        if (!accessoriesBroken && ModList.get().isLoaded("accessories")) try {
            for (var e : accessorySlots(p).entrySet()) {
                Object type = null;
                try { type = Class.forName(ACCESSORIES + "AccessoriesContainer").getMethod("slotType").invoke(e.getValue()); } catch (Throwable ignored) {}
                out.add(new Kind("accessories:" + e.getKey(), "accessories.slot." + e.getKey().replace(':', '.'), icon(ACCESSORIES + "slot.SlotType", "icon", type)));
            }
        } catch (Throwable t) { accessoriesBroken = broke("Accessories", t); }
        return out;
    }

    /** A slot type's picture. Only a drawing hangs on it, so a mod that has changed it isn't marked broken for that. */
    private static @Nullable ResourceLocation icon(String type, String getter, @Nullable Object slot) {
        try { return slot == null ? null : (ResourceLocation) Class.forName(type).getMethod(getter).invoke(slot); }
        catch (Throwable t) { return null; }
    }

    private static boolean accessoryFits(Object container, int slot, ItemStack stack) {
        try {
            Object at = Class.forName(ACCESSORIES + "AccessoriesContainer").getMethod("createReference", int.class).invoke(container, slot);
            return (Boolean) Class.forName(ACCESSORIES + "AccessoriesAPI").getMethod("canInsertIntoSlot", ItemStack.class, Class.forName(ACCESSORIES + "slot.SlotReference")).invoke(null, stack, at);
        } catch (Throwable t) { return false; }
    }

    /** Takes everything worn in other mods' slots off {@code p}, as a list to hand to {@link #give}. */
    public static ListTag take(Player p, HolderLookup.Provider registries) {
        ListTag out = new ListTag();
        if (!curiosBroken && ModList.get().isLoaded("curios")) {
            try {
                List<Container> boxes = curios(p);
                for (int i = 0; i < boxes.size(); i++) drain(boxes.get(i), i, "curios", out, registries);
            } catch (Throwable t) { curiosBroken = broke("Curios", t); }
        }
        if (!accessoriesBroken && ModList.get().isLoaded("accessories")) {
            try {
                List<Container> boxes = accessories(p);
                for (int i = 0; i < boxes.size(); i++) drain(boxes.get(i), i, "accessories", out, registries);
            } catch (Throwable t) { accessoriesBroken = broke("Accessories", t); }
        }
        if (!backpackBroken && ModList.get().isLoaded("travelersbackpack")) {
            try {
                ItemStack pack = backpack(p);
                if (!pack.isEmpty()) {
                    CompoundTag e = new CompoundTag();
                    e.putString("Kind", "backpack");
                    e.put("Item", pack.save(registries));
                    call(attachment(p), "removeWearable");
                    sync(p);
                    out.add(e);
                }
            } catch (Throwable t) { backpackBroken = broke("Traveler's Backpack", t); }
        }
        if (!backpackedBroken && ModList.get().isLoaded("backpacked")) {
            try {
                List<?> packs = packs(p);
                backpacked("removeAllBackpacks", p);
                copyPacks(packs, out, registries);
            } catch (Throwable t) { backpackedBroken = broke("Backpacked", t); }
        }
        return out;
    }

    /** Puts back what {@link #take} took, slot for slot; anything that can't go back is returned to be given loose. */
    public static List<ItemStack> give(Player p, ListTag worn, HolderLookup.Provider registries) {
        List<ItemStack> loose = new ArrayList<>();
        List<Container> curios = null, accessories = null;
        for (Tag t : worn) {
            if (!(t instanceof CompoundTag e)) continue;
            ItemStack stack = ItemStack.parseOptional(registries, e.getCompound("Item"));
            if (stack.isEmpty()) continue;
            boolean back = false;
            try {
                switch (e.getString("Kind")) {
                    case "curios" -> {
                        if (curios == null) curios = curiosBroken ? List.of() : curios(p);
                        back = put(curios, e.getInt("Box"), e.getInt("Slot"), stack);
                    }
                    case "accessories" -> {
                        if (accessories == null) accessories = accessoriesBroken ? List.of() : accessories(p);
                        back = put(accessories, e.getInt("Box"), e.getInt("Slot"), stack);
                    }
                    case "backpack" -> {
                        if (!backpackBroken && backpack(p).isEmpty()) {
                            Object a = attachment(p);
                            Method m = find(a.getClass(), "setWearable", 1);
                            if (m != null) { m.invoke(a, stack); back = true; }
                            m = find(a.getClass(), "setContents", 1);
                            if (m != null) m.invoke(a, stack);
                            sync(p);
                        }
                    }
                    case "backpacked" -> {
                        int slot = e.getInt("Slot");
                        back = !backpackedBroken && ((ItemStack) backpacked("getBackpackStack", p, slot)).isEmpty()
                                && (Boolean) backpacked("setBackpackStack", p, stack, slot);
                    }
                    default -> {}
                }
            } catch (Throwable x) {
                HeroesEvolved.LOGGER.warn("Couldn't put worn gear back in its slot ({}); giving it loose", e.getString("Kind"), x);
            }
            if (!back) loose.add(stack);
        }
        return loose;
    }

    /**
     * A copy of everything {@code p} wears in other mods' slots, in {@link #take}'s form, taking nothing off. Null when
     * none of those mods is loaded (or all have broken), so a rewind then leaves those slots alone. Rewind records this
     * with each moment ({@code time/TimeRewindEntities.tag}) and puts it back with {@link #restore}.
     */
    public static ListTag snapshot(Player p, HolderLookup.Provider registries) {
        ListTag out = new ListTag();
        boolean any = false;
        if (!curiosBroken && ModList.get().isLoaded("curios")) {
            try {
                List<Container> boxes = curios(p);
                for (int i = 0; i < boxes.size(); i++) copy(boxes.get(i), i, "curios", out, registries);
                any = true;
            } catch (Throwable t) { curiosBroken = broke("Curios", t); }
        }
        if (!accessoriesBroken && ModList.get().isLoaded("accessories")) {
            try {
                List<Container> boxes = accessories(p);
                for (int i = 0; i < boxes.size(); i++) copy(boxes.get(i), i, "accessories", out, registries);
                any = true;
            } catch (Throwable t) { accessoriesBroken = broke("Accessories", t); }
        }
        if (!backpackBroken && ModList.get().isLoaded("travelersbackpack")) {
            try {
                ItemStack pack = backpack(p);
                if (!pack.isEmpty()) {
                    CompoundTag e = new CompoundTag();
                    e.putString("Kind", "backpack");
                    e.put("Item", pack.copy().save(registries));
                    out.add(e);
                }
                any = true;
            } catch (Throwable t) { backpackBroken = broke("Traveler's Backpack", t); }
        }
        if (!backpackedBroken && ModList.get().isLoaded("backpacked")) {
            try {
                copyPacks(packs(p), out, registries);
                any = true;
            } catch (Throwable t) { backpackedBroken = broke("Backpacked", t); }
        }
        return any ? out : null;
    }

    /**
     * Makes {@code p} wear exactly what {@link #snapshot} recorded: every slot of those mods is emptied first, then each
     * piece goes back where it was. What has nowhere to go (a slot that no longer exists) is returned, to be given loose.
     * A mod that has broken since is left alone rather than emptied.
     */
    public static List<ItemStack> restore(Player p, ListTag worn, HolderLookup.Provider registries) {
        if (!curiosBroken && ModList.get().isLoaded("curios")) {
            try { for (Container c : curios(p)) c.clearContent(); }
            catch (Throwable t) { curiosBroken = broke("Curios", t); }
        }
        if (!accessoriesBroken && ModList.get().isLoaded("accessories")) {
            try { for (Container c : accessories(p)) { c.clearContent(); c.setChanged(); } }
            catch (Throwable t) { accessoriesBroken = broke("Accessories", t); }
        }
        if (!backpackBroken && ModList.get().isLoaded("travelersbackpack")) {
            try {
                if (!backpack(p).isEmpty()) { call(attachment(p), "removeWearable"); sync(p); }
            } catch (Throwable t) { backpackBroken = broke("Traveler's Backpack", t); }
        }
        if (!backpackedBroken && ModList.get().isLoaded("backpacked")) {
            try {
                // An open backpack screen still holds the stack being replaced: anything taken from it would be doubled.
                if (p.containerMenu.getClass().getName().startsWith("com.mrcrayfish.backpacked")) p.closeContainer();
                backpacked("removeAllBackpacks", p);
            } catch (Throwable t) { backpackedBroken = broke("Backpacked", t); }
        }
        return give(p, worn, registries);
    }

    /**
     * A death sent these backpacks ({@link #snapshot} as the player died) to the shelves their Recall augments name. Once
     * that death is undone the rewind has already put back what they wore, so each one is taken back from the shelf's
     * queue (where it waits while the shelf's chunk is unloaded) or from the shelf itself, rather than kept twice. Only
     * the same backpack, sent by the same owner, is touched.
     */
    public static void unrecall(MinecraftServer server, UUID owner, ListTag worn, HolderLookup.Provider registries) {
        if (backpackedBroken || !ModList.get().isLoaded("backpacked")) return;
        try {
            Object entry = Class.forName("com.mrcrayfish.backpacked.core.ModAugmentTypes").getField("RECALL").get(null);
            Object recall = entry.getClass().getMethod("get").invoke(entry);
            for (Tag t : worn) {
                if (!(t instanceof CompoundTag e) || !"backpacked".equals(e.getString("Kind"))) continue;
                ItemStack pack = ItemStack.parseOptional(registries, e.getCompound("Item"));
                // Asking also gives the stack the augment-bay data Backpacked added as it recalled it, so the two match.
                Object augment = pack.isEmpty() ? null : backpacked("findAugment", pack, recall);
                Optional<?> key = augment == null ? Optional.empty() : (Optional<?>) augment.getClass().getMethod("shelfKey").invoke(augment);
                if (key.isEmpty()) continue;
                Object k = key.get();
                @SuppressWarnings("unchecked")
                ServerLevel level = server.getLevel((ResourceKey<Level>) k.getClass().getMethod("level").invoke(k));
                BlockPos at = BlockPos.of((Long) k.getClass().getMethod("position").invoke(k));
                if (level != null && !unqueue(level, at, owner, e.getInt("Slot"), pack)) unshelve(level, at, owner, pack);
            }
        } catch (Throwable t) { backpackedBroken = broke("Backpacked", t); }
    }

    private static void copy(Container c, int box, String kind, ListTag out, HolderLookup.Provider registries) {
        for (int slot = 0; slot < c.getContainerSize(); slot++) {
            ItemStack stack = c.getItem(slot);
            if (stack.isEmpty()) continue;
            CompoundTag e = new CompoundTag();
            e.putString("Kind", kind);
            e.putInt("Box", box);
            e.putInt("Slot", slot);
            e.put("Item", stack.copy().save(registries));
            out.add(e);
        }
    }

    private static boolean put(List<Container> boxes, int box, int slot, ItemStack stack) {
        if (box < 0 || box >= boxes.size()) return false;
        Container c = boxes.get(box);
        if (slot < 0 || slot >= c.getContainerSize() || !c.getItem(slot).isEmpty()) return false;
        c.setItem(slot, stack);
        c.setChanged();
        return true;
    }

    /** Empties box {@code box} into {@code out}. Boxes are listed in a fixed order (by slot name), so it is found again. */
    private static void drain(Container c, int box, String kind, ListTag out, HolderLookup.Provider registries) {
        for (int slot = 0; slot < c.getContainerSize(); slot++) {
            ItemStack stack = c.getItem(slot);
            if (stack.isEmpty()) continue;
            CompoundTag e = new CompoundTag();
            e.putString("Kind", kind);
            e.putInt("Box", box);
            e.putInt("Slot", slot);
            e.put("Item", stack.copy().save(registries));
            out.add(e);
            c.setItem(slot, ItemStack.EMPTY);
        }
        c.setChanged();
    }

    private static boolean broke(String mod, Throwable t) {
        HeroesEvolved.LOGGER.warn("{} changed: captured players keep what they wear in its slots", mod, t);
        return true;
    }

    // ------------------------------------------------------------------
    // Curios: CuriosApi.getCuriosInventory(entity) -> Optional<ICuriosItemHandler>; getCurios() -> Map<String, ICurioStacksHandler>
    // ------------------------------------------------------------------

    private static final String CURIOS = "top.theillusivec4.curios.api.";

    /** Their slots by name, in a fixed order: each an {@code ICurioStacksHandler}. */
    private static Map<String, Object> curioSlots(Player p) throws Exception {
        Class<?> api = Class.forName(CURIOS + "CuriosApi");
        Object opt = api.getMethod("getCuriosInventory", net.minecraft.world.entity.LivingEntity.class).invoke(null, p);
        if (!(opt instanceof Optional<?> o) || o.isEmpty()) return Map.of();
        Object handler = o.get();
        return new java.util.TreeMap<>(stringKeys((Map<?, ?>) handler.getClass().getMethod("getCurios").invoke(handler)));
    }

    private static List<Container> curios(Player p) throws Exception {
        List<Container> out = new ArrayList<>();
        for (Object stacks : curioSlots(p).values()) {
            for (String getter : new String[] {"getStacks", "getCosmeticStacks"}) {
                Object items = stacks.getClass().getMethod(getter).invoke(stacks);
                out.add(new HandlerBox((IItemHandlerModifiable) items));
            }
        }
        return out;
    }

    // ------------------------------------------------------------------
    // Accessories: AccessoriesCapability.get(entity) -> getContainers() -> Map<String, AccessoriesContainer>
    // ------------------------------------------------------------------

    private static final String ACCESSORIES = "io.wispforest.accessories.api.";

    /** Their slots by name, in a fixed order: each an {@code AccessoriesContainer}. */
    private static Map<String, Object> accessorySlots(Player p) throws Exception {
        Class<?> cap = Class.forName(ACCESSORIES + "AccessoriesCapability");
        Object capability = cap.getMethod("get", net.minecraft.world.entity.LivingEntity.class).invoke(null, p);
        return capability == null ? Map.of() : new java.util.TreeMap<>(stringKeys((Map<?, ?>) cap.getMethod("getContainers").invoke(capability)));
    }

    private static List<Container> accessories(Player p) throws Exception {
        List<Container> out = new ArrayList<>();
        for (Object container : accessorySlots(p).values()) {
            for (String getter : new String[] {"getAccessories", "getCosmeticAccessories"}) {
                Object items = container.getClass().getMethod(getter).invoke(container);
                if (items instanceof Container c) out.add(c);
            }
        }
        return out;
    }

    // ------------------------------------------------------------------
    // Traveler's Backpack: AttachmentUtils.getAttachment(player) -> ITravelersBackpack (getWearable, removeWearable, ...)
    // ------------------------------------------------------------------

    private static Object attachment(Player p) throws Exception {
        Class<?> utils = Class.forName("com.tiviacz.travelersbackpack.capability.AttachmentUtils");
        Object a = utils.getMethod("getAttachment", Player.class).invoke(null, p);
        if (a instanceof Optional<?> o) a = o.orElse(null);
        if (a == null) throw new IllegalStateException("no backpack attachment");
        return a;
    }

    private static ItemStack backpack(Player p) throws Exception {
        Class<?> utils = Class.forName("com.tiviacz.travelersbackpack.capability.AttachmentUtils");
        Object worn = utils.getMethod("getWearingBackpack", Player.class).invoke(null, p);
        return worn instanceof ItemStack s ? s : ItemStack.EMPTY;
    }

    // ------------------------------------------------------------------
    // Backpacked: BackpackHelper.getBackpacks(player) -> NonNullList<ItemStack> (one per equipable slot, in Framework
    // synced data); getBackpackStack / setBackpackStack(player, stack, index) / removeAllBackpacks(player). Recall
    // augments send a dying player's backpacks to a shelf through the level's Recall queue.
    // ------------------------------------------------------------------

    /** Calls the static {@code BackpackHelper} method {@code name} with {@code args}. */
    private static Object backpacked(String name, Object... args) throws Exception {
        Method m = find(Class.forName("com.mrcrayfish.backpacked.BackpackHelper"), name, args.length);
        if (m == null) throw new NoSuchMethodException(name);
        return m.invoke(null, args);
    }

    /** {@code p}'s equipped backpacks, with what was put in them this tick written into the stacks first. */
    private static List<?> packs(Player p) throws Exception {
        Object inventories = p.getClass().getMethod("backpacked$streamNonNullBackpackInventories").invoke(p);
        for (Object inventory : ((java.util.stream.Stream<?>) inventories).toList()) call(inventory, "saveItemsToStack");
        return (List<?>) backpacked("getBackpacks", p);
    }

    private static void copyPacks(List<?> packs, ListTag out, HolderLookup.Provider registries) {
        for (int slot = 0; slot < packs.size(); slot++) {
            ItemStack pack = (ItemStack) packs.get(slot);
            if (pack.isEmpty()) continue;
            CompoundTag e = new CompoundTag();
            e.putString("Kind", "backpacked");
            e.putInt("Slot", slot);
            e.put("Item", pack.copy().save(registries));
            out.add(e);
        }
    }

    /** Empties the newest copy of {@code pack} that {@code owner} queued for the shelf at {@code at}; false if none waits. */
    private static boolean unqueue(ServerLevel level, BlockPos at, UUID owner, int slot, ItemStack pack) throws Exception {
        Object recall = level.getClass().getMethod("backpacked$getRecall").invoke(level);
        Field queues = recall.getClass().getDeclaredField("queues");
        queues.setAccessible(true);
        Object section = ((Map<?, ?>) queues.get(recall)).get(SectionPos.of(at));
        Object shelf = section == null ? null : ((Map<?, ?>) section).get(SectionPos.sectionRelativePos(at));
        if (shelf == null) return false;
        Method byOwner = shelf.getClass().getMethod("queues");
        byOwner.setAccessible(true);
        Map<?, ?> owners = (Map<?, ?>) byOwner.invoke(shelf);
        List<?> items = owners == null ? null : (List<?>) owners.get(owner);
        if (items == null) return false;
        for (int i = items.size() - 1; i >= 0; i--) {
            Object item = items.get(i);
            Method index = item.getClass().getMethod("originalIndex"), stack = item.getClass().getMethod("stack");
            index.setAccessible(true);
            stack.setAccessible(true);
            ItemStack queued = (ItemStack) stack.invoke(item);
            if ((Integer) index.invoke(item) != slot || !ItemStack.matches(queued, pack)) continue;
            // Left in place as an empty stack: Recall skips empty entries itself, so its queue count stays right.
            queued.setCount(0);
            if (recall instanceof SavedData data) data.setDirty();
            return true;
        }
        return false;
    }

    /**
     * Takes {@code pack} off the shelf at {@code at} if Recall left it there for {@code owner}.
     * shortcut: a shelf whose chunk unloaded since the backpack reached it is not looked at (it keeps a second copy);
     * load the chunk here if players ever hit that.
     */
    private static void unshelve(ServerLevel level, BlockPos at, UUID owner, ItemStack pack) throws Exception {
        if (!level.hasChunkAt(at)) return;
        Class<?> type = Class.forName("com.mrcrayfish.backpacked.blockentity.ShelfBlockEntity");
        Object shelf = level.getBlockEntity(at);
        if (!type.isInstance(shelf)) return;
        Field sender = type.getDeclaredField("recallOwner");
        sender.setAccessible(true);
        if (owner.equals(sender.get(shelf)) && ItemStack.matches((ItemStack) type.getMethod("getBackpack").invoke(shelf), pack))
            type.getMethod("setBackpack", ItemStack.class).invoke(shelf, ItemStack.EMPTY);
    }

    private static void sync(Player p) {
        try {
            Object a = attachment(p);
            Method m = find(a.getClass(), "synchronise", 0);
            if (m != null) m.invoke(a);
        } catch (Throwable ignored) {}
    }

    private static void call(Object target, String name) throws Exception {
        Method m = find(target.getClass(), name, 0);
        if (m == null) throw new NoSuchMethodException(name);
        m.invoke(target);
    }

    private static Method find(Class<?> type, String name, int args) {
        for (Method m : type.getMethods()) if (m.getName().equals(name) && m.getParameterCount() == args) return m;
        return null;
    }

    private static Map<String, Object> stringKeys(Map<?, ?> map) {
        Map<String, Object> out = new java.util.HashMap<>();
        for (var e : map.entrySet()) out.put(String.valueOf(e.getKey()), e.getValue());
        return out;
    }

    /** A Curios stacks handler as a vanilla container. */
    private record HandlerBox(IItemHandlerModifiable handler) implements Container {
        @Override public int getContainerSize() { return handler.getSlots(); }
        @Override public boolean isEmpty() {
            for (int i = 0; i < getContainerSize(); i++) if (!getItem(i).isEmpty()) return false;
            return true;
        }
        @Override public ItemStack getItem(int slot) { return handler.getStackInSlot(slot); }
        @Override public ItemStack removeItem(int slot, int amount) { ItemStack s = getItem(slot).copy(); setItem(slot, ItemStack.EMPTY); return s; }
        @Override public ItemStack removeItemNoUpdate(int slot) { return removeItem(slot, 64); }
        @Override public void setItem(int slot, ItemStack stack) { handler.setStackInSlot(slot, stack); }
        @Override public void setChanged() {}
        @Override public boolean stillValid(Player player) { return true; }
        @Override public void clearContent() { for (int i = 0; i < getContainerSize(); i++) setItem(i, ItemStack.EMPTY); }
    }
}
