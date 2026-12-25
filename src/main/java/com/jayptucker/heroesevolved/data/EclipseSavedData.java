package com.jayptucker.heroesevolved.data;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** What is saved of one sun's Eclipses ({@link EclipseSky}). */
public final class EclipseSavedData extends SavedData {
    private static final long NONE = -1L;
    /** Every world saved until December 25, 2026 had an Eclipse each tenth day. */
    private static final int BEFORE_IT_WAS_SAVED = 10;

    private long eclipseId;
    private EclipseTimeline timeline = EclipseTimeline.NONE;
    /** Day an Eclipse last began, so a day never hosts two and a skipped one is not replayed. */
    private long lastEclipseDay = NONE;
    /** Last phase announced, so a restart mid-Eclipse does not repeat broadcasts or rolls. */
    private EclipseTimeline.Phase announced = EclipseTimeline.Phase.NONE;
    /** The world's first Eclipse day, once the story has set it ({@link EclipseCalendar#anchorDay()}). */
    private long anchorDay = EclipseCalendar.UNANCHORED;
    /** The days between Eclipses that this calendar has been counted by, or 0 before the first tick. */
    private int intervalDays;
    /** Eclipses of the calendar's since the last ring one, or {@link #NONE} while there has been neither ({@link #nextIsRing}). */
    private long sinceRing = NONE;

    /** The old world's. */
    public static EclipseSavedData get(ServerLevel level) {
        return get(level.getServer(), EclipseSky.OLD);
    }

    public static EclipseSavedData get(net.minecraft.server.MinecraftServer server, EclipseSky sky) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new Factory<>(EclipseSavedData::new, EclipseSavedData::load),
                sky.data
        );
    }

    public static EclipseSavedData load(
            CompoundTag tag,
            HolderLookup.Provider registries
    ) {
        EclipseSavedData data = new EclipseSavedData();
        data.eclipseId = tag.getLong("eclipse_id");
        // Worlds saved before the phased Eclipse only stored an end time; they simply resume
        // on the day-based calendar.
        if (tag.contains("start_game_time")) {
            data.timeline = new EclipseTimeline(
                    tag.getLong("start_game_time"),
                    tag.getInt("approach_ticks"),
                    tag.getInt("totality_ticks"),
                    tag.getInt("departure_ticks"),
                    tag.getBoolean("ring")
            );
        }
        data.lastEclipseDay = tag.contains("last_eclipse_day") ? tag.getLong("last_eclipse_day") : NONE;
        data.announced = EclipseTimeline.Phase.values()[Math.floorMod(
                tag.getInt("announced_phase"), EclipseTimeline.Phase.values().length)];
        data.anchorDay = tag.contains("anchor_day") ? tag.getLong("anchor_day") : EclipseCalendar.UNANCHORED;
        data.intervalDays = tag.contains("interval_days") ? tag.getInt("interval_days") : BEFORE_IT_WAS_SAVED;
        data.sinceRing = tag.contains("since_ring") ? tag.getLong("since_ring") : NONE;
        return data;
    }

    @Override
    public CompoundTag save(
            CompoundTag tag,
            HolderLookup.Provider registries
    ) {
        tag.putLong("eclipse_id", eclipseId);
        if (timeline.scheduled()) {
            tag.putLong("start_game_time", timeline.startGameTime());
            tag.putInt("approach_ticks", timeline.approachTicks());
            tag.putInt("totality_ticks", timeline.totalityTicks());
            tag.putInt("departure_ticks", timeline.departureTicks());
            tag.putBoolean("ring", timeline.ring());
        }
        tag.putLong("last_eclipse_day", lastEclipseDay);
        tag.putInt("announced_phase", announced.ordinal());
        tag.putLong("anchor_day", anchorDay);
        tag.putInt("interval_days", intervalDays);
        tag.putLong("since_ring", sinceRing);
        return tag;
    }

    public long anchorDay() {
        return anchorDay;
    }

    public int intervalDays() {
        return intervalDays;
    }

    public void countBy(int days) {
        if (intervalDays != days) {
            intervalDays = days;
            setDirty();
        }
    }

    /**
     * Whether the calendar's next Eclipse is a ring one, when one in {@code every} is (0: never). A world's first Eclipse never is,
     * and its first ring comes in half the time: with five, it is the third Eclipse, and then every fifth.
     */
    public boolean nextIsRing(int every) {
        return every > 0 && !neverEclipsed() && since(every) >= every - 1;
    }

    private long since(int every) { return sinceRing == NONE ? every / 2 : sinceRing; }

    /** The calendar's next Eclipse is a ring one, or isn't, whatever the count had come to. */
    public void ringNext(boolean ring, int every) {
        sinceRing = ring ? Math.max(0, every - 1) : 0;
        setDirty();
    }

    /** One of the calendar's own reached its middle: a ring, or not. */
    public void counted(boolean ring, int every) {
        sinceRing = ring ? 0 : since(every) + 1;
        setDirty();
    }

    /** True until any Eclipse has begun here, by the calendar or by hand. */
    public boolean neverEclipsed() {
        return eclipseId == 0;
    }

    /** The first Eclipse counts as been, with none played (the admin menu's "Go to here", to a later point of the story). */
    public void passOver() {
        if (eclipseId != 0) return;
        eclipseId = 1;
        setDirty();
    }

    /** Sets the world's first Eclipse day ({@link EclipseCalendar#UNANCHORED} puts the old calendar back). */
    public void anchor(long day) {
        if (anchorDay != day) {
            anchorDay = day;
            setDirty();
        }
    }

    public boolean isActive() {
        return timeline.scheduled();
    }

    public long eclipseId() {
        return eclipseId;
    }

    public EclipseTimeline timeline() {
        return timeline;
    }

    public long lastEclipseDay() {
        return lastEclipseDay;
    }

    public EclipseTimeline.Phase announced() {
        return announced;
    }

    public void announce(EclipseTimeline.Phase phase) {
        if (announced != phase) {
            announced = phase;
            setDirty();
        }
    }

    public void begin(EclipseTimeline timeline, long day) {
        eclipseId++;
        this.timeline = timeline;
        lastEclipseDay = day;
        announced = EclipseTimeline.Phase.NONE;
        setDirty();
    }

    /** Moves the running Eclipse to a new timeline, keeping its id so nobody rolls twice. */
    public void retime(EclipseTimeline timeline) {
        this.timeline = timeline;
        setDirty();
    }

    /** Time was wound back before the last Eclipse day; let the calendar fire again. */
    public void rewindCalendar(long day) {
        if (lastEclipseDay > day) {
            lastEclipseDay = NONE;
            setDirty();
        }
    }

    public void end() {
        if (!isActive()) {
            return;
        }

        timeline = EclipseTimeline.NONE;
        announced = EclipseTimeline.Phase.NONE;
        setDirty();
    }
}
