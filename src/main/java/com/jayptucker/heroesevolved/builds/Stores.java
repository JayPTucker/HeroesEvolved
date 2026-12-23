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
        try { return s.getBlock() instanceof EntityBlock b && b.newBlockEntity(BlockPos.ZERO, s) instanceof Container; }
        catch (RuntimeException | LinkageError broken) { return false; }
    }

    /** What {@code be} has in it, as it saves itself. Loot nobody has found yet isn't anybody's: it stays behind. */
    static @Nullable CompoundTag read(BlockEntity be, RegistryAccess registries) {
        try {
            CompoundTag t = be.saveWithoutMetadata(registries);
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
            return t;
        } catch (RuntimeException broken) {
            HeroesEvolved.LOGGER.error("Couldn't copy what is in {} at {}", be.getBlockState(), be.getBlockPos(), broken);
            return null;
        }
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
        List<CompoundTag> whole = new ArrayList<>();
        int ash = 0;
        for (CompoundTag t : stores) ash += sift(t, rules, whole);
        int all = whole.size() + ash;
        for (int n = (int) Math.floor(all * share + 1.0E-6) - ash; n > 0; n--, ash++) {
            int pick = random.nextInt(whole.size());
            burnt(whole.get(pick));
            whole.set(pick, whole.getLast());
            whole.removeLast();
        }
        return new Left(all, ash);
    }

    /** How many stacks are in {@code store}. */
    static int stacks(CompoundTag store, NewWorldGen.Rules rules) {
        List<CompoundTag> whole = new ArrayList<>();
        return sift(store.copy(), rules, whole) + whole.size();
    }

    /**
     * Goes through everything in {@code in}: the story's one-of-a-kind things are taken out (the one there is stays where
     * it is, in the old world), what the new world leaves out and every radio turn to ash, and the other stacks are added to {@code whole}.
     * How many turned.
     */
    static int sift(Tag in, NewWorldGen.Rules rules, List<CompoundTag> whole) {
        int ash = 0;
        if (in instanceof CompoundTag t) {
            for (String key : List.copyOf(t.getAllKeys())) if (single(t.get(key))) t.remove(key); else ash += thing(t.get(key), rules, whole);
        } else if (in instanceof ListTag list) {
            list.removeIf(e -> single(e) || e instanceof CompoundTag slot && slot.contains("slot") && single(slot.get("item")));
            for (Tag e : list) ash += thing(e, rules, whole);
        }
        return ash;
    }

    private static int thing(Tag at, NewWorldGen.Rules rules, List<CompoundTag> whole) {
        Item item = item(at);
        if (item == null) return sift(at, rules, whole);
        if (item == ModItems.ASH.get()) return 0;
        CompoundTag stack = (CompoundTag) at, parts = stack.getCompound("components");
        // (An old radio never comes through, in a chest no more than in a pack: newworld/Burning.)
        if (EmergencyBand.isRadioId(stack.getString("id")) || !rules.keeps(NewWorldGen.Kind.ITEM, BuiltInRegistries.ITEM.getKey(item))) { burnt(stack); return 1; }
        // A box in a box (a shulker box, a bundle) comes as the chest does: what is in it is what burns.
        for (String inside : new String[]{"minecraft:container", "minecraft:bundle_contents"})
            if (parts.get(inside) instanceof ListTag held && !held.isEmpty()) return sift(held, rules, whole);
        sift(parts, rules, new ArrayList<>());
        whole.add(stack);
        return 0;
    }

    private static boolean single(@Nullable Tag at) { Item item = item(at); return item != null && !Inrush.tearable(new ItemStack(item)); }

    /** The item {@code at} is a stack of, or null if it isn't one. */
    private static @Nullable Item item(@Nullable Tag at) {
        if (!(at instanceof CompoundTag c) || !c.contains("id", Tag.TAG_STRING) || !c.contains("count", Tag.TAG_ANY_NUMERIC)) return null;
        ResourceLocation id = ResourceLocation.tryParse(c.getString("id"));
        Item item = id == null ? null : BuiltInRegistries.ITEM.getOptional(id).orElse(null);
        return item == Items.AIR ? null : item;
    }

    /** {@code stack} is ash now, in the slot it was in. */
    private static void burnt(CompoundTag stack) {
        ItemStack ash = Burning.ash(stack.getInt("count"));
        stack.remove("components");
        stack.putString("id", BuiltInRegistries.ITEM.getKey(ash.getItem()).toString());
        stack.putInt("count", ash.getCount());
    }
}
