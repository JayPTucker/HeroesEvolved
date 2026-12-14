package com.jayptucker.heroesevolved.compat.worn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * What a player wears beyond vanilla's slots: Curios and Accessories ("baubles"), and a Traveler's Backpack on the back.
 * The Company takes all of it with the rest of a captured player's gear ({@code capture/Capture}) and gives it back from
 * the same slots, and Rewind puts back what was worn at the moment it returns to ({@link #snapshot}, {@link #restore}).
 * None of these mods is needed: each is reached by reflection, every call is caught, and a mod whose
 * API has changed is marked broken and skipped (its gear then stays on the player rather than being lost).
 */
public final class WornGear {
    private WornGear() {}

    private static boolean curiosBroken, accessoriesBroken, backpackBroken;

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
        return give(p, worn, registries);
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

    private static List<Container> curios(Player p) throws Exception {
        Class<?> api = Class.forName("top.theillusivec4.curios.api.CuriosApi");
        Object opt = api.getMethod("getCuriosInventory", net.minecraft.world.entity.LivingEntity.class).invoke(null, p);
        List<Container> out = new ArrayList<>();
        if (!(opt instanceof Optional<?> o) || o.isEmpty()) return out;
        Object handler = o.get();
        Map<?, ?> slots = (Map<?, ?>) handler.getClass().getMethod("getCurios").invoke(handler);
        for (Object stacks : new java.util.TreeMap<>(stringKeys(slots)).values()) {
            for (String getter : new String[] {"getStacks", "getCosmeticStacks"}) {
                Object items = stacks.getClass().getMethod(getter).invoke(stacks);
                out.add(new HandlerBox(items));
            }
        }
        return out;
    }

    // ------------------------------------------------------------------
    // Accessories: AccessoriesCapability.get(entity) -> getContainers() -> Map<String, AccessoriesContainer>
    // ------------------------------------------------------------------

    private static List<Container> accessories(Player p) throws Exception {
        Class<?> cap = Class.forName("io.wispforest.accessories.api.AccessoriesCapability");
        Object capability = cap.getMethod("get", net.minecraft.world.entity.LivingEntity.class).invoke(null, p);
        List<Container> out = new ArrayList<>();
        if (capability == null) return out;
        Map<?, ?> containers = (Map<?, ?>) cap.getMethod("getContainers").invoke(capability);
        for (Object container : new java.util.TreeMap<>(stringKeys(containers)).values()) {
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

    /** A Curios stacks handler (an {@code IItemHandlerModifiable}) as a vanilla container. */
    private record HandlerBox(Object handler) implements Container {
        private Object call(String name, Object... args) {
            try {
                for (Method m : handler.getClass().getMethods())
                    if (m.getName().equals(name) && m.getParameterCount() == args.length) return m.invoke(handler, args);
            } catch (Exception e) { throw new IllegalStateException(e); }
            throw new IllegalStateException("no " + name);
        }
        @Override public int getContainerSize() { return (Integer) call("getSlots"); }
        @Override public boolean isEmpty() {
            for (int i = 0; i < getContainerSize(); i++) if (!getItem(i).isEmpty()) return false;
            return true;
        }
        @Override public ItemStack getItem(int slot) { return (ItemStack) call("getStackInSlot", slot); }
        @Override public ItemStack removeItem(int slot, int amount) { ItemStack s = getItem(slot).copy(); setItem(slot, ItemStack.EMPTY); return s; }
        @Override public ItemStack removeItemNoUpdate(int slot) { return removeItem(slot, 64); }
        @Override public void setItem(int slot, ItemStack stack) { call("setStackInSlot", slot, stack); }
        @Override public void setChanged() {}
        @Override public boolean stillValid(Player player) { return true; }
        @Override public void clearContent() { for (int i = 0; i < getContainerSize(); i++) setItem(i, ItemStack.EMPTY); }
    }
}
