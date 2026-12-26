package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * What a world keeps of Volume Two: the beat it is on and since when, who the story waits for, what each player
 * is remembered for, and the smaller things a scene needs to know happened. Read and changed through {@link Reborn}.
 */
public final class RebornData extends SavedData {
    private static final Factory<RebornData> FACTORY = new Factory<>(RebornData::new, RebornData::load);

    Beat beat = Beat.TOWN;
    /** The calendar's time ({@code village/Days.clock}) when this beat began. */
    long since;
    /** Switched off in the console: the town stays, and nothing of the story happens in it. */
    boolean off;
    /** Whether {@link #cast} is settled: from the kitchen table on nobody new is waited for. */
    boolean closed;
    /** Those who fell together, by name, once settled. */
    final Map<UUID, String> cast = new LinkedHashMap<>();
    /** Those an admin took off the list: the story goes on without them. */
    final Set<UUID> without = new HashSet<>();
    private final Map<Deed, Set<UUID>> deeds = new EnumMap<>(Deed.class);
    /** Mastery the story owes to somebody whose new power isn't awake yet. */
    final Map<UUID, Integer> owed = new LinkedHashMap<>();
    /** How many stops of Lily's tour ({@link Tour}) are behind them. */
    int stop;
    /** What each player told her when she asked, by the question's name. */
    final Map<UUID, CompoundTag> answers = new LinkedHashMap<>();
    /** The calendar's time when the girders fell, or -1: the quiet days after it are counted from then ({@link RadioCalls}, {@link Holding}). */
    long fell = -1;
    /** The day on which Peter was told about Lily ({@link Aftermath#told}), or -1 (never, or before this was kept). */
    long toldOn = -1;
    /** Where the light of Chapter Two came down, or null before it is chosen ({@link CrashSite}): it stays, whatever the story does. */
    @org.jetbrains.annotations.Nullable CrashGeometry.Place crash;
    /** Whoever is worn out, and the ticks they still have to rest ({@link Worn}). */
    final Map<UUID, Integer> worn = new LinkedHashMap<>();
    /** What a scene has changed in the world for as long as it lasts, as it was ({@link NightTown}): put back when it is over, or when the world starts again. */
    private final Map<net.minecraft.core.BlockPos, net.minecraft.world.level.block.state.BlockState> kept = new LinkedHashMap<>();
    /** Things that have happened, by a name of the scene's own. */
    private final Set<String> flags = new HashSet<>();

    public static RebornData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, HeroesEvolved.MOD_ID + "_reborn");
    }

    public boolean flag(String name) { return flags.contains(name); }
    /** Notes that {@code name} happened (or didn't after all); true if that is news. */
    public boolean flag(String name, boolean now) {
        boolean news = now ? flags.add(name) : flags.remove(name);
        if (news) setDirty();
        return news;
    }
    /** The one thing that happened whose name begins so, or null. */
    @org.jetbrains.annotations.Nullable String flagged(String begins) { return flags.stream().filter(flag -> flag.startsWith(begins)).findFirst().orElse(null); }
    /** {@code at} was {@code is} before it is changed. (Changed twice, it is still what it was the first time.) */
    void keep(net.minecraft.core.BlockPos at, net.minecraft.world.level.block.state.BlockState is) { if (kept.putIfAbsent(at.immutable(), is) == null) setDirty(); }
    /** What was at {@code at}, which is about to be there again; null if nothing of it was changed. */
    @org.jetbrains.annotations.Nullable net.minecraft.world.level.block.state.BlockState kept(net.minecraft.core.BlockPos at) {
        var was = kept.remove(at);
        if (was != null) setDirty();
        return was;
    }
    List<net.minecraft.core.BlockPos> kept() { return List.copyOf(kept.keySet()); }
    boolean did(Deed deed, UUID id) { return deeds.getOrDefault(deed, Set.of()).contains(id); }
    boolean doing(Deed deed, UUID id) {
        if (!deeds.computeIfAbsent(deed, d -> new HashSet<>()).add(id)) return false;
        setDirty();
        return true;
    }

    /**
     * What stands changed in the world, said by whoever changed it: each of them looks at its own and puts it back when the
     * story is before it. Forgotten, the tower would stay burnt out and Guynorman's dome dark.
     */
    private static final Set<String> STANDING = Set.of(NoonTower.HEADED, NoonTower.BURNT, NoonTower.DARK, Aftermath.NOTED, Aftermath.DARK, DeepHall.CLOCK, CrashSite.DUG, Smoke.LAMP_LIT, Hammering.GROUND, Hammering.BELOW);

    /** None of the flags that begin so has happened. */
    void unflag(String begins) { if (flags.removeIf(flag -> flag.startsWith(begins))) setDirty(); }

    /**
     * As if the chapter hadn't begun: nobody met, nothing done. Who has been paid for what stays, or starting over would pay twice;
     * and so does what an admin has switched, and what is still to be put back in the world ({@link #STANDING}).
     */
    void restart() {
        beat = Beat.TOWN;
        closed = false;
        cast.clear();
        flags.removeIf(flag -> !flag.equals(Team.ANYONE) && !STANDING.contains(flag));
        stop = 0;
        fell = -1;
        toldOn = -1;
        answers.clear();
        setDirty();
    }

    // ------------------------------------------------------------------

    static RebornData load(CompoundTag tag, HolderLookup.Provider access) {
        RebornData d = new RebornData();
        d.beat = Beat.byId(tag.getString("beat"));
        d.since = tag.getLong("since");
        d.off = tag.getBoolean("off");
        d.closed = tag.getBoolean("closed");
        for (Tag raw : tag.getList("cast", Tag.TAG_COMPOUND)) if (raw instanceof CompoundTag c && c.hasUUID("id")) d.cast.put(c.getUUID("id"), c.getString("name"));
        for (Tag raw : tag.getList("without", Tag.TAG_COMPOUND)) if (raw instanceof CompoundTag c && c.hasUUID("id")) d.without.add(c.getUUID("id"));
        for (Tag raw : tag.getList("owed", Tag.TAG_COMPOUND)) if (raw instanceof CompoundTag c && c.hasUUID("id")) d.owed.put(c.getUUID("id"), c.getInt("mastery"));
        for (Tag raw : tag.getList("worn", Tag.TAG_COMPOUND)) if (raw instanceof CompoundTag c && c.hasUUID("id")) d.worn.put(c.getUUID("id"), c.getInt("left"));
        d.stop = tag.getInt("stop");
        d.fell = tag.contains("fell") ? tag.getLong("fell") : -1;
        d.toldOn = tag.contains("told_on") ? tag.getLong("told_on") : -1;
        if (tag.contains("crash")) d.crash = new CrashGeometry.Place(net.minecraft.core.BlockPos.of(tag.getLong("crash")), tag.getFloat("crash_yaw"));
        for (Tag raw : tag.getList("answers", Tag.TAG_COMPOUND)) if (raw instanceof CompoundTag c && c.hasUUID("id")) d.answers.put(c.getUUID("id"), c.getCompound("said"));
        for (Tag raw : tag.getList("flags", Tag.TAG_STRING)) d.flags.add(raw.getAsString());
        for (Tag raw : tag.getList("kept", Tag.TAG_COMPOUND)) if (raw instanceof CompoundTag c)
            d.kept.put(net.minecraft.core.BlockPos.of(c.getLong("at")), net.minecraft.nbt.NbtUtils.readBlockState(access.lookupOrThrow(net.minecraft.core.registries.Registries.BLOCK), c.getCompound("is")));
        CompoundTag done = tag.getCompound("deeds");
        for (Deed deed : Deed.values()) for (Tag raw : done.getList(deed.name(), Tag.TAG_COMPOUND))
            if (raw instanceof CompoundTag c && c.hasUUID("id")) d.deeds.computeIfAbsent(deed, k -> new HashSet<>()).add(c.getUUID("id"));
        return d;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider access) {
        tag.putString("beat", beat.id());
        tag.putLong("since", since);
        tag.putBoolean("off", off);
        tag.putBoolean("closed", closed);
        ListTag people = new ListTag(), away = new ListTag(), pay = new ListTag(), happened = new ListTag();
        cast.forEach((id, name) -> { CompoundTag c = one(id); c.putString("name", name); people.add(c); });
        without.forEach(id -> away.add(one(id)));
        owed.forEach((id, mastery) -> { CompoundTag c = one(id); c.putInt("mastery", mastery); pay.add(c); });
        flags.forEach(f -> happened.add(StringTag.valueOf(f)));
        ListTag tired = new ListTag();
        worn.forEach((id, left) -> { CompoundTag c = one(id); c.putInt("left", left); tired.add(c); });
        tag.put("worn", tired);
        tag.put("cast", people);
        tag.put("without", away);
        tag.put("owed", pay);
        tag.put("flags", happened);
        tag.putInt("stop", stop);
        tag.putLong("fell", fell);
        tag.putLong("told_on", toldOn);
        if (crash != null) { tag.putLong("crash", crash.crater().asLong()); tag.putFloat("crash_yaw", crash.yaw()); }
        ListTag said = new ListTag();
        answers.forEach((id, what) -> { CompoundTag c = one(id); c.put("said", what.copy()); said.add(c); });
        tag.put("answers", said);
        ListTag changed = new ListTag();
        kept.forEach((at, is) -> { CompoundTag c = new CompoundTag(); c.putLong("at", at.asLong()); c.put("is", net.minecraft.nbt.NbtUtils.writeBlockState(is)); changed.add(c); });
        tag.put("kept", changed);
        CompoundTag done = new CompoundTag();
        deeds.forEach((deed, who) -> { ListTag ids = new ListTag(); who.forEach(id -> ids.add(one(id))); done.put(deed.name(), ids); });
        tag.put("deeds", done);
        return tag;
    }
    private static CompoundTag one(UUID id) { CompoundTag c = new CompoundTag(); c.putUUID("id", id); return c; }
}
