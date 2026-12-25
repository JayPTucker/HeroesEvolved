package com.jayptucker.heroesevolved.builds;

import com.jayptucker.heroesevolved.weapons.PackGuns;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The pack's stores that take only things of their own (storage cells, drives, disks, guns, gems, books, tackle), filled the way
 * their own mods fill them and read back the same way, for {@link BuildsPackCheck}. Everything here asks the other mods by name.
 */
final class PackCells {
    private PackCells() {}

    static final int WIDE = 40, DEEP = 24;
    /** What was put down where, from the corner. */
    static final Map<BlockPos, String> PUT = new LinkedHashMap<>();
    static final Map<BlockPos, String> BEFORE = new LinkedHashMap<>();
    static Consumer<String> note = s -> { };

    private static final List<ItemStack> THINGS = List.of(new ItemStack(Items.IRON_INGOT, 64), new ItemStack(Items.BREAD, 32), new ItemStack(Items.OAK_LOG, 48), new ItemStack(Items.COAL, 40), new ItemStack(Items.REDSTONE, 24), new ItemStack(Items.DIAMOND, 8));

    static Item item(String id) { return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)); }
    static ItemStack one(String id, int count) { Item i = item(id); if (i == Items.AIR) note.accept("no such item " + id); return new ItemStack(i, count); }

    // ---- by name ----

    static Object call(Object on, String name, Object... args) throws ReflectiveOperationException {
        Class<?> from = on instanceof Class<?> c ? c : on.getClass();
        for (Class<?> c = from; c != null; c = c.getSuperclass()) for (Method m : c.getDeclaredMethods()) if (fits(m, name, args)) { m.setAccessible(true); return m.invoke(on instanceof Class<?> ? null : on, args); }
        for (Method m : from.getMethods()) if (fits(m, name, args)) { m.setAccessible(true); return m.invoke(on instanceof Class<?> ? null : on, args); }
        throw new NoSuchMethodException(from + "." + name);
    }
    private static boolean fits(Method m, String name, Object[] args) {
        if (!m.getName().equals(name) || m.getParameterCount() != args.length || m.isBridge()) return false;
        for (int i = 0; i < args.length; i++) {
            Class<?> want = m.getParameterTypes()[i];
            if (args[i] == null) { if (want.isPrimitive()) return false; continue; }
            if (want.isPrimitive()) want = want == int.class ? Integer.class : want == long.class ? Long.class : want == boolean.class ? Boolean.class : want == float.class ? Float.class : want;
            if (!want.isInstance(args[i])) return false;
        }
        return true;
    }
    static Object field(String type, String name) throws ReflectiveOperationException { return Class.forName(type).getField(name).get(null); }

    // ---- filling ----

    private interface Fill { void run(BlockEntity be, BlockPos at) throws Exception; }

    /** Offers it as a pipe would, then as its screen would. */
    static boolean offer(ServerLevel level, BlockEntity be, ItemStack stack) {
        if (be instanceof Container c) for (int i = 0; i < c.getContainerSize(); i++) if (c.getItem(i).isEmpty() && c.canPlaceItem(i, stack)) { c.setItem(i, stack.copy()); be.setChanged(); return true; }
        for (Direction side : new Direction[] {null, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.DOWN}) {
            IItemHandler h = level.getCapability(Capabilities.ItemHandler.BLOCK, be.getBlockPos(), be.getBlockState(), be, side);
            if (h == null) continue;
            ItemStack left = stack.copy();
            for (int i = 0; i < h.getSlots() && !left.isEmpty(); i++) left = h.insertItem(i, left, false);
            if (left.getCount() < stack.getCount()) { be.setChanged(); return true; }
        }
        for (Class<?> c = be.getClass(); c != null && c != BlockEntity.class; c = c.getSuperclass()) for (var f : c.getDeclaredFields()) if (Container.class.isAssignableFrom(f.getType())) try {
            f.setAccessible(true);
            Container in = (Container) f.get(be);
            if (in != null) for (int i = 0; i < in.getContainerSize(); i++) if (in.getItem(i).isEmpty() && in.canPlaceItem(i, stack)) { in.setItem(i, stack.copy()); be.setChanged(); return true; }
        } catch (ReflectiveOperationException | RuntimeException ignored) { }
        note.accept("NOT TAKEN by " + BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock()) + ": " + stack);
        return false;
    }

    private static ItemStack cell(String id, int from, int to) throws ReflectiveOperationException {
        ItemStack cell = one(id, 1);
        Object in = call(Class.forName("appeng.api.storage.StorageCells"), "getCellInventory", cell, null);
        Object now = field("appeng.api.config.Actionable", "MODULATE"), us = call(Class.forName("appeng.api.networking.security.IActionSource"), "empty");
        for (ItemStack s : THINGS.subList(from, to)) call(in, "insert", call(Class.forName("appeng.api.stacks.AEItemKey"), "of", s), (long) s.getCount() * 5, now, us);
        call(in, "persist");
        return cell;
    }
    private static ItemStack disk(ServerLevel level, ServerPlayer p, int from, int to) throws ReflectiveOperationException {
        ItemStack disk = one("refinedstorage:1k_storage_disk", 1);
        disk.getItem().inventoryTick(disk, level, p, 0, false);
        Object in = storage(level, disk);
        if (in == null) { note.accept("NO STORAGE for a disk of Refined Storage's"); return disk; }
        for (ItemStack s : THINGS.subList(from, to)) call(in, "insert", call(Class.forName("com.refinedmods.refinedstorage.common.support.resource.ItemResource"), "ofItemStack", s), (long) s.getCount() * 2,
                field("com.refinedmods.refinedstorage.api.core.Action", "EXECUTE"), field("com.refinedmods.refinedstorage.api.storage.Actor", "EMPTY"));
        return disk;
    }
    private static Object storage(ServerLevel level, ItemStack disk) throws ReflectiveOperationException {
        Object all = call(field("com.refinedmods.refinedstorage.common.api.RefinedStorageApi", "INSTANCE"), "getStorageRepository", level);
        return ((java.util.Optional<?>) call(disk.getItem(), "resolve", all, disk)).orElse(null);
    }

    /** All of them, on a floor of stone. (Two goes: what joins up or needs its network does so in between.) */
    static void put(ServerLevel level, ServerPlayer p, BlockPos corner) {
        for (int x = 0; x < WIDE; x++) for (int z = 0; z < DEEP; z++) { level.setBlock(corner.offset(x, 0, z), Blocks.STONE_BRICKS.defaultBlockState(), 2); if (x == 0 || z == 0 || x == WIDE - 1 || z == DEEP - 1) level.setBlock(corner.offset(x, 1, z), Blocks.BRICKS.defaultBlockState(), 2); }
        Map<String, Fill> all = new LinkedHashMap<>();
        all.put("ae2:drive", (be, at) -> { offer(level, be, cell("ae2:item_storage_cell_1k", 0, 6)); offer(level, be, cell("ae2:item_storage_cell_4k", 0, 3)); offer(level, be, one("ae2:item_storage_cell_1k", 1)); });
        all.put("ae2:chest", (be, at) -> offer(level, be, cell("ae2:item_storage_cell_1k", 0, 6)));
        all.put("extendedae:ex_drive", (be, at) -> { offer(level, be, cell("ae2:item_storage_cell_1k", 0, 6)); offer(level, be, cell("ae2:item_storage_cell_16k", 2, 6)); });
        all.put("mekanism:qio_drive_array", (be, at) -> {
            List<?> slots = (List<?>) call(be, "getDriveSlots");
            for (int i = 0; i < 2; i++) call(slots.get(i), "setStack", one("mekanism:qio_drive_base", 1));
            Object open = field("mekanism.api.security.SecurityMode", "PUBLIC"), key = Class.forName("mekanism.common.lib.frequency.Frequency$FrequencyIdentity").getConstructors()[0].newInstance("check", open, p.getUUID());
            call(be, "setFrequency", field("mekanism.common.lib.frequency.FrequencyType", "QIO"), key, p.getUUID());
        });
        all.put("refinedstorage:disk_drive", (be, at) -> { for (int i = 0; i < 4; i++) offer(level, be, disk(level, p, i, i + 3)); });
        all.put("refinedstorage:disk_interface", (be, at) -> { for (int i = 0; i < 2; i++) offer(level, be, disk(level, p, i, i + 2)); });
        all.put("refinedstorage:portable_grid", (be, at) -> offer(level, be, disk(level, p, 0, 4)));
        for (String id : List.of("tacz:ammo_storage", "tacz:ammo_storage_gold", "tacz:ammo_storage_diamond")) all.put(id, (be, at) -> { for (String ammo : List.of("9mm", "556x45", "762x39", "12g", "45acp", "308")) offer(level, be, PackGuns.ammo(ResourceLocation.parse("tacz:" + ammo), 60)); });
        for (String id : List.of("tacz:gun_pegboard", "tacz:glow_gun_pegboard", "tacz:gun_display_case")) all.put(id, (be, at) -> { int i = 0; for (String gun : List.of("ak47", "glock_17")) note.accept("a gun on " + id + ": " + call(be, "setItem", i++, PackGuns.gun(ResourceLocation.parse("tacz:" + gun)))); });
        all.put("tacz:statue", (be, at) -> call(be, "setGun", PackGuns.gun(ResourceLocation.parse("tacz:deagle"))));
        all.put("aquaculture:tackle_box", (be, at) -> { for (String id : List.of("aquaculture:iron_fishing_rod", "aquaculture:iron_hook", "aquaculture:worm", "aquaculture:fishing_line", "aquaculture:bobber", "aquaculture:gold_hook")) offer(level, be, one(id, 1)); });
        for (String id : List.of("apotheosis:gem_case", "apotheosis:ender_gem_case")) all.put(id, (be, at) -> {
            Object gems = field("dev.shadowsoffire.apotheosis.socket.gem.GemRegistry", "INSTANCE");
            Object pure = Class.forName("dev.shadowsoffire.apotheosis.socket.gem.Purity").getEnumConstants()[2];
            int n = 0;
            for (Object gem : (Iterable<?>) call(gems, "getValues")) { if (n++ >= 4) break; ItemStack s = (ItemStack) call(gems.getClass(), "createGemStack", gem, pure); for (int i = 0; i < n; i++) call(be, "depositGem", s.copy()); }
        });
        for (String id : List.of("apothic_enchanting:library", "apothic_enchanting:ender_library")) all.put(id, (be, at) -> {
            var made = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
            for (String e : List.of("sharpness", "mending", "unbreaking")) call(be, "depositBook", EnchantedBookItem.createForEnchantment(new EnchantmentInstance(made.getHolder(ResourceLocation.withDefaultNamespace(e)).orElseThrow(), 1)));
        });
        for (String id : List.of("storagedrawers:compacting_drawers_3", "storagedrawers:framed_full_drawers_2", "functionalstorage:compacting_drawer", "mekanism:basic_bin")) all.put(id, (be, at) -> offer(level, be, new ItemStack(Items.IRON_INGOT, 60)));
        int k = 0;
        for (var e : all.entrySet()) {
            BlockPos at = corner.offset(2 + k % 9 * 4, 1, 2 + k / 9 * 4);
            k++;
            Block b = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(e.getKey()));
            if (b == Blocks.AIR) { note.accept("no such block " + e.getKey()); continue; }
            level.setBlock(at, b.defaultBlockState(), 2);
            PUT.put(at, e.getKey());
            try { e.getValue().run(level.getBlockEntity(at), at); } catch (Throwable broken) { note.accept("FAIL filling " + e.getKey() + ": " + (broken.getCause() == null ? broken : broken.getCause())); }
        }
        // Three in a row, and two by two by three: they join into one.
        k = 0;
        for (String id : List.of("createdeco:blue_shipping_container", "createdeco:red_shipping_container", "create:item_vault")) {
            Block b = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
            if (b == Blocks.AIR) { note.accept("no such block " + id); continue; }
            BlockPos at = corner.offset(2 + k++ * 12, 1, 17);
            for (int x = 0; x < 3; x++) level.setBlock(at.offset(x, 0, 0), b.defaultBlockState(), 3);
            for (int x = 0; x < 3; x++) for (int y = 0; y < 2; y++) for (int z = 0; z < 2; z++) level.setBlock(at.offset(5 + x, y, z), b.defaultBlockState(), 3);
            PUT.put(at, id);
            PUT.put(at.offset(5, 0, 0), id);
        }
    }

    /** Once they have joined and are on their network. */
    static void join(ServerLevel level) {
        for (var e : PUT.entrySet()) try {
            BlockEntity be = level.getBlockEntity(e.getKey());
            if (e.getValue().contains("shipping_container") || e.getValue().equals("create:item_vault")) for (int i = 0; i < 2; i++) for (ItemStack s : THINGS) offer(level, be, s);
            if (e.getValue().equals("mekanism:qio_drive_array")) {
                Object net = call(be, "getFrequency", field("mekanism.common.lib.frequency.FrequencyType", "QIO"));
                note.accept("the QIO drives are on " + net);
                for (ItemStack s : THINGS) call(net, "massInsert", s, (long) s.getCount() * 3, field("mekanism.api.Action", "EXECUTE"));
            }
        } catch (Throwable broken) { note.accept("FAIL joining " + e.getValue() + ": " + (broken.getCause() == null ? broken : broken.getCause())); }
    }

    // ---- reading ----

    /** What is in {@code s} itself, if it is a cell, a drive or a disk. */
    private static String held(ServerLevel level, ItemStack s) {
        try {
            String id = BuiltInRegistries.ITEM.getKey(s.getItem()).toString();
            List<String> out = new ArrayList<>();
            if (id.startsWith("ae2:")) {
                Object in = call(Class.forName("appeng.api.storage.StorageCells"), "getCellInventory", s, null);
                if (in == null) return "";
                for (Object e : (Iterable<?>) call(in, "getAvailableStacks")) out.add(((Map.Entry<?, ?>) e).getValue() + " " + call(((Map.Entry<?, ?>) e).getKey(), "getId"));
            } else if (id.startsWith("mekanism:qio_drive")) {
                DataComponentType<?> type = BuiltInRegistries.DATA_COMPONENT_TYPE.get(ResourceLocation.parse("mekanism:drive_contents"));
                Object has = type == null ? null : s.get(type), all = field("mekanism.common.content.qio.QIOGlobalItemLookup", "INSTANCE");
                if (has != null) for (var e : ((Map<?, ?>) call(has, "namedItemMap")).entrySet()) out.add(e.getValue() + " " + call(call(all, "getTypeByUUID", (UUID) e.getKey()), "getInternalStack"));
                out.add("counts " + s.get(BuiltInRegistries.DATA_COMPONENT_TYPE.get(ResourceLocation.parse("mekanism:drive_metadata"))));
            } else if (id.startsWith("refinedstorage:") && id.contains("disk")) {
                Object in = storage(level, s);
                out.add("disk " + s.get(BuiltInRegistries.DATA_COMPONENT_TYPE.get(ResourceLocation.parse("refinedstorage:storage_reference"))));
                if (in == null) out.add("no storage"); else for (Object e : (Iterable<?>) call(in, "getAll")) out.add(call(e, "amount") + " " + ((ItemStack) call(call(e, "resource"), "toItemStack")).getItem());
            } else return "";
            return "{" + String.join(", ", out.stream().sorted().toList()) + "}";
        } catch (Throwable broken) { return "{can't be read: " + (broken.getCause() == null ? broken : broken.getCause()) + "}"; }
    }

    static String read(ServerLevel level, BlockPos at) {
        BlockEntity be = level.getBlockEntity(at);
        if (be == null) return "NOTHING THERE: " + level.getBlockState(at);
        List<String> out = new ArrayList<>();
        String id = BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock()).toString();
        try {
            if (id.equals("mekanism:qio_drive_array")) {
                out.add("on " + call(be, "getFrequency", field("mekanism.common.lib.frequency.FrequencyType", "QIO")));
                for (Object slot : (List<?>) call(be, "getDriveSlots")) { ItemStack s = (ItemStack) call(slot, "getStack"); if (!s.isEmpty()) out.add(s + held(level, s)); }
            } else if (id.matches("tacz:.*(pegboard|case)")) for (int i = 0; i < 4; i++) { ItemStack s = (ItemStack) call(be, "getItem", i); if (!s.isEmpty()) out.add(s.toString()); }
            else if (id.equals("tacz:statue")) out.add("" + call(be, "getGunItem"));
            else if (id.startsWith("apothic_enchanting:")) out.add("" + call(be, "getPointsMap"));
            else {
                List<ItemStack> in = BuildsPackCheck.inside(level, at);
                for (ItemStack s : in) out.add(s + held(level, s));
                if (in.isEmpty()) for (Class<?> c = be.getClass(); c != null && c != BlockEntity.class; c = c.getSuperclass()) for (var f : c.getDeclaredFields()) if (Container.class.isAssignableFrom(f.getType())) {
                    f.setAccessible(true);
                    if (f.get(be) instanceof Container box) for (int i = 0; i < box.getContainerSize(); i++) if (!box.getItem(i).isEmpty()) out.add(box.getItem(i) + held(level, box.getItem(i)));
                }
            }
        } catch (Throwable broken) { out.add("can't be read: " + (broken.getCause() == null ? broken : broken.getCause())); }
        return out.toString();
    }
    static String saved(ServerLevel level, BlockPos at) { BlockEntity be = level.getBlockEntity(at); String s = be == null ? "nothing" : be.saveWithoutMetadata(level.registryAccess()).toString(); return s.length() > 2600 ? s.substring(0, 2600) + "..." : s; }
}
