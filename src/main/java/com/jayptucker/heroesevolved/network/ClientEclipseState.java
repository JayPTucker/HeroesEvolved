package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.data.EclipseCalendar;
import com.jayptucker.heroesevolved.data.EclipseSky;
import com.jayptucker.heroesevolved.data.EclipseTimeline;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;

/** Client-only copy of the server's current Eclipse timelines, one for each sky; what is asked of it is answered for the level this client stands in. */
public final class ClientEclipseState {
    private static final EclipseTimeline[] TIMELINES = {EclipseTimeline.NONE, EclipseTimeline.NONE};

    private ClientEclipseState() {
    }

    /** The timeline of the sun over this client, or none where there is no sun. */
    public static EclipseTimeline timeline() {
        return timeline(Minecraft.getInstance().level);
    }

    private static EclipseTimeline timeline(@Nullable Level level) {
        EclipseSky sky = level == null ? null : EclipseSky.over(level);
        return sky == null ? EclipseTimeline.NONE : TIMELINES[sky.ordinal()];
    }

    public static void set(EclipseTimeline value, int intervalDays) {
        set(EclipseSky.OLD, value, intervalDays, EclipseCalendar.anchorDay());
    }

    /** The server's timeline and calendar: its interval and the world's first Eclipse day, so the moon's phases match. */
    public static void set(EclipseSky sky, EclipseTimeline value, int intervalDays, long anchorDay) {
        TIMELINES[sky.ordinal()] = value;
        EclipseCalendar.setIntervalDays(intervalDays);
        EclipseCalendar.setAnchorDay(sky, anchorDay);
    }

    public static void clear() {
        Arrays.fill(TIMELINES, EclipseTimeline.NONE);
    }

    /** Current client time in ticks, or a negative value when no Eclipse is over this client. */
    public static double now(float partialTick) {
        ClientLevel level = Minecraft.getInstance().level;
        if (!timeline(level).scheduled()) return -1;
        return level.getGameTime() + (double) partialTick;
    }

    /** Whether a ring of fire is up over this client now. */
    public static boolean ringUp() {
        double now = now(0);
        return now >= 0 && timeline().phaseAt(now) == EclipseTimeline.Phase.RING;
    }

    /** How far through totality the sun over this client is, 0 to 1 (0 before it, 1 after). */
    public static float through(float partialTick) {
        EclipseTimeline timeline = timeline();
        return timeline.scheduled() && timeline.totalityTicks() > 0
                ? (float) Math.clamp((now(partialTick) - timeline.totalityStart()) / timeline.totalityTicks(), 0, 1) : 0;
    }

    /** Strength of the Eclipse shadow over this level right now, 0 to 1. Only a sky with a sun in it has one. */
    public static float darkness(ClientLevel level, float partialTick) {
        EclipseTimeline timeline = timeline(level);
        return timeline.scheduled() ? timeline.darkness(level.getGameTime() + (double) partialTick) : 0;
    }

    /** True while the moon is in front of the sun, so the sky draws no second moon opposite it. */
    public static boolean hidesVanillaMoon() {
        double now = now(0);
        return now >= 0 && timeline().phaseAt(now) != EclipseTimeline.Phase.NONE;
    }

    public static float darkness(float partialTick) {
        ClientLevel level = Minecraft.getInstance().level;
        return level == null ? 0 : darkness(level, partialTick);
    }
}
