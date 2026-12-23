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
 * woken, and whether that has been said ({@link NewPowerWokeEvent}); and what an operator decided about it beforehand
 * ({@link Choices}): a power set for somebody, and who is marked to be dealt the main four first. Only {@link Sleepers}
 * and {@link Choices} write it.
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
        /** They have seen a sign of what is kept for them, in the crater. Not saved: it lies down in them seconds later. */
        boolean shown;
        /** What slept in them was given to somebody else: they are due another, whatever they crossed with. */
        public boolean again;
        /** What still sleeps in someone who isn't here, though it is somebody else's now: it leaves them when they join. */
        public @Nullable ResourceLocation taken;
        public static final long NEVER = -1;
    }

    /** Whom a power is set for. */
    public record Choice(UUID id, String name) {}
    /** How many can be marked: one for each of the main four. */
    public static final int MARKS = NewPowers.MAIN.size();

    private final Map<UUID, Sleeper> sleepers = new LinkedHashMap<>();
    private final Map<ResourceLocation, Choice> set = new LinkedHashMap<>();
    private final Map<UUID, String> marked = new LinkedHashMap<>();

    public static SleeperData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(SleeperData::new, SleeperData::load), NAME);
    }

    public Map<UUID, Sleeper> all() { return sleepers; }
    public @Nullable Sleeper sleeper(UUID id) { return sleepers.get(id); }
    Sleeper of(UUID id) { return sleepers.computeIfAbsent(id, x -> new Sleeper()); }
    boolean forget(UUID id) { boolean was = sleepers.remove(id) != null; if (was) setDirty(); return was; }

    // ---- What the console decided

    public Map<ResourceLocation, Choice> choices() { return java.util.Collections.unmodifiableMap(set); }
    /** Whom {@code power} is set for, or null. */
    public @Nullable Choice choice(ResourceLocation power) { return set.get(power); }
    /** The power set for {@code id}, or null. */
    public @Nullable ResourceLocation set(UUID id) {
        for (var e : set.entrySet()) if (e.getValue().id().equals(id)) return e.getKey();
        return null;
    }
    /** Whether {@code power} is set for somebody other than {@code id}. */
    public boolean another(ResourceLocation power, UUID id) { return set.get(power) != null && !set.get(power).id().equals(id); }
    /** Everyone marked, by name, in the order they were. */
    public Map<UUID, String> marked() { return java.util.Collections.unmodifiableMap(marked); }

    /** One power for each, and one player for each power. */
    void set(ResourceLocation power, UUID id, String name) { unset(id); set.put(power, new Choice(id, name)); setDirty(); }
    void unset(UUID id) { if (set.values().removeIf(c -> c.id().equals(id))) setDirty(); }
    void unset(ResourceLocation power) { if (set.remove(power) != null) setDirty(); }
    void mark(UUID id, String name) { marked.put(id, name); setDirty(); }
    void unmark(UUID id) { if (marked.remove(id) != null) setDirty(); }
    Draw.Wishes wishes() {
        Map<UUID, ResourceLocation> by = new LinkedHashMap<>();
        set.forEach((power, c) -> by.put(c.id(), power));
        return new Draw.Wishes(by, java.util.Set.copyOf(marked.keySet()));
    }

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
            s.again = c.getBoolean("again");
            s.taken = c.contains("taken") ? ResourceLocation.tryParse(c.getString("taken")) : null;
        }
        for (Tag raw : tag.getList("set", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) raw;
            ResourceLocation power = ResourceLocation.tryParse(c.getString("power"));
            if (c.hasUUID("id") && NewPowers.is(power)) data.set.put(power, new Choice(c.getUUID("id"), c.getString("name")));
        }
        for (Tag raw : tag.getList("marked", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) raw;
            if (c.hasUUID("id")) data.marked.put(c.getUUID("id"), c.getString("name"));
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
            c.putBoolean("again", s.again);
            if (s.taken != null) c.putString("taken", s.taken.toString());
            list.add(c);
        });
        tag.put("sleepers", list);
        ListTag choices = new ListTag();
        set.forEach((power, to) -> {
            CompoundTag c = new CompoundTag();
            c.putString("power", power.toString());
            c.putUUID("id", to.id());
            c.putString("name", to.name());
            choices.add(c);
        });
        tag.put("set", choices);
        ListTag marks = new ListTag();
        marked.forEach((id, name) -> {
            CompoundTag c = new CompoundTag();
            c.putUUID("id", id);
            c.putString("name", name);
            marks.add(c);
        });
        tag.put("marked", marks);
        return tag;
    }
}
