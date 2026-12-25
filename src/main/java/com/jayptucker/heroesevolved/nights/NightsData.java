package com.jayptucker.heroesevolved.nights;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** What the new world's nights ({@link Nights}) remember between them, kept with the save. Days are {@code village/Days}' numbers. */
public final class NightsData extends SavedData {
    static final String NAME = HeroesEvolved.MOD_ID + "_nights";

    /** The night {@link #tonight} was decided for, and the hour of the day it is due. */
    long day = -1;
    Nights.Tonight tonight = Nights.Tonight.NOTHING;
    int hour = Nights.SOONEST;
    /** The last night they came for anybody, and the first (-1: they never have). */
    long lastHunt = -1, first = -1;
    /** The night they felt the first new power wake ({@link Felt}; -1: they haven't). */
    long felt = -1;
    /** The night Tomas said what he had to say (-1: he hasn't). */
    long warned = -1;
    /** Whoever has had tonight's visit, by id. */
    final Set<String> came = new LinkedHashSet<>();
    /** The old powers that have already come back in a monster here. */
    final Set<String> woken = new LinkedHashSet<>();
    /** The clock ({@code village/Days}) from which another creature with an old power may turn up near somebody. */
    final Map<UUID, Long> light = new HashMap<>();

    public static NightsData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(NightsData::new, NightsData::load), NAME);
    }

    private static NightsData load(CompoundTag tag, HolderLookup.Provider registries) {
        NightsData d = new NightsData();
        d.day = tag.getLong("day");
        d.tonight = Nights.Tonight.values()[Math.clamp(tag.getInt("tonight"), 0, Nights.Tonight.values().length - 1)];
        d.hour = tag.getInt("hour");
        d.lastHunt = tag.getLong("last_hunt");
        d.first = tag.getLong("first");
        d.felt = tag.contains("felt") ? tag.getLong("felt") : -1;
        d.warned = tag.getLong("warned");
        for (Tag id : tag.getList("came", Tag.TAG_STRING)) d.came.add(id.getAsString());
        for (Tag id : tag.getList("woken", Tag.TAG_STRING)) d.woken.add(id.getAsString());
        CompoundTag light = tag.getCompound("light");
        for (String id : light.getAllKeys()) d.light.put(UUID.fromString(id), light.getLong(id));
        return d;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLong("day", day);
        tag.putInt("tonight", tonight.ordinal());
        tag.putInt("hour", hour);
        tag.putLong("last_hunt", lastHunt);
        tag.putLong("first", first);
        tag.putLong("felt", felt);
        tag.putLong("warned", warned);
        tag.put("came", strings(came));
        tag.put("woken", strings(woken));
        CompoundTag next = new CompoundTag();
        light.forEach((id, at) -> next.putLong(id.toString(), at));
        tag.put("light", next);
        return tag;
    }
    private static ListTag strings(Set<String> all) {
        ListTag list = new ListTag();
        for (String s : all) list.add(StringTag.valueOf(s));
        return list;
    }
}
