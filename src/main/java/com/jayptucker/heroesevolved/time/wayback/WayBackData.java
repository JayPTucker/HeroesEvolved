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
 * Vibe owner's vision can show them even while they are offline. Whether Sylar was beaten there: the moment is won once
 * a world, and after that the sword never pulls again (December 2026, the user).
 */
public final class WayBackData extends SavedData {
    private boolean travelled, won, read;
    private int trips;
    /**
     * Whose later self came back to stop Sylar, and by coming showed him how to travel (WayBackButterfly): how he went
     * forward and took Claire. Named for the older story, in which he read them (its saves still load).
     */
    private @Nullable UUID readFrom;
    private String readName = "";
    private @Nullable UUID owner;
    private String ownerName = "";

    public static WayBackData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new Factory<>(WayBackData::new, WayBackData::load), "heroesevolved_way_back");
    }

    public boolean travelled() { return travelled; }
    /** Whether a trip has beaten Sylar: the sword won't pull anyone back again (the console still can, and resets it). */
    public boolean won() { return won; }
    /** Whether Sylar escaped the frozen city, shown how to travel (the way back's win). */
    public boolean read() { return read; }
    public @Nullable UUID readFrom() { return readFrom; }
    public String readName() { return readName; }

    /** Sylar learned to travel from {@code who}'s later self (null: nobody was there) and folded away. */
    public void read(@Nullable UUID who, String name) {
        read = true;
        readFrom = who;
        readName = name == null ? "" : name;
        setDirty();
    }
    public int trips() { return trips; }
    public @Nullable UUID owner() { return owner; }
    public String ownerName() { return ownerName; }

    void went() {
        travelled = true;
        trips++;
        setDirty();
    }

    /** A trip came home with Sylar beaten. */
    public void win() {
        if (won) return;
        won = true;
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
    public void reset() {
        travelled = false;
        won = false;
        read = false;
        readFrom = null;
        readName = "";
        trips = 0;
        setDirty();
    }

    public static WayBackData load(CompoundTag tag, HolderLookup.Provider registries) {
        WayBackData data = new WayBackData();
        data.travelled = tag.getBoolean("travelled");
        data.won = tag.getBoolean("won");
        data.trips = tag.getInt("trips");
        if (tag.hasUUID("owner")) data.owner = tag.getUUID("owner");
        data.ownerName = tag.getString("owner_name");
        data.read = tag.getBoolean("read");
        if (tag.hasUUID("read_from")) data.readFrom = tag.getUUID("read_from");
        data.readName = tag.getString("read_name");
        return data;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("travelled", travelled);
        tag.putBoolean("won", won);
        tag.putInt("trips", trips);
        if (owner != null) tag.putUUID("owner", owner);
        tag.putString("owner_name", ownerName);
        tag.putBoolean("read", read);
        if (readFrom != null) tag.putUUID("read_from", readFrom);
        tag.putString("read_name", readName);
        return tag;
    }
}
