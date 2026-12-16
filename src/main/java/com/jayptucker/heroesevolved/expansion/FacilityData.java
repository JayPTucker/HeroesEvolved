package com.jayptucker.heroesevolved.expansion;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.*;

/**
 * Each player's discoveries (idempotent), The Last Signal canvas's map, and the return tickets left by the retired Hourglass
 * Annex (spent by {@link com.jayptucker.heroesevolved.story.RetiredEpisodes}). The save keeps its old name.
 */
public final class FacilityData extends SavedData {
    public record ReturnPoint(ResourceLocation dimension, double x, double y, double z, float yaw, float pitch) {}
    int signalMapId = -1;
    public final Map<UUID, ReturnPoint> visitors = new HashMap<>();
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
        tag.putInt("signal_map", signalMapId);
        ListTag tickets = new ListTag(); visitors.forEach((id, p) -> {
            CompoundTag t = new CompoundTag(); t.putUUID("player", id); t.putString("dimension", p.dimension.toString());
            t.putDouble("x", p.x); t.putDouble("y", p.y); t.putDouble("z", p.z); t.putFloat("yaw", p.yaw); t.putFloat("pitch", p.pitch); tickets.add(t);
        }); tag.put("visitors", tickets);
        ListTag evidence = new ListTag(); discoveries.forEach((id, names) -> {
            CompoundTag t = new CompoundTag(); t.putUUID("player", id); ListTag list = new ListTag();
            names.stream().sorted().forEach(s -> list.add(StringTag.valueOf(s))); t.put("names", list); evidence.add(t);
        }); tag.put("discoveries", evidence); return tag;
    }
    public static FacilityData load(CompoundTag tag, HolderLookup.Provider registries) {
        var d = new FacilityData();
        d.signalMapId = tag.contains("signal_map") ? tag.getInt("signal_map") : -1;
        for (Tag value : tag.getList("visitors", Tag.TAG_COMPOUND)) {
            var t = (CompoundTag) value; var dimension = ResourceLocation.tryParse(t.getString("dimension"));
            if (dimension != null && t.hasUUID("player") && Double.isFinite(t.getDouble("x")) && Double.isFinite(t.getDouble("y")) && Double.isFinite(t.getDouble("z")))
                d.visitors.put(t.getUUID("player"), new ReturnPoint(dimension, t.getDouble("x"), t.getDouble("y"), t.getDouble("z"), t.getFloat("yaw"), t.getFloat("pitch")));
        }
        for (Tag value : tag.getList("discoveries", Tag.TAG_COMPOUND)) {
            var t = (CompoundTag) value; if (!t.hasUUID("player")) continue;
            for (Tag name : t.getList("names", Tag.TAG_STRING)) d.discover(t.getUUID("player"), name.getAsString());
        }
        return d;
    }
}
