package com.jayptucker.heroesevolved.builds;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * The builds an admin has marked in the old world, or brought from one ({@link BuildImport}; docs/falling-builds.md): where each stands, whose it is, when it was
 * last copied ({@link BuildKeeper} keeps the copies themselves) and whether it has come down in the new world.
 */
public final class Builds extends SavedData {
    private static final String NAME = "heroesevolved_builds";

    /** One build. Nobody's means everyone's: seen in space, but it never falls. */
    public static final class Build {
        public final String name;
        public final ResourceKey<Level> dimension;
        public final BlockPos min, max;
        final Map<UUID, String> owners = new LinkedHashMap<>();
        /** When it was last copied (the clock on the wall), why, and what was in it. */
        long copied;
        String why = "";
        int blocks;
        /** How far it reaches each way as it is seen in space, its land with it ({@link BuildLook#extent}); its box, until it has been copied. */
        Vec3i size;
        boolean fell;
        @Nullable BlockPos at;
        /** The folder of the old world it was brought from ({@link BuildImport}), or "": it stands nowhere in this one, and its copy is all there is of it. */
        String from = "";

        Build(String name, ResourceKey<Level> dimension, BlockPos min, BlockPos max) { this.name = name; this.dimension = dimension; this.min = min; this.max = max; this.size = max.subtract(min).offset(1, 1, 1); }

        public Collection<String> owners() { return List.copyOf(owners.values()); }
        public boolean owned(UUID id) { return owners.containsKey(id); }
        public long copied() { return copied; }
        public int blocks() { return blocks; }
        public boolean fell() { return fell; }
        public @Nullable BlockPos landed() { return at; }
        public Vec3i size() { return size; }
        public boolean imported() { return !from.isEmpty(); }
        BlockPos middle() { return new BlockPos((min.getX() + max.getX()) / 2, (min.getY() + max.getY()) / 2, (min.getZ() + max.getZ()) / 2); }

        /** A line for the console and the list. */
        public String line() {
            long minutes = (System.currentTimeMillis() - copied) / 60_000;
            String when = copied == 0 ? "not copied yet" : (imported() ? "brought from " + from + " " : "copied ") + (minutes < 1 ? "just now" : minutes < 120 ? minutes + " min ago" : minutes / 60 + " h ago") + (why.isEmpty() || imported() ? "" : " (" + why + ")");
            return name + ": " + (owners.isEmpty() ? "everyone's, so it never falls" : String.join(", ", owners.values())) + "; " + BuildMarking.size(min, max) + ", " + blocks + " blocks, " + when
                    + (fell ? "; came down at " + (at == null ? "?" : at.toShortString()) : "");
        }
    }

    private final Map<String, Build> builds = new TreeMap<>();

    public static Builds get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(Builds::new, Builds::load), NAME);
    }

    /** A name as it is kept: lower case letters, digits, - and _ (it is a file's name too), or null. */
    public static @Nullable String name(String raw) {
        String s = raw.toLowerCase(Locale.ROOT);
        return s.matches("[a-z0-9_-]{1,40}") ? s : null;
    }

    public Collection<Build> all() { return List.copyOf(builds.values()); }
    public @Nullable Build get(String name) { return builds.get(name.toLowerCase(Locale.ROOT)); }
    void put(Build b) { builds.put(b.name, b); setDirty(); }
    boolean remove(String name) { boolean was = builds.remove(name.toLowerCase(Locale.ROOT)) != null; if (was) setDirty(); return was; }

    /** What is still to come down for {@code owner}. */
    List<Build> owed(UUID owner) {
        List<Build> out = new ArrayList<>();
        for (Build b : builds.values()) if (b.owned(owner) && !b.fell && b.copied > 0) out.add(b);
        return out;
    }

    void copied(Build b, int blocks, String why) { b.copied = System.currentTimeMillis(); b.blocks = blocks; b.why = why; setDirty(); }
    void fell(Build b, @Nullable BlockPos at) { b.fell = at != null; b.at = at; setDirty(); }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Build b : builds.values()) {
            CompoundTag t = new CompoundTag();
            t.putString("name", b.name);
            t.putString("dimension", b.dimension.location().toString());
            t.put("min", NbtUtils.writeBlockPos(b.min));
            t.put("max", NbtUtils.writeBlockPos(b.max));
            ListTag owners = new ListTag();
            b.owners.forEach((id, who) -> { CompoundTag o = new CompoundTag(); o.putUUID("id", id); o.putString("name", who); owners.add(o); });
            t.put("owners", owners);
            t.putLong("copied", b.copied);
            t.putString("why", b.why);
            t.putInt("blocks", b.blocks);
            t.putIntArray("size", new int[]{b.size.getX(), b.size.getY(), b.size.getZ()});
            t.putBoolean("fell", b.fell);
            if (b.imported()) t.putString("from", b.from);
            if (b.at != null) t.put("at", NbtUtils.writeBlockPos(b.at));
            list.add(t);
        }
        tag.put("builds", list);
        return tag;
    }

    /** What was saved in {@code tag}, another world's too ({@link OldWorld}). */
    static Builds load(CompoundTag tag, @Nullable HolderLookup.Provider registries) {
        Builds out = new Builds();
        for (Tag raw : tag.getList("builds", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            ResourceLocation dimension = ResourceLocation.tryParse(t.getString("dimension"));
            var min = NbtUtils.readBlockPos(t, "min");
            var max = NbtUtils.readBlockPos(t, "max");
            String name = name(t.getString("name"));
            if (dimension == null || name == null || min.isEmpty() || max.isEmpty()) continue;
            Build b = new Build(name, ResourceKey.create(Registries.DIMENSION, dimension), min.get(), max.get());
            for (Tag o : t.getList("owners", Tag.TAG_COMPOUND)) b.owners.put(((CompoundTag) o).getUUID("id"), ((CompoundTag) o).getString("name"));
            b.copied = t.getLong("copied");
            b.why = t.getString("why");
            b.blocks = t.getInt("blocks");
            if (t.getIntArray("size") instanceof int[] size && size.length == 3) b.size = new Vec3i(size[0], size[1], size[2]);
            b.fell = t.getBoolean("fell");
            b.from = t.getString("from");
            b.at = NbtUtils.readBlockPos(t, "at").orElse(null);
            out.builds.put(name, b);
        }
        return out;
    }
}
