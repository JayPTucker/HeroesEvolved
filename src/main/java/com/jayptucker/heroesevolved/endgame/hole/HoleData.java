package com.jayptucker.heroesevolved.endgame.hole;

import com.jayptucker.heroesevolved.endgame.EndData;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * What a world keeps of the black hole and of everyone it holds (part one of 2.0: docs/2.0-plan.md, "Releases"). Kept
 * so 2.0 can do the real crossing the first time each held player logs in after it: who, when (the world's clock and the
 * real date), where they were taken and where they came from, and the game mode their body was in. Nothing else about a
 * held player changes: their power, inventory, level and Mastery stay in their own player data, as they were.
 */
public final class HoleData extends SavedData {
    public static final String NAME = "heroesevolved_black_hole";

    /**
     * One held player. {@code how}: "sylar" (in the End when he died), "walked" (went in later), "admin" (a console
     * test). {@code home} is where they entered the End from, or null if unknown.
     */
    public record Held(String name, long since, long sinceMillis, ResourceKey<Level> takenIn, Vec3 takenAt,
                       @Nullable ResourceKey<Level> homeIn, @Nullable Vec3 home, GameType mode, String how) {}

    private boolean open, old, seen, flareCleared, updated;
    private Vec3 at = Vec3.ZERO;
    private long openedAt = -1, drawnAt = -1;
    private final Set<UUID> drawn = new LinkedHashSet<>();
    private final Map<UUID, Held> held = new LinkedHashMap<>();
    private final Set<UUID> releasing = new LinkedHashSet<>();
    private final Set<UUID> toldFlare = new LinkedHashSet<>();
    /** Eating the End (HoleEater): when it begins (game time, -1 for never), its schedule once begun, when it finished, and how many blocks it has eaten. */
    private long eatFrom = -1, eatDone = -1, eaten;
    private float @Nullable [] schedule;
    /** Some of the End's island has gone into it, and hasn't been made whole since ({@link EndIsland}). */
    private boolean bitten;

    public static HoleData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(HoleData::new, HoleData::load), NAME);
    }

    public boolean open() { return open; }
    public Vec3 at() { return at; }
    public long openedAt() { return openedAt; }
    /** Opened by the update, in a world that won its End before part one (no film of his death: nobody saw it). */
    public boolean old() { return old; }
    /** Whether anyone has seen an old world's hole tear open yet (its short scene plays for the first to come near). */
    public boolean seen() { return seen; }
    public long drawnAt() { return drawnAt; }
    public Set<UUID> drawn() { return drawn; }
    public Map<UUID, Held> held() { return held; }
    public @Nullable Held held(UUID id) { return held.get(id); }
    public boolean holds(UUID id) { return held.containsKey(id); }
    /** Released by the console while offline: let go the next time they log in. */
    public Set<UUID> releasing() { return releasing; }
    /** A flare countdown was running when this world took the update, and was cleared (its players are told once). */
    public boolean flareCleared() { return flareCleared; }
    /** Whether this world has had part one's one-time update (a running flare cleared, an old win's hole opened). */
    public boolean updated() { return updated; }
    public boolean toldFlare(UUID id) { return toldFlare.contains(id); }
    /** Whether it eats the End (begun, or about to): game time it begins at, or -1. */
    public long eatFrom() { return eatFrom; }
    public boolean eats() { return eatFrom >= 0; }
    /** Its schedule ({@link HoleGeometry#schedule}), or null until it begins eating. */
    public float @Nullable [] schedule() { return schedule; }
    /** Game time its last block went, or -1 while it is still eating (or never began). */
    public long eatDone() { return eatDone; }
    public long eaten() { return eaten; }
    public boolean bitten() { return bitten; }
    void bitten(boolean value) { if (bitten != value) { bitten = value; setDirty(); } }

    void openAt(Vec3 where, long now, boolean byUpdate) {
        open = true; at = where; openedAt = now; old = byUpdate; seen = !byUpdate; setDirty();
    }
    void seenNow(long now) { seen = true; openedAt = now; setDirty(); }
    void draw(Set<UUID> who, long now) { drawn.clear(); drawn.addAll(who); drawnAt = now; setDirty(); }
    void undraw(UUID id) { if (drawn.remove(id)) setDirty(); }
    void hold(UUID id, Held record) { held.put(id, record); drawn.remove(id); releasing.remove(id); setDirty(); }
    @Nullable Held release(UUID id) { Held was = held.remove(id); releasing.remove(id); if (was != null) setDirty(); return was; }
    void releaseLater(UUID id) { if (held.containsKey(id) && releasing.add(id)) setDirty(); }
    void flareCleared(boolean value) { flareCleared = value; setDirty(); }
    void updated(boolean value) { updated = value; setDirty(); }
    void tellFlare(UUID id) { if (toldFlare.add(id)) setDirty(); }
    void eatFrom(long when) { eatFrom = when; eatDone = -1; schedule = null; eaten = 0; setDirty(); }
    void schedule(float[] value) { schedule = value; setDirty(); }
    void eatDone(long when) { eatDone = when; setDirty(); }
    void ate(int blocks) { if (blocks > 0) { eaten += blocks; setDirty(); } }
    /** The console's reset: no hole and nobody drawn (anyone held is let go first, by {@link BlackHole#reset}). */
    void close() { open = false; old = false; seen = false; at = Vec3.ZERO; openedAt = -1; drawnAt = -1; drawn.clear(); eatFrom = eatDone = -1; eaten = 0; schedule = null; setDirty(); }

    public static HoleData load(CompoundTag t, HolderLookup.Provider access) {
        HoleData d = new HoleData();
        d.open = t.getBoolean("open"); d.old = t.getBoolean("old"); d.seen = t.getBoolean("seen"); d.flareCleared = t.getBoolean("flare_cleared"); d.updated = t.getBoolean("updated");
        if (t.contains("at")) d.at = EndData.vector(t.getCompound("at"));
        d.openedAt = t.contains("opened_at") ? t.getLong("opened_at") : -1;
        d.drawnAt = t.contains("drawn_at") ? t.getLong("drawn_at") : -1;
        d.eatFrom = t.contains("eat_from") ? t.getLong("eat_from") : -1;
        d.eatDone = t.contains("eat_done") ? t.getLong("eat_done") : -1;
        d.eaten = t.getLong("eaten");
        d.bitten = t.getBoolean("bitten") || d.eaten > 0;
        if (t.contains("schedule", Tag.TAG_INT_ARRAY)) {
            int[] bits = t.getIntArray("schedule");
            d.schedule = new float[bits.length];
            for (int i = 0; i < bits.length; i++) d.schedule[i] = Float.intBitsToFloat(bits[i]);
        }
        for (Tag raw : t.getList("drawn", Tag.TAG_COMPOUND)) if (((CompoundTag) raw).hasUUID("id")) d.drawn.add(((CompoundTag) raw).getUUID("id"));
        for (Tag raw : t.getList("releasing", Tag.TAG_COMPOUND)) if (((CompoundTag) raw).hasUUID("id")) d.releasing.add(((CompoundTag) raw).getUUID("id"));
        for (Tag raw : t.getList("told_flare", Tag.TAG_COMPOUND)) if (((CompoundTag) raw).hasUUID("id")) d.toldFlare.add(((CompoundTag) raw).getUUID("id"));
        for (Tag raw : t.getList("held", Tag.TAG_COMPOUND)) {
            CompoundTag h = (CompoundTag) raw;
            if (!h.hasUUID("id")) continue;
            ResourceKey<Level> takenIn = dimension(h.getString("taken_in"));
            ResourceKey<Level> homeIn = h.contains("home_in") ? dimension(h.getString("home_in")) : null;
            GameType mode = GameType.byId(h.getInt("mode"));
            d.held.put(h.getUUID("id"), new Held(h.getString("name"), h.getLong("since"), h.getLong("since_millis"),
                    takenIn == null ? Level.END : takenIn, EndData.vector(h.getCompound("taken_at")),
                    homeIn, h.contains("home") ? EndData.vector(h.getCompound("home")) : null, mode, h.getString("how")));
        }
        return d;
    }

    private static @Nullable ResourceKey<Level> dimension(String id) {
        ResourceLocation at = ResourceLocation.tryParse(id);
        return at == null ? null : ResourceKey.create(Registries.DIMENSION, at);
    }

    private static ListTag ids(Set<UUID> ids) {
        ListTag list = new ListTag();
        for (UUID id : ids) { CompoundTag c = new CompoundTag(); c.putUUID("id", id); list.add(c); }
        return list;
    }

    @Override public CompoundTag save(CompoundTag t, HolderLookup.Provider access) {
        t.putBoolean("open", open); t.putBoolean("old", old); t.putBoolean("seen", seen); t.putBoolean("flare_cleared", flareCleared); t.putBoolean("updated", updated);
        t.put("at", EndData.vector(at)); t.putLong("opened_at", openedAt); t.putLong("drawn_at", drawnAt);
        t.putLong("eat_from", eatFrom); t.putLong("eat_done", eatDone); t.putLong("eaten", eaten); t.putBoolean("bitten", bitten);
        if (schedule != null) {
            int[] bits = new int[schedule.length];
            for (int i = 0; i < bits.length; i++) bits[i] = Float.floatToIntBits(schedule[i]);
            t.putIntArray("schedule", bits);
        }
        t.put("drawn", ids(drawn)); t.put("releasing", ids(releasing)); t.put("told_flare", ids(toldFlare));
        ListTag list = new ListTag();
        held.forEach((id, h) -> {
            CompoundTag c = new CompoundTag();
            c.putUUID("id", id); c.putString("name", h.name()); c.putLong("since", h.since()); c.putLong("since_millis", h.sinceMillis());
            c.putString("taken_in", h.takenIn().location().toString()); c.put("taken_at", EndData.vector(h.takenAt()));
            if (h.homeIn() != null && h.home() != null) { c.putString("home_in", h.homeIn().location().toString()); c.put("home", EndData.vector(h.home())); }
            c.putInt("mode", h.mode().getId()); c.putString("how", h.how());
            list.add(c);
        });
        t.put("held", list);
        return t;
    }
}
