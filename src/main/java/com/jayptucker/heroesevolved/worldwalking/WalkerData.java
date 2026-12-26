package com.jayptucker.heroesevolved.worldwalking;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What a Worldwalker keeps between sessions: the points of the blade left standing as waymarks, the last place they stood
 * in each dimension (a door leads only to one they have been in), which door they cut last, and the nine things on the
 * ledge in the old land (Pocket).
 */
public final class WalkerData extends SavedData {
    private static final String NAME = "heroesevolved_worldwalkers";
    public static final int POCKET = 9;

    /** A point of the blade standing in the ground. {@code biome}: what the place is called when it is chosen. */
    public record Mark(int id, ResourceKey<Level> level, BlockPos at, ResourceLocation biome) {}

    /** Somewhere they stood, and when: Crossroads leads to any of the last day's. */
    public record Stood(ResourceKey<Level> level, BlockPos at, ResourceLocation biome, long when) {}
    /** How far apart two of those are, how long one is kept, and how many. */
    static final int APART = 72, DAY = 24000, MOST_STOOD = 40;

    /** One player's. */
    public static final class Walker {
        public final List<Mark> marks = new ArrayList<>();
        /** The last place they stood in each dimension. */
        public final Map<ResourceKey<Level>, BlockPos> places = new LinkedHashMap<>();
        /** Where they have been in the last day, oldest first. */
        public final List<Stood> stood = new ArrayList<>();
        public final NonNullList<ItemStack> pocket = NonNullList.withSize(POCKET, ItemStack.EMPTY);
        /** What {@link Doors.Choice#key} they last cut a door to. */
        public String last = "";
        /** The day the bearer last used Unbroken. */
        public long unbroken = -1;
        /** Where they woke in the old world when they left it: the first thing their first cut opens on ({@link Waking}). */
        public @Nullable GlobalPos home;
        /** When (on the calendar, {@code village/Days}) the power began to sleep in them; {@link #NEVER}, or {@link #TAKEN} back while they were away ({@link Bearer}). */
        public long given = NEVER;
        /** Whether it has woken in them; and whether they have been told the other heartbeat is close. */
        public boolean woke, near;
        public static final long NEVER = -1, TAKEN = -2;
        /** Whether they know what the hilt opens ({@link ShopDoor}). */
        public boolean door;
        /** Where they last opened it from, and the way they faced as they did: where the shop's own door leads when they open it from inside. */
        public @Nullable GlobalPos from;
        public float fromYaw;
    }

    private final Map<UUID, Walker> walkers = new HashMap<>();
    private int next = 1;
    /** The console said who carries the shards (or that nobody does): nobody claims them by having had Space-Time. */
    private boolean chosen;
    /** Which of Hiro's hilts is the one there is ({@link Hilt}): one more each time Peter hands it back. */
    private int hilt;

    public boolean chosen() { return chosen; }
    void chosen(boolean now) { chosen = now; setDirty(); }

    int hilt() { return hilt; }
    void hilt(int now) { hilt = now; setDirty(); }

    public static WalkerData get(MinecraftServer server) { return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(WalkerData::new, WalkerData::load), NAME); }

    public Walker of(UUID id) { return walkers.computeIfAbsent(id, x -> new Walker()); }
    public Map<UUID, Walker> all() { return walkers; }

    Mark mark(UUID id, ResourceKey<Level> level, BlockPos at, ResourceLocation biome, int most) {
        Walker w = of(id);
        while (w.marks.size() >= Math.max(1, most)) w.marks.removeFirst();
        Mark mark = new Mark(next++, level, at.immutable(), biome);
        w.marks.add(mark);
        setDirty();
        return mark;
    }
    /** They stand at {@code at}: kept if it is somewhere they have not been today. */
    void stand(Walker w, ResourceKey<Level> level, BlockPos at, java.util.function.Supplier<ResourceLocation> biome, long now) {
        if (w.stood.removeIf(s -> now - s.when > DAY || s.when > now)) setDirty();
        for (int i = 0; i < w.stood.size(); i++) {
            Stood s = w.stood.get(i);
            if (!s.level.equals(level) || s.at.distSqr(at) > APART * APART) continue;
            // Still there: it is remembered from now, not from when they came.
            if (now - s.when > 1200) { w.stood.remove(i); w.stood.add(new Stood(level, s.at, s.biome, now)); setDirty(); }
            return;
        }
        while (w.stood.size() >= MOST_STOOD) w.stood.removeFirst();
        w.stood.add(new Stood(level, at.immutable(), biome.get(), now));
        setDirty();
    }
    void unmark(UUID id, Mark mark) { of(id).marks.remove(mark); setDirty(); }
    public void forget(UUID id) { if (walkers.remove(id) != null) setDirty(); }

    static WalkerData load(CompoundTag tag, HolderLookup.Provider registries) {
        WalkerData data = new WalkerData();
        data.next = Math.max(1, tag.getInt("next"));
        data.chosen = tag.getBoolean("chosen");
        data.hilt = tag.getInt("hilt");
        for (Tag raw : tag.getList("walkers", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) raw;
            if (!c.hasUUID("id")) continue;
            Walker w = data.of(c.getUUID("id"));
            for (Tag m : c.getList("marks", Tag.TAG_COMPOUND)) {
                CompoundTag t = (CompoundTag) m;
                ResourceKey<Level> level = level(t.getString("level"));
                BlockPos at = NbtUtils.readBlockPos(t, "at").orElse(null);
                ResourceLocation biome = ResourceLocation.tryParse(t.getString("biome"));
                if (level != null && at != null) w.marks.add(new Mark(t.getInt("id"), level, at, biome == null ? ResourceLocation.withDefaultNamespace("plains") : biome));
            }
            for (Tag m : c.getList("places", Tag.TAG_COMPOUND)) {
                CompoundTag t = (CompoundTag) m;
                ResourceKey<Level> level = level(t.getString("level"));
                BlockPos at = NbtUtils.readBlockPos(t, "at").orElse(null);
                if (level != null && at != null) w.places.put(level, at);
            }
            for (Tag m : c.getList("stood", Tag.TAG_COMPOUND)) {
                CompoundTag t = (CompoundTag) m;
                ResourceKey<Level> level = level(t.getString("level"));
                BlockPos at = NbtUtils.readBlockPos(t, "at").orElse(null);
                ResourceLocation biome = ResourceLocation.tryParse(t.getString("biome"));
                if (level != null && at != null) w.stood.add(new Stood(level, at, biome == null ? ResourceLocation.withDefaultNamespace("plains") : biome, t.getLong("when")));
            }
            ContainerHelper.loadAllItems(c.getCompound("pocket"), w.pocket, registries);
            w.last = c.getString("last");
            w.unbroken = c.contains("unbroken") ? c.getLong("unbroken") : -1;
            ResourceKey<Level> home = level(c.getString("home_level"));
            BlockPos bed = NbtUtils.readBlockPos(c, "home").orElse(null);
            if (home != null && bed != null) w.home = GlobalPos.of(home, bed);
            w.given = c.contains("given") ? c.getLong("given") : Walker.NEVER;
            w.woke = c.getBoolean("woke"); w.near = c.getBoolean("near");
            w.door = c.getBoolean("door"); w.fromYaw = c.getFloat("from_yaw");
            ResourceKey<Level> from = level(c.getString("from_level"));
            BlockPos stood = NbtUtils.readBlockPos(c, "from").orElse(null);
            if (from != null && stood != null) w.from = GlobalPos.of(from, stood);
        }
        return data;
    }
    private static @Nullable ResourceKey<Level> level(String id) { ResourceLocation at = ResourceLocation.tryParse(id); return at == null ? null : ResourceKey.create(Registries.DIMENSION, at); }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("next", next);
        tag.putBoolean("chosen", chosen);
        tag.putInt("hilt", hilt);
        ListTag list = new ListTag();
        walkers.forEach((id, w) -> {
            CompoundTag c = new CompoundTag();
            c.putUUID("id", id);
            ListTag marks = new ListTag(), places = new ListTag();
            for (Mark m : w.marks) {
                CompoundTag t = new CompoundTag();
                t.putInt("id", m.id); t.putString("level", m.level.location().toString()); t.put("at", NbtUtils.writeBlockPos(m.at)); t.putString("biome", m.biome.toString());
                marks.add(t);
            }
            w.places.forEach((level, at) -> { CompoundTag t = new CompoundTag(); t.putString("level", level.location().toString()); t.put("at", NbtUtils.writeBlockPos(at)); places.add(t); });
            ListTag stood = new ListTag();
            for (Stood s : w.stood) {
                CompoundTag t = new CompoundTag();
                t.putString("level", s.level.location().toString()); t.put("at", NbtUtils.writeBlockPos(s.at)); t.putString("biome", s.biome.toString()); t.putLong("when", s.when);
                stood.add(t);
            }
            c.put("stood", stood);
            c.put("marks", marks); c.put("places", places);
            c.put("pocket", ContainerHelper.saveAllItems(new CompoundTag(), w.pocket, registries));
            c.putString("last", w.last); c.putLong("unbroken", w.unbroken);
            if (w.home != null) { c.putString("home_level", w.home.dimension().location().toString()); c.put("home", NbtUtils.writeBlockPos(w.home.pos())); }
            c.putLong("given", w.given); c.putBoolean("woke", w.woke); c.putBoolean("near", w.near);
            c.putBoolean("door", w.door); c.putFloat("from_yaw", w.fromYaw);
            if (w.from != null) { c.putString("from_level", w.from.dimension().location().toString()); c.put("from", NbtUtils.writeBlockPos(w.from.pos())); }
            list.add(c);
        });
        tag.put("walkers", list);
        return tag;
    }
}
