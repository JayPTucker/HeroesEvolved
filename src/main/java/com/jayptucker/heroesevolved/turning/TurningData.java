package com.jayptucker.heroesevolved.turning;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import com.jayptucker.heroesevolved.town.Observatory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** What a world remembers of turning its flare aside: where Guynorman lives and what he knows, which masts are turned, and whether the Director has been beaten. */
public final class TurningData extends SavedData {
    private static final Factory<TurningData> FACTORY = new Factory<>(TurningData::new, TurningData::load);

    /** Guynorman's observatory, for good: the first that anyone came near. */
    public Observatory.@Nullable Dome home;
    /** The town it is in, by its bell, once known. */
    public @Nullable BlockPos town;
    /** The nearest observatory a search found, before anyone has been to one: what people in other towns point at. */
    public Observatory.@Nullable Dome hint;
    /** The town Theresa lives in, by its bell, once known ({@link Theresa}). */
    public @Nullable BlockPos hers;
    /** Whether he has hung his own photograph up ({@link Neighbour#hang}): once, whatever anybody does with it after. */
    boolean hung;
    /** Who has met him, and Theresa, and who has shown him the photograph. */
    public final Set<UUID> met = new HashSet<>(), metTheresa = new HashSet<>(), shown = new HashSet<>();
    /** He has read what Noonday kept, and knows what the masts are for. */
    public boolean plan;
    /** The feet of the masts that have been turned round, in the order they were ({@link Masts#NEEDED} are enough), and how far others have come. */
    public final List<BlockPos> masts = new ArrayList<>();
    public final Map<BlockPos, Float> charge = new HashMap<>();
    /** How often the Director has been beaten in this world. */
    public int beaten;

    public static TurningData get(MinecraftServer server) { return server.overworld().getDataStorage().computeIfAbsent(FACTORY, HeroesEvolved.MOD_ID + "_turning"); }

    /** As if none of it had happened: he and Theresa have met nobody. Where he lives stays. */
    public void clear() {
        met.clear(); metTheresa.clear(); shown.clear(); masts.clear(); charge.clear();
        plan = false;
        beaten = 0;
        setDirty();
    }

    static TurningData load(CompoundTag tag, HolderLookup.Provider registries) {
        TurningData d = new TurningData();
        d.home = dome(tag, "home");
        d.hint = dome(tag, "hint");
        if (tag.contains("town")) d.town = BlockPos.of(tag.getLong("town"));
        if (tag.contains("hers")) d.hers = BlockPos.of(tag.getLong("hers"));
        d.hung = tag.getBoolean("hung");
        ids(tag, "met", d.met); ids(tag, "theresa", d.metTheresa); ids(tag, "shown", d.shown);
        d.plan = tag.getBoolean("plan");
        d.beaten = tag.getInt("beaten");
        for (Tag t : tag.getList("masts", Tag.TAG_LONG)) d.masts.add(BlockPos.of(((LongTag) t).getAsLong()));
        for (Tag t : tag.getList("charge", Tag.TAG_COMPOUND)) d.charge.put(BlockPos.of(((CompoundTag) t).getLong("at")), ((CompoundTag) t).getFloat("share"));
        return d;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        dome(tag, "home", home);
        dome(tag, "hint", hint);
        if (town != null) tag.putLong("town", town.asLong());
        if (hers != null) tag.putLong("hers", hers.asLong());
        tag.putBoolean("hung", hung);
        tag.put("met", ids(met)); tag.put("theresa", ids(metTheresa)); tag.put("shown", ids(shown));
        tag.putBoolean("plan", plan);
        tag.putInt("beaten", beaten);
        ListTag m = new ListTag(), c = new ListTag();
        for (BlockPos p : masts) m.add(LongTag.valueOf(p.asLong()));
        charge.forEach((at, share) -> { CompoundTag t = new CompoundTag(); t.putLong("at", at.asLong()); t.putFloat("share", share); c.add(t); });
        tag.put("masts", m);
        tag.put("charge", c);
        return tag;
    }

    private static Observatory.@Nullable Dome dome(CompoundTag tag, String key) {
        if (!tag.contains(key)) return null;
        CompoundTag t = tag.getCompound(key);
        return new Observatory.Dome(BlockPos.of(t.getLong("at")), Rotation.values()[Math.clamp(t.getInt("turn"), 0, 3)]);
    }
    private static void dome(CompoundTag tag, String key, Observatory.@Nullable Dome dome) {
        if (dome == null) return;
        CompoundTag t = new CompoundTag();
        t.putLong("at", dome.origin().asLong());
        t.putInt("turn", dome.turn().ordinal());
        tag.put(key, t);
    }
    private static void ids(CompoundTag tag, String key, Set<UUID> into) { for (Tag t : tag.getList(key, Tag.TAG_INT_ARRAY)) into.add(NbtUtils.loadUUID(t)); }
    private static ListTag ids(Set<UUID> from) { ListTag l = new ListTag(); from.forEach(id -> l.add(NbtUtils.createUUID(id))); return l; }
}
