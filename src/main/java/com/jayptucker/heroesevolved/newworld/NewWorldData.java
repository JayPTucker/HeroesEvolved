package com.jayptucker.heroesevolved.newworld;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What a world keeps of the crossing (docs/the-new-world.md): everyone who has come down into the new world, how and
 * when, where they struck, and what stayed behind with the old world (the power they had, its Mastery, what was in their
 * ender chest), kept for the way back a later update brings. Also whether the new End's way out has been set down.
 */
public final class NewWorldData extends SavedData {
    public static final String NAME = "heroesevolved_new_world";

    /**
     * One player who crossed. {@code how}: "sylar" (taken at his death), "walked" (went into the hole later), "newcomer"
     * (joined after the End was won), "began" (joined a world that begins with the fall: {@link Beginning}), "admin". {@code power}: the power the crossing took (null for none), with the
     * Mastery they had in it. {@code enderChest}: what their ender chest held, left in the old world. {@code burnt}: what
     * the fall burned (newworld/Burning), for the console's undo. {@code before}: this is not their first fall, so nothing
     * more of theirs burns.
     */
    public record Crossed(String name, long when, long whenMillis, String how, @Nullable ResourceLocation power, long mastery,
                          ListTag enderChest, BlockPos landing, boolean landed, ListTag burnt, boolean before) {
        Crossed landedAt(BlockPos at) { return new Crossed(name, when, whenMillis, how, power, mastery, enderChest, at, true, burnt, before); }
        /** They never had an old world: they came into this one with nothing of theirs. */
        public boolean began() { return "began".equals(how); }
        /** Nothing of theirs burns as they fall: they have only what the server itself gave them. */
        boolean bare() { return began() || "newcomer".equals(how); }
        /** Pieces of the End come down after them: everyone the black hole took, and everyone in a world that begins with the fall. */
        boolean debris() { return began() || "sylar".equals(how) || "walked".equals(how); }
        /** Falling again toward {@code at}: what they first left behind, and what burned, is kept. */
        Crossed again(BlockPos at) { return new Crossed(name, when, whenMillis, how, power, mastery, enderChest, at, false, burnt, true); }
    }

    private final Map<UUID, Crossed> crossed = new LinkedHashMap<>();
    /** Where pieces of the End are still to come down round someone who struck, until each has (they may leave before then). */
    private final Map<UUID, List<BlockPos>> owed = new LinkedHashMap<>();
    private boolean podium, oldPowers, begins;
    private long firstLandfall = -1;
    /** Who the blade's shards went into (worldwalking/Bearer), and whether they have heard the beat that isn't theirs. */
    private @Nullable UUID bearer;
    private String bearerName = "";
    private boolean heard;
    /** Whom the burst blade's pieces still stand out of, and since when (endgame/BladeWounds): until they are up after the fall. */
    private @Nullable UUID wounded;
    private long woundedAt = -1;
    /** Who still has the fall's dirt and blood on them, and since when (newworld/Grime). */
    private final Map<UUID, Long> grimy = new LinkedHashMap<>();

    public static NewWorldData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(NewWorldData::new, NewWorldData::load), NAME);
    }

    public Map<UUID, Crossed> crossed() { return crossed; }
    public @Nullable Crossed crossed(UUID id) { return crossed.get(id); }
    public boolean has(UUID id) { return crossed.containsKey(id); }
    public boolean any() { return !crossed.isEmpty(); }

    /** Every landing so far, for spacing the next one. */
    public List<BlockPos> landings() {
        List<BlockPos> out = new ArrayList<>();
        for (Crossed c : crossed.values()) out.add(c.landing());
        return out;
    }

    void cross(UUID id, Crossed record) { crossed.put(id, record); owed.remove(id); setDirty(); }

    /** The pieces of the End still to come down round {@code id}. */
    List<BlockPos> owed(UUID id) { return List.copyOf(owed.getOrDefault(id, List.of())); }

    void owe(UUID id, List<BlockPos> pieces) {
        if (pieces.isEmpty()) return;
        owed.computeIfAbsent(id, k -> new ArrayList<>()).addAll(pieces);
        setDirty();
    }

    /** One of them is on its way. */
    void came(UUID id, BlockPos piece) {
        List<BlockPos> left = owed.get(id);
        if (left == null || !left.remove(piece)) return;
        if (left.isEmpty()) owed.remove(id);
        setDirty();
    }

    /** None of them will come (the console called the fall off). */
    void oweNothing(UUID id) { if (owed.remove(id) != null) setDirty(); }

    /** The fall burned something of {@code id}'s (as Burning and WornGear write a stack). */
    void burnt(UUID id, CompoundTag stack) {
        Crossed c = crossed.get(id);
        if (c == null) return;
        c.burnt().add(stack);
        setDirty();
    }

    void landed(UUID id, BlockPos at, long now) {
        Crossed c = crossed.get(id);
        if (c == null) return;
        crossed.put(id, c.landedAt(at));
        if (firstLandfall < 0) firstLandfall = now;
        setDirty();
    }

    /** The console's undo: forgets {@code id} crossed (their power and ender chest are not given back). */
    boolean forget(UUID id) { boolean was = crossed.remove(id) != null; oweNothing(id); if (was) setDirty(); return was; }

    /** Whether the new End's way out (its exit portal) has been set down. */
    public boolean podium() { return podium; }
    void podium(boolean placed) { podium = placed; setDirty(); }

    /** The console's switch: old powers may be given to those who crossed (testing only; off by default). */
    public boolean oldPowers() { return oldPowers; }
    void oldPowers(boolean allowed) { oldPowers = allowed; setDirty(); }

    /** Whether this world begins with the fall ({@link Beginning}). */
    public boolean begins() { return begins; }
    void begins(boolean now) { begins = now; setDirty(); }

    public @Nullable UUID bearer() { return bearer; }
    public String bearerName() { return bearerName; }
    public void bearer(@Nullable UUID id, String name) { bearer = id; bearerName = name; heard = false; setDirty(); }
    public @Nullable UUID wounded() { return wounded; }
    public long woundedAt() { return woundedAt; }
    public void wounded(@Nullable UUID id, long at) { wounded = id; woundedAt = at; setDirty(); }
    Map<UUID, Long> grimy() { return grimy; }
    void grimy(UUID id, long from) { grimy.put(id, from); setDirty(); }
    void clean(UUID id) { if (grimy.remove(id) != null) setDirty(); }
    public boolean heard() { return heard; }
    public void heard(boolean now) { heard = now; setDirty(); }

    /** When the world's first player struck the new world's ground (game time), or -1. */
    public long firstLandfall() { return firstLandfall; }

    public static NewWorldData load(CompoundTag t, HolderLookup.Provider access) {
        NewWorldData d = new NewWorldData();
        d.podium = t.getBoolean("podium");
        d.oldPowers = t.getBoolean("old_powers");
        d.begins = t.getBoolean("begins");
        if (t.hasUUID("bearer")) { d.bearer = t.getUUID("bearer"); d.bearerName = t.getString("bearer_name"); d.heard = t.getBoolean("bearer_heard"); }
        if (t.hasUUID("wounded")) { d.wounded = t.getUUID("wounded"); d.woundedAt = t.getLong("wounded_at"); }
        for (Tag raw : t.getList("grimy", Tag.TAG_COMPOUND)) if (raw instanceof CompoundTag g && g.hasUUID("id")) d.grimy.put(g.getUUID("id"), g.getLong("from"));
        d.firstLandfall = t.contains("first_landfall") ? t.getLong("first_landfall") : -1;
        for (Tag raw : t.getList("crossed", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) raw;
            if (!c.hasUUID("id")) continue;
            ResourceLocation power = c.contains("power") ? ResourceLocation.tryParse(c.getString("power")) : null;
            BlockPos landing = NbtUtils.readBlockPos(c, "landing").orElse(BlockPos.ZERO);
            d.crossed.put(c.getUUID("id"), new Crossed(c.getString("name"), c.getLong("when"), c.getLong("when_millis"), c.getString("how"),
                    power, c.getLong("mastery"), c.getList("ender_chest", Tag.TAG_COMPOUND), landing, c.getBoolean("landed"),
                    c.getList("burnt", Tag.TAG_COMPOUND), c.getBoolean("before")));
            for (long piece : c.getLongArray("owed")) d.owed.computeIfAbsent(c.getUUID("id"), k -> new ArrayList<>()).add(BlockPos.of(piece));
        }
        return d;
    }

    @Override public CompoundTag save(CompoundTag t, HolderLookup.Provider access) {
        t.putBoolean("podium", podium);
        t.putBoolean("old_powers", oldPowers);
        t.putBoolean("begins", begins);
        t.putLong("first_landfall", firstLandfall);
        if (bearer != null) { t.putUUID("bearer", bearer); t.putString("bearer_name", bearerName); t.putBoolean("bearer_heard", heard); }
        if (wounded != null) { t.putUUID("wounded", wounded); t.putLong("wounded_at", woundedAt); }
        ListTag dirty = new ListTag();
        grimy.forEach((id, from) -> { CompoundTag g = new CompoundTag(); g.putUUID("id", id); g.putLong("from", from); dirty.add(g); });
        if (!dirty.isEmpty()) t.put("grimy", dirty);
        ListTag list = new ListTag();
        crossed.forEach((id, c) -> {
            CompoundTag e = new CompoundTag();
            e.putUUID("id", id);
            e.putString("name", c.name());
            e.putLong("when", c.when());
            e.putLong("when_millis", c.whenMillis());
            e.putString("how", c.how());
            if (c.power() != null) e.putString("power", c.power().toString());
            e.putLong("mastery", c.mastery());
            e.put("ender_chest", c.enderChest());
            e.put("landing", NbtUtils.writeBlockPos(c.landing()));
            e.putBoolean("landed", c.landed());
            if (!c.burnt().isEmpty()) e.put("burnt", c.burnt());
            if (c.before()) e.putBoolean("before", true);
            if (owed.containsKey(id)) e.putLongArray("owed", owed.get(id).stream().mapToLong(BlockPos::asLong).toArray());
            list.add(e);
        });
        t.put("crossed", list);
        return t;
    }
}
