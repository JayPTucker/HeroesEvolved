package com.jayptucker.heroesevolved.dungeon;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.LinkedHashMap;
import java.util.Map;

/** Where each dungeon stands and how far into it people have got, kept with the save. */
public final class DungeonData extends SavedData {
    static final String NAME = HeroesEvolved.MOD_ID + "_dungeons";

    /** One dungeon's place: chosen before it is built, so what points to it can already point there. */
    static final class Site {
        final String name;
        final BlockPos origin;
        boolean built;
        /** The room being fought: every one before it is won. As many as there are rooms once it is cleared. */
        int open;
        /** Game time someone last fought in it, and when it was cleared (-1: not). */
        long touched, clearedAt = -1;
        int clears;

        Site(String name, BlockPos origin) { this.name = name; this.origin = origin.immutable(); }
    }

    final Map<String, Site> sites = new LinkedHashMap<>();
    /** The powers the hole tore out of the people of this save: what the Endborn carry. */
    private final java.util.Set<String> lost = new java.util.LinkedHashSet<>();

    /** Who has been told that their compass isn't pointing home. */
    private final java.util.Set<String> told = new java.util.LinkedHashSet<>();
    /** Whether this is the first time {@code player} notices, which it now isn't. */
    boolean notices(net.minecraft.server.level.ServerPlayer player) {
        if (!told.add(player.getStringUUID())) return false;
        setDirty();
        return true;
    }

    /** Someone crosses, and the hole keeps their power ({@code newworld/Crossing}). */
    public static void lose(net.minecraft.server.level.ServerPlayer player) {
        var power = com.jayptucker.heroesevolved.gifted.GiftedMobs.powerOf(player);
        if (power == null || !com.jayptucker.heroesevolved.gifted.GiftedMobs.powers().contains(power)) return;
        DungeonData data = get(player.getServer());
        if (data.lost.add(power.toString())) data.setDirty();
    }
    /** The old powers the players of this world lost to the hole. */
    public java.util.List<net.minecraft.resources.ResourceLocation> lost() { return lost.stream().map(net.minecraft.resources.ResourceLocation::parse).toList(); }
    /** One of the powers lost here, or any of the old ones if nobody here lost any. */
    public net.minecraft.resources.ResourceLocation lost(net.minecraft.util.RandomSource random) {
        if (lost.isEmpty()) return com.jayptucker.heroesevolved.gifted.GiftedMobs.randomPower(random);
        return net.minecraft.resources.ResourceLocation.parse(java.util.List.copyOf(lost).get(random.nextInt(lost.size())));
    }

    public static DungeonData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(DungeonData::new, DungeonData::load), NAME);
    }

    private static DungeonData load(CompoundTag tag, HolderLookup.Provider registries) {
        DungeonData data = new DungeonData();
        for (var power : tag.getList("lost_powers", net.minecraft.nbt.Tag.TAG_STRING)) data.lost.add(power.getAsString());
        for (var id : tag.getList("told", net.minecraft.nbt.Tag.TAG_STRING)) data.told.add(id.getAsString());
        for (String name : tag.getAllKeys()) {
            if (name.equals("lost_powers") || name.equals("told")) continue;
            CompoundTag c = tag.getCompound(name);
            if (!c.contains("origin")) continue;
            Site s = new Site(name, BlockPos.of(c.getLong("origin")));
            s.built = c.getBoolean("built");
            s.open = c.getInt("open");
            s.touched = c.getLong("touched");
            s.clearedAt = c.getLong("cleared");
            s.clears = c.getInt("clears");
            data.sites.put(name, s);
        }
        return data;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        sites.forEach((name, s) -> {
            CompoundTag c = new CompoundTag();
            c.putLong("origin", s.origin.asLong());
            c.putBoolean("built", s.built);
            c.putInt("open", s.open);
            c.putLong("touched", s.touched);
            c.putLong("cleared", s.clearedAt);
            c.putInt("clears", s.clears);
            tag.put(name, c);
        });
        net.minecraft.nbt.ListTag powers = new net.minecraft.nbt.ListTag();
        for (String power : lost) powers.add(net.minecraft.nbt.StringTag.valueOf(power));
        tag.put("lost_powers", powers);
        net.minecraft.nbt.ListTag ids = new net.minecraft.nbt.ListTag();
        for (String id : told) ids.add(net.minecraft.nbt.StringTag.valueOf(id));
        tag.put("told", ids);
        return tag;
    }
}
