package com.jayptucker.heroesevolved.builds;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.endgame.hole.Inrush;
import com.jayptucker.heroesevolved.newworld.Burning;
import com.jayptucker.heroesevolved.newworld.NewWorldGen;
import com.jayptucker.heroesevolved.radio.EmergencyBand;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The chests of a build, and whatever else in it keeps things (docs/falling-builds.md): which blocks those are, and what
 * the fall leaves of what was in them. They always come through; some of the stacks inside are ash ({@link #share}, half
 * of them unless the server says otherwise). Worked on the block's own saved data, wherever in it a stack is, so a
 * modded store needs nothing of its own here, and nothing is counted twice by blocks that only show another's contents.
 */
final class Stores {
    private Stores() {}

    /** Stores that aren't vanilla containers inside (Create's vaults, drawers): these come through with what they hold as well. */
    static final TagKey<Block> HOLDS = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "fall_brings_with_contents"));
    private static final Map<BlockState, Boolean> CONTAINERS = new ConcurrentHashMap<>();

    /** Whether {@code s} is a chest, a barrel, a furnace or anything else that keeps things in it. */
    static boolean is(BlockState s) { return s.hasBlockEntity() && (s.is(HOLDS) || CONTAINERS.computeIfAbsent(s, Stores::container)); }

    private static boolean container(BlockState s) {
        // (Every Compat makes Functional Storage's drawers in every other mod's wood: no list could name them all.)
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(s.getBlock());
        if (id.getNamespace().equals("everycomp") && id.getPath().startsWith("fs/")) return true;
        try { return s.getBlock() instanceof EntityBlock b && b.newBlockEntity(BlockPos.ZERO, s) instanceof Container; }
        catch (RuntimeException | LinkageError broken) { return false; }
    }

    /** What {@code be} has in it, as it saves itself. Loot nobody has found yet isn't anybody's: it stays behind. */
    static @Nullable CompoundTag read(BlockEntity be, RegistryAccess registries) {
        try { return clean(be.saveWithoutMetadata(registries)); }
        catch (RuntimeException broken) {
            HeroesEvolved.LOGGER.error("Couldn't copy what is in {} at {}", be.getBlockState(), be.getBlockPos(), broken);
            return null;
        }
    }

    /** What a block's own saved data {@code t} is as a build takes it along (changed here, and given back). On the server's thread. */
    static CompoundTag clean(CompoundTag t) {
        t.remove("LootTable");
        t.remove("LootTableSeed");
        // Create's vaults save which vault they are part of, by its place and size: moved as they are, they went on
        // showing what was in the old one. So each is a new one of a single block, and finds its neighbours again.
        if (t.contains("Controller") || t.contains("LastKnownPos") || t.contains("Size") && t.contains("Length")) {
            t.remove("Controller");
            t.remove("LastKnownPos");
            t.putInt("Size", 1);
            t.putInt("Length", 1);
            t.putBoolean("Uninitialized", true);
        }
        // Sophisticated Storage's keep a picture of what they show on the front: those aren't stacks, and it makes it again.
        t.getCompound("storageWrapper").remove("renderInfo");
        // And none of Mekanism's is on the old one's frequency: it would open what is still in the old world.
        t.remove("component_frequency");
        NewWorldGen.Rules rules = NewWorldGen.rules();
        QioDrives.sweep(t, held -> Inrush.tearable(held) && !lost(BuiltInRegistries.ITEM.getKey(held.getItem()), rules));
        return t;
    }

    /** How much of what was in the chests is ash, 0 to 1: their own number, not the pack's. */
    static double share() { return HeroesEvolvedConfig.COMMON.newWorldChestAshPercent.get() / 100.0; }

    /** How many stacks came down, and how many of them are ash. */
    record Left(int stacks, int ash) {}

    /**
     * Burns {@code share} of all the stacks in {@code stores} (each a copy of its own, changed here), picked at random over
     * all of them together, never more than that share of an odd number. What the new world leaves out is ash whatever its
     * luck, and is part of the share.
     */
    static Left burn(List<CompoundTag> stores, double share, NewWorldGen.Rules rules, RandomSource random) {
        List<Runnable> whole = new ArrayList<>();
        int ash = 0;
        for (CompoundTag t : stores) ash += sift(t, rules, whole);
        int all = whole.size() + ash;
        for (int n = (int) Math.floor(all * share + 1.0E-6) - ash; n > 0; n--, ash++) {
            int pick = random.nextInt(whole.size());
            whole.get(pick).run();
            whole.set(pick, whole.getLast());
            whole.removeLast();
        }
        return new Left(all, ash);
    }

    /** How many stacks are in {@code store}. */
    static int stacks(CompoundTag store, NewWorldGen.Rules rules) {
        List<Runnable> whole = new ArrayList<>();
        return sift(store.copy(), rules, whole) + whole.size();
    }

    /**
     * Goes through everything in {@code in}: the story's one-of-a-kind things are taken out (the one there is stays where
     * it is, in the old world), what the new world leaves out and every radio turn to ash, and what would burn each other stack
     * is added to {@code whole}. How many turned.
     */
    static int sift(Tag in, NewWorldGen.Rules rules, List<Runnable> whole) {
        int ash = 0;
        if (in instanceof CompoundTag t) {
            List<CompoundTag> sizes = sizes(t);
            if (!sizes.isEmpty()) return sized(t, sizes, rules, whole);
            for (String key : List.copyOf(t.getAllKeys())) if (single(t.get(key))) t.remove(key); else ash += thing(t.get(key), rules, whole);
        } else if (in instanceof ListTag list) {
            list.removeIf(e -> single(e) || e instanceof CompoundTag slot && slot.contains("slot") && single(slot.get("item")));
            for (Tag e : list) ash += thing(e, rules, whole);
        }
        return ash;
    }

    private static int thing(Tag at, NewWorldGen.Rules rules, List<Runnable> whole) {
        Item item = item(at);
        if (item == null) return sift(at, rules, whole);
        if (item == ModItems.ASH.get()) return 0;
        CompoundTag stack = (CompoundTag) at, parts = stack.getCompound("components");
        if (lost(BuiltInRegistries.ITEM.getKey(item), rules)) { burnt(stack); return 1; }
        // A box in a box (a shulker box, a bundle, a storage cell) comes as the chest does: what is in it is what burns.
        for (String inside : new String[]{"minecraft:container", "minecraft:bundle_contents", "ae2:storage_cell_inv"})
            if (parts.get(inside) instanceof ListTag held && !held.isEmpty()) return sift(held, rules, whole);
        long[] drive = QioDrives.held(parts);
        for (int i = 0; i < drive.length; i += 3) { long most = drive[i], least = drive[i + 1]; whole.add(() -> QioDrives.lose(parts, most, least)); }
        if (drive.length > 0) return 0;
        sift(parts, rules, new ArrayList<>());
        whole.add(() -> burnt(stack));
        return 0;
    }

    /** Whether the new world never has {@code id}. (An old radio never comes through, in a chest no more than in a pack: newworld/Burning.) */
    private static boolean lost(ResourceLocation id, NewWorldGen.Rules rules) { return EmergencyBand.isRadioId(id.toString()) || !rules.keeps(NewWorldGen.Kind.ITEM, id); }

    /**
     * The stacks in {@code t} if it is a drawer that shows one lot of something in each size it can be made into (blocks,
     * ingots, nuggets), or none. Storage Drawers' are a {@code Count} and a list, each with how many of the smallest it is
     * worth; Functional Storage's an {@code Amount}, the same by number, and the biggest again as the {@code Parent}.
     */
    private static List<CompoundTag> sizes(CompoundTag t) {
        List<CompoundTag> out = new ArrayList<>();
        if (t.get("Items") instanceof ListTag list && !list.isEmpty() && list.getCompound(0).contains("Conv")) for (Tag e : list) out.add(((CompoundTag) e).getCompound("Item"));
        else if (t.contains("Parent") && t.get("BigItems") instanceof CompoundTag big) for (String n : big.getAllKeys()) out.add(big.getCompound(n).getCompound("Stack"));
        out.removeIf(e -> item(e) == null);
        return out;
    }

    /** It is all one stack: it comes or burns together. (Burnt one size at a time, the others would still have given back what burnt.) */
    private static int sized(CompoundTag t, List<CompoundTag> sizes, NewWorldGen.Rules rules, List<Runnable> whole) {
        boolean lost = false;
        for (CompoundTag stack : sizes) {
            if (single(stack)) { only(t, false); return 0; }
            if (item(stack) == ModItems.ASH.get()) return 0;
            lost |= lost(ResourceLocation.parse(stack.getString("id")), rules);
            sift(stack.getCompound("components"), rules, new ArrayList<>());
        }
        if (lost) only(t, true); else whole.add(() -> only(t, true));
        return lost ? 1 : 0;
    }

    /** Such a drawer has ash in it now, or nothing. */
    private static void only(CompoundTag t, boolean ash) {
        CompoundTag stack = sizes(t).getFirst();
        burnt(stack);
        if (t.get("Items") instanceof ListTag list) {
            list.removeIf(e -> !ash || ((CompoundTag) e).getCompound("Item") != stack);
            for (Tag e : list) ((CompoundTag) e).putInt("Conv", 1);
            t.putInt("Count", ash ? Math.clamp(t.getInt("Count"), 1, 64) : 0);
            return;
        }
        CompoundTag big = t.getCompound("BigItems");
        for (String n : big.getAllKeys()) {
            CompoundTag size = big.getCompound(n);
            if (!ash || size.getCompound("Stack") != stack) size.put("Stack", new CompoundTag());
            size.putInt("Amount", 1);
        }
        t.put("Parent", ash ? stack.copy() : new CompoundTag());
        t.putInt("Amount", ash ? Math.clamp(t.getInt("Amount"), 1, 64) : 0);
    }

    private static boolean single(@Nullable Tag at) { Item item = item(at); return item != null && !Inrush.tearable(new ItemStack(item)); }

    /** The item {@code at} is a stack of, or null if it isn't one. (In AE2's storage cells the count is a {@code #}, and {@code #t} says it is items.) */
    private static @Nullable Item item(@Nullable Tag at) {
        if (!(at instanceof CompoundTag c) || !c.contains("id", Tag.TAG_STRING) || !c.contains("count", Tag.TAG_ANY_NUMERIC) && !c.getString("#t").equals("ae2:i")) return null;
        ResourceLocation id = ResourceLocation.tryParse(c.getString("id"));
        Item item = id == null ? null : BuiltInRegistries.ITEM.getOptional(id).orElse(null);
        return item == Items.AIR ? null : item;
    }

    /** {@code stack} is ash now, in the slot it was in. */
    private static void burnt(CompoundTag stack) {
        boolean cell = stack.contains("#");
        ItemStack ash = Burning.ash((int) Math.min(Integer.MAX_VALUE, cell ? stack.getLong("#") : stack.getInt("count")));
        stack.remove("components");
        stack.putString("id", BuiltInRegistries.ITEM.getKey(ash.getItem()).toString());
        if (cell) stack.putLong("#", ash.getCount()); else stack.putInt("count", ash.getCount());
    }
}
