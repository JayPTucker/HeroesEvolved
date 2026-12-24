package com.jayptucker.heroesevolved.landfalls;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * What the Navigator's chart has to remember besides the landings themselves ({@code newworld/NewWorldData}): how everyone looked and
 * what they could do when last seen, since most of them are away when somebody reads it; the country once it has been asked; and who
 * has been told what they are looking at.
 */
final class LandfallData extends SavedData {
    static final String NAME = "heroesevolved_landfalls";
    /** The longest skin kept: a profile's "textures", which run to about 1,500. */
    private static final int SKIN = 6000;

    /** Somebody as last seen: their skin (their profile's "textures", or "") and the new power awake in them, if any. */
    record Seen(String skin, @Nullable ResourceLocation power) {}

    final Map<UUID, Seen> seen = new LinkedHashMap<>();
    final Set<UUID> told = new HashSet<>();
    /** The country asked for, its middle and scale, how much of it has been answered, and the last whole answer. */
    int midX, midZ, scale, asked;
    byte[] asking = new byte[0], land = new byte[0];

    static LandfallData get(MinecraftServer server) { return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(LandfallData::new, LandfallData::load), NAME); }

    void saw(UUID id, String skin, @Nullable ResourceLocation power) {
        Seen now = new Seen(skin.length() > SKIN ? "" : skin, power);
        if (!now.equals(seen.put(id, now))) setDirty();
    }

    @Override public CompoundTag save(CompoundTag t, HolderLookup.Provider access) {
        ListTag list = new ListTag();
        seen.forEach((id, s) -> {
            CompoundTag e = new CompoundTag();
            e.putUUID("id", id);
            e.putString("skin", s.skin);
            if (s.power != null) e.putString("power", s.power.toString());
            list.add(e);
        });
        t.put("seen", list);
        ListTag knows = new ListTag();
        for (UUID id : told) { CompoundTag e = new CompoundTag(); e.putUUID("id", id); knows.add(e); }
        t.put("told", knows);
        // (A half-asked country is asked again.)
        if (land.length > 0) { t.putInt("x", midX); t.putInt("z", midZ); t.putInt("scale", scale); t.putByteArray("land", land); }
        return t;
    }
    static LandfallData load(CompoundTag t, HolderLookup.Provider access) {
        LandfallData d = new LandfallData();
        for (Tag raw : t.getList("seen", Tag.TAG_COMPOUND)) if (raw instanceof CompoundTag e && e.hasUUID("id"))
            d.seen.put(e.getUUID("id"), new Seen(e.getString("skin"), e.contains("power") ? ResourceLocation.tryParse(e.getString("power")) : null));
        for (Tag raw : t.getList("told", Tag.TAG_COMPOUND)) if (raw instanceof CompoundTag e && e.hasUUID("id")) d.told.add(e.getUUID("id"));
        if (t.getByteArray("land").length == ChartLayout.COLS * ChartLayout.ROWS) { d.midX = t.getInt("x"); d.midZ = t.getInt("z"); d.scale = t.getInt("scale"); d.land = t.getByteArray("land"); d.asked = d.land.length; }
        return d;
    }
}
