package com.jayptucker.heroesevolved.data;

/**
 * The Eclipse calendar. An Eclipse falls on every {@code intervalDays}-th day, at noon, and a
 * solar eclipse can only happen at a new moon, so the lunar cycle is stretched to the same length:
 * the moon is new on Eclipse day and full halfway between.
 *
 * <p>The calendar counts from an anchor, the world's first Eclipse day. Until the story sets it, that
 * is the last day of the first cycle ({@code intervalDays - 1}, day 20 to the player). When the first
 * player climbs out of the stasis bunker it moves to the next day, so they spend one night outside and the
 * first Eclipse comes at the noon after it ({@code EclipseService.storyEnded}).
 *
 * <p>The interval is a server config value and the anchor is saved with the Eclipse (with the interval it was counted by:
 * a world whose interval changes keeps the Eclipse it was waiting for, {@code EclipseService.keepNext}); the client
 * receives both with the Eclipse state, so both sides render the same moon.
 *
 * <p>The new world's sun ({@link EclipseSky#NEW}) has an anchor of its own, set by the first landfall; what names no sky
 * asks about the old world's.
 */
public final class EclipseCalendar {
    public static final int DEFAULT_INTERVAL_DAYS = 20;
    public static final long TICKS_PER_DAY = 24_000L;
    /** Mid-totality lands at noon, when the sun is highest. */
    public static final long PEAK_TIME_OF_DAY = 6_000L;
    /** Vanilla moon phase indices run 0 (full) to 4 (new) and back. */
    public static final int NEW_MOON = 4;
    /** No anchor set yet: the first Eclipse is the last day of the first cycle, as it always was. */
    public static final long UNANCHORED = -1L;

    private static volatile int intervalDays = DEFAULT_INTERVAL_DAYS;
    private static final java.util.concurrent.atomic.AtomicLongArray ANCHORS = new java.util.concurrent.atomic.AtomicLongArray(new long[] {UNANCHORED, UNANCHORED});

    private EclipseCalendar() {
    }

    public static int intervalDays() {
        return intervalDays;
    }

    public static void setIntervalDays(int days) {
        intervalDays = Math.max(1, days);
    }

    /** The anchor the story set, or {@link #UNANCHORED}. */
    public static long anchorDay() {
        return ANCHORS.get(EclipseSky.OLD.ordinal());
    }

    public static void setAnchorDay(long day) {
        setAnchorDay(EclipseSky.OLD, day);
    }

    public static void setAnchorDay(EclipseSky sky, long day) {
        ANCHORS.set(sky.ordinal(), day < 0 ? UNANCHORED : day);
    }

    /** The world's first Eclipse day: the anchor, or the last day of the first cycle when none is set. */
    public static long firstEclipseDay() {
        return firstEclipseDay(EclipseSky.OLD);
    }

    public static long firstEclipseDay(EclipseSky sky) {
        long anchor = ANCHORS.get(sky.ordinal());
        return anchor < 0 ? intervalDays - 1 : anchor;
    }

    public static long day(long dayTime) {
        return Math.floorDiv(dayTime, TICKS_PER_DAY);
    }

    public static long timeOfDay(long dayTime) {
        return Math.floorMod(dayTime, TICKS_PER_DAY);
    }

    /** The first Eclipse day and every Nth day after it: 19, 39, 59... for twenty days and no anchor. */
    public static boolean isEclipseDay(long day) {
        return isEclipseDay(EclipseSky.OLD, day);
    }

    public static boolean isEclipseDay(EclipseSky sky, long day) {
        long first = firstEclipseDay(sky);
        return day >= first && Math.floorMod(day - first, intervalDays) == 0;
    }

    /** The first Eclipse day on or after {@code day}. */
    public static long nextEclipseDay(long day) {
        return nextEclipseDay(EclipseSky.OLD, day);
    }

    public static long nextEclipseDay(EclipseSky sky, long day) {
        long first = firstEclipseDay(sky);
        if (day <= first) return first;
        long cycleDay = Math.floorMod(day - first, intervalDays);
        return cycleDay == 0 ? day : day + (intervalDays - cycleDay);
    }

    /** Time of day that first contact must begin for mid-totality to land at noon. */
    public static long firstContactTimeOfDay(int approachTicks, int totalityTicks) {
        return Math.max(0, PEAK_TIME_OF_DAY - approachTicks - totalityTicks / 2);
    }

    /** New moon on Eclipse day, waxing to full halfway through the cycle, then waning. */
    public static int moonPhase(long dayTime) {
        return moonPhase(EclipseSky.OLD, dayTime);
    }

    public static int moonPhase(EclipseSky sky, long dayTime) {
        int days = intervalDays;
        long sinceEclipse = Math.floorMod(day(dayTime) - firstEclipseDay(sky), days);
        return (NEW_MOON + Math.round(sinceEclipse * 8.0F / days)) % 8;
    }
}
