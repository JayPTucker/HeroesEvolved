package com.jayptucker.heroesevolved.newpower;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Whom the new world has given a power, kept with the world: which, when it lay down to sleep in them, whether it has
 * woken, and whether that has been said ({@link NewPowerWokeEvent}). Only {@link Sleepers} writes it.
 */
public final class SleeperData extends SavedData {
    private static final String NAME = "heroesevolved_new_sleepers";

    /** One player's. */
    public static final class Sleeper {
        public String name = "";
        /** The power drawn for them, or null: none has been (a power the console gave them awake is only {@link #woke}). */
        public @Nullable ResourceLocation power;
        /** When it lay down in them, on the calendar ({@code village/Days}); {@link #NEVER} while it is only kept for them. */
        public long given = NEVER;
        /** "crossing", "eclipse" or "console". */
        public String why = "";
        /** A new power has woken in them; and everything that waits for their first has been told. */
        public boolean woke, told;
        public static final long NEVER = -1;
    }

    private final Map<UUID, Sleeper> sleepers = new LinkedHashMap<>();

    public static SleeperData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(SleeperData::new, SleeperData::load), NAME);
    }

    public Map<UUID, Sleeper> all() { return sleepers; }
    public @Nullable Sleeper sleeper(UUID id) { return sleepers.get(id); }
    Sleeper of(UUID id) { return sleepers.computeIfAbsent(id, x -> new Sleeper()); }
    boolean forget(UUID id) { boolean was = sleepers.remove(id) != null; if (was) setDirty(); return was; }

    static SleeperData load(CompoundTag tag, HolderLookup.Provider registries) {
        SleeperData data = new SleeperData();
        for (Tag raw : tag.getList("sleepers", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) raw;
            if (!c.hasUUID("id")) continue;
            Sleeper s = data.of(c.getUUID("id"));
            s.name = c.getString("name");
            s.power = c.contains("power") ? ResourceLocation.tryParse(c.getString("power")) : null;
            s.given = c.contains("given") ? c.getLong("given") : Sleeper.NEVER;
            s.why = c.getString("why");
            s.woke = c.getBoolean("woke");
            s.told = c.getBoolean("told");
        }
        return data;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        sleepers.forEach((id, s) -> {
            CompoundTag c = new CompoundTag();
            c.putUUID("id", id);
            c.putString("name", s.name);
            if (s.power != null) c.putString("power", s.power.toString());
            c.putLong("given", s.given);
            c.putString("why", s.why);
            c.putBoolean("woke", s.woke);
            c.putBoolean("told", s.told);
            list.add(c);
        });
        tag.put("sleepers", list);
        return tag;
    }
}
