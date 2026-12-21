package com.jayptucker.heroesevolved.flare;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * What a world remembers of the solar flare (flare/SolarFlare): whether it began, how far it has come by the world's
 * clock, how long it takes, how long since it hit (the land goes on getting worse, {@link FlareGeometry#swelter}),
 * which chat beats were said, and whether an older world was checked for an End won before the flare existed. One flare a world: once begun it is never begun again, only cleared by the console.
 */
public final class FlareData extends SavedData {
    private boolean begun, checkedOld, arrivedSaid;
    /** Ticks of the world's day that have passed with someone online since it began (sleep and /time add count; going back doesn't). */
    private long elapsed;
    /** Ticks from its start to its arrival, fixed when it began. */
    private long length;
    /** Ticks of the world's day that have passed with someone online since it hit, counted the same way. */
    private long after;
    /** The world's day time last tick, to measure what passed. */
    private long lastDay = -1;
    private int beats;

    public static FlareData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(FlareData::new, FlareData::load), "heroesevolved_flare");
    }

    public boolean begun() { return begun; }
    public long elapsed() { return elapsed; }
    public long length() { return length; }
    /** From 0 at its start to 1 at its arrival (held at 1 from then on); -1 before it began. */
    public float progress() { return !begun || length <= 0 ? -1 : (float) Math.min(1, elapsed / (double) length); }
    public long remaining() { return begun ? Math.max(0, length - elapsed) : -1; }
    public boolean arrived() { return begun && elapsed >= length; }
    /** The world's days since it hit, counted like its countdown (0 before it hit). */
    public double daysAfter() { return arrived() ? after / 24000.0 : 0; }
    /** How far the land under it has gone, 0 to 1 ({@link FlareGeometry#swelter}); 0 before it began. */
    public float swelter() { return begun ? FlareGeometry.swelter(progress(), daysAfter()) : 0; }
    boolean arrivedSaid() { return arrivedSaid; }
    boolean said(int beat) { return (beats & 1 << beat) != 0; }
    boolean checkedOld() { return checkedOld; }

    void begin(long length, long day) {
        begun = true; elapsed = 0; after = 0; this.length = Math.max(1, length); lastDay = day; beats = 0; arrivedSaid = false; checkedOld = true;
        setDirty();
    }
    /**
     * The world's clock moved to {@code day}: whatever passed (at least the tick itself) counts, but only while someone
     * is {@code online} (the user, December 18, 2026: "only count them when a player is on"). A night slept through
     * counts, being Minecraft time that passed; a dedicated server ticking with nobody on doesn't move it.
     */
    void advance(long day, boolean online) {
        long passed = lastDay < 0 ? 1 : Math.max(1, day - lastDay);
        lastDay = day;
        if (!begun || !online) return;
        if (elapsed >= length) {
            // Past the hit, the days after it are counted (the land goes on getting worse), up to a little past its worst.
            if (after < AFTER_MAX) { after = Math.min(AFTER_MAX, after + passed); if (after % 200 == 0) setDirty(); }
            return;
        }
        long over = elapsed + passed - length;
        elapsed = Math.min(length, elapsed + passed);
        if (over > 0) after = over;
        if (elapsed % 200 == 0 || elapsed >= length) setDirty();
    }
    void say(int beat) { beats |= 1 << beat; setDirty(); }
    void sayArrived() { arrivedSaid = true; setDirty(); }
    void checkOld() { checkedOld = true; setDirty(); }
    /** The days after the hit stop being counted a day past the land's worst (it is held there). */
    private static final long AFTER_MAX = (long) ((FlareGeometry.SWELTER_DAYS + 1) * 24000);

    /** The console: jump to {@code progress} of the way (0 to 1), saying none of the beats it passed over again. */
    void jump(float progress) {
        elapsed = Math.round(length * Math.clamp(progress, 0, 1));
        after = 0;
        for (int i = 0; i < FlareGeometry.BEATS.length; i++) if (progress >= FlareGeometry.BEATS[i]) beats |= 1 << i;
        arrivedSaid = progress >= 1 && arrivedSaid;
        setDirty();
    }
    /** The console: it hit {@code days} of the world's days ago (the land as it is by then), saying none of its beats again. */
    void jumpAfter(double days) {
        jump(1);
        arrivedSaid = true;
        after = Math.clamp(Math.round(days * 24000), 0, AFTER_MAX);
        setDirty();
    }
    /** The console's Clear: no flare (checked, so an old world doesn't start one again at once). */
    void clear() {
        begun = false; elapsed = 0; after = 0; length = 0; beats = 0; arrivedSaid = false; checkedOld = true;
        setDirty();
    }

    public static FlareData load(CompoundTag tag, HolderLookup.Provider registries) {
        FlareData d = new FlareData();
        d.begun = tag.getBoolean("begun");
        d.checkedOld = tag.getBoolean("checked_old");
        d.arrivedSaid = tag.getBoolean("arrived_said");
        d.elapsed = tag.getLong("elapsed");
        d.length = tag.getLong("length");
        d.after = tag.getLong("after");
        d.lastDay = tag.contains("last_day") ? tag.getLong("last_day") : -1;
        d.beats = tag.getInt("beats");
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("begun", begun);
        tag.putBoolean("checked_old", checkedOld);
        tag.putBoolean("arrived_said", arrivedSaid);
        tag.putLong("elapsed", elapsed);
        tag.putLong("length", length);
        tag.putLong("after", after);
        tag.putLong("last_day", lastDay);
        tag.putInt("beats", beats);
        return tag;
    }
}
