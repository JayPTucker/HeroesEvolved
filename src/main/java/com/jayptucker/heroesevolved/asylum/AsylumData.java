package com.jayptucker.heroesevolved.asylum;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Who is in the Asylum (Trello #257) and how far each has come: a wing of their own (a slot along x), which rooms they
 * have opened, and their puzzles' answers. Kept through restarts, so logging out halfway leaves you where you were.
 */
public final class AsylumData extends SavedData {
    /** One fallen fighter's stay. {@code opened}: how many veils are open (0 until Hiro has spoken; 6 once past the doors). */
    public static final class Stay {
        public final int slot;
        public final String fight;
        public final long seed;
        public final GameType previous;
        public int opened;
        /** The doors' answer and which guide lies, shuffled again after a wrong door. */
        public boolean westRight, whiteLies, asked;
        /** How many times the doors have been reshuffled (it feeds the shuffle's seed). */
        public int shuffles;
        /** Wrong answers to the one in black's riddle: each one moves him on to another. */
        public int riddles;

        Stay(int slot, String fight, long seed, GameType previous) {
            this.slot = slot;
            this.fight = fight;
            this.seed = seed;
            this.previous = previous;
        }
    }

    private final Map<UUID, Stay> stays = new HashMap<>();

    public static AsylumData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(AsylumData::new, AsylumData::load), "heroesevolved_asylum");
    }

    public @Nullable Stay stay(UUID player) { return stays.get(player); }

    public Map<UUID, Stay> stays() { return java.util.Collections.unmodifiableMap(stays); }

    /** A new stay in the lowest free wing. */
    public Stay begin(UUID player, String fight, long seed, GameType previous) {
        Set<Integer> taken = new HashSet<>();
        for (Stay s : stays.values()) taken.add(s.slot);
        int slot = 0;
        while (taken.contains(slot)) slot++;
        Stay stay = new Stay(slot, fight, seed, previous);
        stays.put(player, stay);
        setDirty();
        return stay;
    }

    public @Nullable Stay end(UUID player) {
        Stay s = stays.remove(player);
        if (s != null) setDirty();
        return s;
    }

    public void changed() { setDirty(); }

    public static AsylumData load(CompoundTag tag, HolderLookup.Provider access) {
        AsylumData data = new AsylumData();
        for (Tag raw : tag.getList("stays", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            if (!t.hasUUID("player")) continue;
            GameType previous = GameType.byId(t.getInt("previous"));
            Stay s = new Stay(t.getInt("slot"), t.getString("fight"), t.getLong("seed"), previous);
            s.opened = t.getInt("opened");
            s.westRight = t.getBoolean("westRight");
            s.whiteLies = t.getBoolean("whiteLies");
            s.asked = t.getBoolean("asked");
            s.shuffles = t.getInt("shuffles");
            s.riddles = t.getInt("riddles");
            data.stays.put(t.getUUID("player"), s);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider access) {
        ListTag list = new ListTag();
        stays.forEach((id, s) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("player", id);
            t.putInt("slot", s.slot);
            t.putString("fight", s.fight);
            t.putLong("seed", s.seed);
            t.putInt("previous", s.previous.getId());
            t.putInt("opened", s.opened);
            t.putBoolean("westRight", s.westRight);
            t.putBoolean("whiteLies", s.whiteLies);
            t.putBoolean("asked", s.asked);
            t.putInt("shuffles", s.shuffles);
            t.putInt("riddles", s.riddles);
            list.add(t);
        });
        tag.put("stays", list);
        return tag;
    }
}
