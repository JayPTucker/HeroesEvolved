package com.jayptucker.heroesevolved.time.wayback;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * What the world remembers of the way back: whether anyone has gone back yet (the first Freeze with Hiro's sword pulls
 * at once; after that it takes a two-second hold), how many trips there have been, and who owns Space-Time, so the
 * Vibe owner's vision can show them even while they are offline.
 */
public final class WayBackData extends SavedData {
    private boolean travelled;
    private int trips;
    private @Nullable UUID owner;
    private String ownerName = "";

    public static WayBackData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new Factory<>(WayBackData::new, WayBackData::load), "heroesevolved_way_back");
    }

    public boolean travelled() { return travelled; }
    public int trips() { return trips; }
    public @Nullable UUID owner() { return owner; }
    public String ownerName() { return ownerName; }

    void went() {
        travelled = true;
        trips++;
        setDirty();
    }

    /** Remembers the owner of Space-Time (one a world) whenever they are seen. */
    void owner(UUID id, String name) {
        if (id.equals(owner) && name.equals(ownerName)) return;
        owner = id;
        ownerName = name;
        setDirty();
    }

    /** The admin's reset: the next Freeze with the sword pulls at once again. */
    void reset() {
        travelled = false;
        trips = 0;
        setDirty();
    }

    public static WayBackData load(CompoundTag tag, HolderLookup.Provider registries) {
        WayBackData data = new WayBackData();
        data.travelled = tag.getBoolean("travelled");
        data.trips = tag.getInt("trips");
        if (tag.hasUUID("owner")) data.owner = tag.getUUID("owner");
        data.ownerName = tag.getString("owner_name");
        return data;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("travelled", travelled);
        tag.putInt("trips", trips);
        if (owner != null) tag.putUUID("owner", owner);
        tag.putString("owner_name", ownerName);
        return tag;
    }
}
