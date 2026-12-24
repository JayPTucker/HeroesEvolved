package com.jayptucker.heroesevolved.vibe;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Where doors have been opened, for {@link #KEPT} ticks: a hand in the wind finds them again ({@link Listening}), and Breach
 * can open to any it found. One list for each world, the oldest dropped first.
 */
final class DoorMemory extends SavedData {
    /** Three days of the game's clock. */
    static final int KEPT = 72000, MOST = 256;
    record Door(Vec3 feet, float yaw, long at, String who) {}

    private static final Factory<DoorMemory> FACTORY = new Factory<>(DoorMemory::new, DoorMemory::load);
    private final List<Door> doors = new ArrayList<>();

    private static DoorMemory of(ServerLevel level) { return level.getDataStorage().computeIfAbsent(FACTORY, HeroesEvolved.MOD_ID + "_doors"); }

    private static DoorMemory load(CompoundTag tag, HolderLookup.Provider registries) {
        DoorMemory out = new DoorMemory();
        for (Tag t : tag.getList("doors", Tag.TAG_COMPOUND)) {
            CompoundTag d = (CompoundTag) t;
            out.doors.add(new Door(new Vec3(d.getDouble("x"), d.getDouble("y"), d.getDouble("z")), d.getFloat("yaw"), d.getLong("at"), d.getString("who")));
        }
        return out;
    }
    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Door door : doors) {
            CompoundTag d = new CompoundTag();
            d.putDouble("x", door.feet.x); d.putDouble("y", door.feet.y); d.putDouble("z", door.feet.z);
            d.putFloat("yaw", door.yaw); d.putLong("at", door.at); d.putString("who", door.who);
            list.add(d);
        }
        tag.put("doors", list);
        return tag;
    }

    /** A door opened here. One that opens where another did only makes that one new again. */
    static void note(ServerPlayer owner, VibeBreaches.Mouth mouth) {
        if (mouth.flat()) return;
        DoorMemory memory = of(mouth.level());
        long now = mouth.level().getGameTime();
        Vec3 feet = mouth.airborne() ? mouth.feet().subtract(0, VibeGeometry.PORTAL_HEIGHT, 0) : mouth.feet();
        memory.doors.removeIf(d -> now - d.at > KEPT || d.feet.distanceToSqr(feet) < 4);
        while (memory.doors.size() >= MOST) memory.doors.removeFirst();
        memory.doors.add(new Door(feet, mouth.yaw(), now, owner.getGameProfile().getName()));
        memory.setDirty();
    }

    /** The doors opened within {@code radius} of {@code at} in the last three days, nearest first. */
    static List<Door> near(ServerLevel level, Vec3 at, double radius) {
        long now = level.getGameTime();
        List<Door> out = new ArrayList<>();
        for (Door d : of(level).doors) if (now - d.at <= KEPT && d.feet.distanceToSqr(at) <= radius * radius) out.add(d);
        out.sort(java.util.Comparator.comparingDouble(d -> d.feet.distanceToSqr(at)));
        return out;
    }
}
