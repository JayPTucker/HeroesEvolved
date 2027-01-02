package com.jayptucker.heroesevolved.expansion;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.*;

/** Each player's discoveries (idempotent). The save keeps its old name. */
public final class FacilityData extends SavedData {
    private final Map<UUID, Set<String>> discoveries = new HashMap<>();
    public static FacilityData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(FacilityData::new, FacilityData::load), "heroesevolved_unwritten_annex");
    }
    public boolean discover(UUID player, String name) {
        var found = discoveries.computeIfAbsent(player, id -> new HashSet<>());
        if (found.size() >= 64 || !found.add(name)) return false;
        setDirty(); return true;
    }
    public boolean discovered(UUID player, String name) { return discoveries.getOrDefault(player, Set.of()).contains(name); }
    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag evidence = new ListTag(); discoveries.forEach((id, names) -> {
            CompoundTag t = new CompoundTag(); t.putUUID("player", id); ListTag list = new ListTag();
            names.stream().sorted().forEach(s -> list.add(StringTag.valueOf(s))); t.put("names", list); evidence.add(t);
        }); tag.put("discoveries", evidence); return tag;
    }
    public static FacilityData load(CompoundTag tag, HolderLookup.Provider registries) {
        var d = new FacilityData();
        for (Tag value : tag.getList("discoveries", Tag.TAG_COMPOUND)) {
            var t = (CompoundTag) value; if (!t.hasUUID("player")) continue;
            for (Tag name : t.getList("names", Tag.TAG_STRING)) d.discover(t.getUUID("player"), name.getAsString());
        }
        return d;
    }
}
