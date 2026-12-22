package com.jayptucker.heroesevolved.heavyweight;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Chests, barrels and furnaces that are on somebody's shoulder, with everything in them (the hidden technique Moving Day).
 * Written with the world, so a crash while one is carried puts it back where it stood instead of losing what was inside.
 */
public final class Stored extends SavedData {
    private static final String NAME = HeroesEvolved.MOD_ID + "_heavyweight_stores";
    /** The longest a furnace catches up on when it is put down. */
    private static final int COOKS = 6000;
    private record Store(BlockPos at, BlockState state, CompoundTag tag) {}
    private final Map<UUID, Store> stores = new HashMap<>();
    /** Those in somebody's hands now; any other is left from before the server stopped. */
    private static final Map<UUID, Long> HELD = new HashMap<>();

    static Stored get(ServerLevel level) { return level.getDataStorage().computeIfAbsent(new Factory<>(Stored::new, Stored::load), NAME); }

    private static Stored load(CompoundTag tag, HolderLookup.Provider registries) {
        Stored out = new Stored();
        for (Tag t : tag.getList("stores", Tag.TAG_COMPOUND)) {
            CompoundTag one = (CompoundTag) t;
            out.stores.put(one.getUUID("id"), new Store(BlockPos.of(one.getLong("at")), Block.stateById(one.getInt("state")), one.getCompound("tag")));
        }
        return out;
    }
    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        stores.forEach((id, s) -> {
            CompoundTag one = new CompoundTag();
            one.putUUID("id", id); one.putLong("at", s.at.asLong()); one.putInt("state", Block.getId(s.state)); one.put("tag", s.tag);
            list.add(one);
        });
        tag.put("stores", list);
        return tag;
    }

    /** Takes the block at {@code at} up, contents and all; its number, for putting it down again. */
    static UUID up(ServerLevel level, BlockPos at) {
        BlockEntity holds = level.getBlockEntity(at);
        if (holds == null) return null;
        UUID id = UUID.randomUUID();
        Stored data = get(level);
        data.stores.put(id, new Store(at.immutable(), level.getBlockState(at), holds.saveWithFullMetadata(level.registryAccess())));
        data.setDirty();
        HELD.put(id, level.getGameTime());
        // Emptied first: a container that is taken away spills what is in it.
        level.removeBlockEntity(at);
        level.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
        return id;
    }
    /** Stands it at {@code at} with everything still in it; a furnace has gone on cooking. */
    static void down(ServerLevel level, UUID id, BlockPos at) {
        Stored data = get(level);
        Store s = data.stores.remove(id);
        Long since = HELD.remove(id);
        if (s == null) return;
        data.setDirty();
        level.setBlock(at, s.state, Block.UPDATE_ALL);
        BlockEntity holds = level.getBlockEntity(at);
        if (holds == null) return;
        holds.loadWithComponents(s.tag, level.registryAccess());
        holds.setChanged();
        if (holds instanceof AbstractFurnaceBlockEntity furnace && since != null) {
            int ticks = (int) Math.min(COOKS, level.getGameTime() - since);
            for (int i = 0; i < ticks; i++) AbstractFurnaceBlockEntity.serverTick(level, at, level.getBlockState(at), furnace);
        }
        level.sendBlockUpdated(at, level.getBlockState(at), level.getBlockState(at), Block.UPDATE_ALL);
    }
    /** Back where it came from, or as near above it as there is room. */
    static void back(ServerLevel level, UUID id) {
        Store s = get(level).stores.get(id);
        if (s == null) return;
        BlockPos at = s.at;
        while (at.getY() < level.getMaxBuildHeight() - 1 && !level.getBlockState(at).canBeReplaced()) at = at.above();
        down(level, id, at);
    }
    /** What a crash left in nobody's hands goes back once its place is loaded. */
    static void tick(ServerLevel level) {
        if (level.getGameTime() % 40 != 0) return;
        Stored data = get(level);
        if (data.stores.isEmpty()) return;
        for (Map.Entry<UUID, Store> e : Map.copyOf(data.stores).entrySet())
            if (!HELD.containsKey(e.getKey()) && level.hasChunkAt(e.getValue().at)) back(level, e.getKey());
    }
    static void clear() { HELD.clear(); }
}
