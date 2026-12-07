package com.jayptucker.heroesevolved.data;

/**
 * The Eclipse calendar. An Eclipse falls on every {@code intervalDays}-th day, at noon, and a
 * solar eclipse can only happen at a new moon, so the lunar cycle is stretched to the same length:
 * the moon is new on Eclipse day and full halfway between.
 *
 * <p>The calendar counts from an anchor, the world's first Eclipse day. Until the story sets it, that
 * is the last day of the first cycle ({@code intervalDays - 1}, day 10 to the player). When the first
 * player climbs out of the stasis bunker it moves to the next day, so their first night outside is a
 * starfall night and the first Eclipse comes at the noon after it ({@code EclipseService.storyEnded}).
 *
 * <p>The interval is a server config value and the anchor is saved with the Eclipse; the client
 * receives both with the Eclipse state, so both sides render the same moon.
 */
public final class EclipseCalendar {
    public static final int DEFAULT_INTERVAL_DAYS = 10;
    public static final long TICKS_PER_DAY = 24_000L;
    /** Mid-totality lands at noon, when the sun is highest. */
    public static final long PEAK_TIME_OF_DAY = 6_000L;
    /** Vanilla moon phase indices run 0 (full) to 4 (new) and back. */
    public static final int NEW_MOON = 4;
    /** No anchor set yet: the first Eclipse is the last day of the first cycle, as it always was. */
    public static final long UNANCHORED = -1L;

    private static volatile int intervalDays = DEFAULT_INTERVAL_DAYS;
    private static volatile long anchorDay = UNANCHORED;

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
        return anchorDay;
    }

    public static void setAnchorDay(long day) {
        anchorDay = day < 0 ? UNANCHORED : day;
    }

    /** The world's first Eclipse day: the anchor, or the last day of the first cycle when none is set. */
    public static long firstEclipseDay() {
        long anchor = anchorDay;
        return anchor < 0 ? intervalDays - 1 : anchor;
    }

    public static long day(long dayTime) {
        return Math.floorDiv(dayTime, TICKS_PER_DAY);
    }

    public static long timeOfDay(long dayTime) {
        return Math.floorMod(dayTime, TICKS_PER_DAY);
    }

    /** The first Eclipse day and every Nth day after it: 9, 19, 29... for ten days and no anchor. */
    public static boolean isEclipseDay(long day) {
        long first = firstEclipseDay();
        return day >= first && Math.floorMod(day - first, intervalDays) == 0;
    }

    /** The first Eclipse day on or after {@code day}. */
    public static long nextEclipseDay(long day) {
        long first = firstEclipseDay();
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
        int days = intervalDays;
        long sinceEclipse = Math.floorMod(day(dayTime) - firstEclipseDay(), days);
        return (NEW_MOON + Math.round(sinceEclipse * 8.0F / days)) % 8;
    }
}
