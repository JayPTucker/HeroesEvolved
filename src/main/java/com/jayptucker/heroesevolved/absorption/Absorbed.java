package com.jayptucker.heroesevolved.absorption;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Who holds whose power, for the whole world: one stolen power per absorber, and (for a person) whom it was taken from.
 * Kept in the world, not on the absorber, so a victim who is offline when it is taken, or when it comes back, is
 * answered the moment they are asked ({@link AbsorptionService#taken}).
 */
public final class Absorbed extends SavedData {
    static final String NAME = HeroesEvolved.MOD_ID + "_absorbed";

    /**
     * A stolen power: what it is, whose it was, their name, and whether they were a person (who can have it back) or a
     * creature (a gifted mob or villager, whose gift is simply gone).
     */
    public record Hold(ResourceLocation power, UUID from, String name, boolean person) {}

    private final Map<UUID, Hold> holds = new HashMap<>();
    /** For people only: whose power each victim's is held by. */
    private final Map<UUID, UUID> holders = new HashMap<>();

    public static Absorbed get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(Absorbed::new, Absorbed::load), NAME);
    }

    /** The power {@code absorber} holds, or null. */
    public @Nullable Hold hold(UUID absorber) { return holds.get(absorber); }

    /** Who holds {@code victim}'s power, or null. */
    public @Nullable UUID holder(UUID victim) { return holders.get(victim); }

    /** The hold {@code victim}'s power is in, or null. */
    public @Nullable Hold takenFrom(UUID victim) {
        UUID holder = holders.get(victim);
        return holder == null ? null : holds.get(holder);
    }

    Map<UUID, Hold> all() { return Map.copyOf(holds); }

    void put(UUID absorber, Hold hold) {
        remove(absorber);
        holds.put(absorber, hold);
        if (hold.person()) holders.put(hold.from(), absorber);
        setDirty();
    }

    @Nullable Hold remove(UUID absorber) {
        Hold hold = holds.remove(absorber);
        if (hold != null && hold.person()) holders.remove(hold.from(), absorber);
        if (hold != null) setDirty();
        return hold;
    }

    private static Absorbed load(CompoundTag tag, HolderLookup.Provider registries) {
        Absorbed data = new Absorbed();
        for (Tag entry : tag.getList("holds", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) entry;
            ResourceLocation power = ResourceLocation.tryParse(c.getString("power"));
            if (power == null || !c.hasUUID("absorber") || !c.hasUUID("from")) continue;
            Hold hold = new Hold(power, c.getUUID("from"), c.getString("name"), c.getBoolean("person"));
            data.holds.put(c.getUUID("absorber"), hold);
            if (hold.person()) data.holders.put(hold.from(), c.getUUID("absorber"));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        holds.forEach((absorber, hold) -> {
            CompoundTag c = new CompoundTag();
            c.putUUID("absorber", absorber);
            c.putString("power", hold.power().toString());
            c.putUUID("from", hold.from());
            c.putString("name", hold.name());
            c.putBoolean("person", hold.person());
            list.add(c);
        });
        tag.put("holds", list);
        return tag;
    }
}
