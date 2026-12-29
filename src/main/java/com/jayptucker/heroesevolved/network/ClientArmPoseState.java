package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.client.hole.UndoneFilm;
import com.jayptucker.heroesevolved.motion.Gestures;
import net.minecraft.Util;

import java.util.HashMap;
import java.util.Map;
import java.util.function.LongSupplier;

/**
 * Arm poses per entity on the client, timed in real time so nothing can
 * outlive a world change.
 */
public final class ClientArmPoseState {
    private static final Map<Integer, Entry> POSES = new HashMap<>();
    /** The players' clock, in milliseconds. A preview swaps it to step a gesture through exact ages. */
    private static LongSupplier clock = Util::getMillis;

    private ClientArmPoseState() {
    }

    /** Whose gesture is somebody else's, done with the other hand (a mimic's second punch). */
    private static final java.util.Set<Integer> MIRRORED = new java.util.HashSet<>();
    public static boolean mirrored(int entityId) { return standIn != entityId && MIRRORED.contains(entityId) && get(entityId) != null; }
    public static void set(int entityId, ArmPose pose, int durationTicks, boolean mirrored) {
        if (mirrored && durationTicks > 0) MIRRORED.add(entityId); else if (durationTicks >= 0) MIRRORED.remove(entityId);
        show(entityId, pose, durationTicks);
    }
    public static void set(int entityId, ArmPose pose, int durationTicks) { set(entityId, pose, durationTicks, false); }
    private static void show(int entityId, ArmPose pose, int durationTicks) {
        if (durationTicks < 0) {
            POSES.computeIfPresent(entityId, (id, entry) -> entry.pose == pose ? null : entry);
            return;
        }
        if (durationTicks == 0) {
            POSES.remove(entityId);
            return;
        }
        long now = time(entityId);
        Entry previous = POSES.get(entityId);
        boolean continuous = Gestures.held(pose);
        long began = continuous && previous != null && previous.pose == pose && previous.endMillis > now
                ? previous.startMillis : now;
        POSES.put(entityId, new Entry(pose, began, now + durationTicks * 50L));
    }

    /**
     * Holds {@code pose} on {@code entityId} at {@code ageTicks} into it, as if it had begun that long ago: a statue
     * frozen at the height of a gesture ({@code village/HeroStatue}). Call it each frame the body is drawn.
     */
    public static void still(int entityId, ArmPose pose, float ageTicks) {
        long now = time(entityId);
        POSES.put(entityId, new Entry(pose, now - (long) (ageTicks * 50), now + 1000));
    }

    /** Whose body is being drawn doing something they aren't, and what: an outline of whoever a mimic remembers. */
    private static int standIn = Integer.MIN_VALUE;
    private static Entry stands;

    /** Runs {@code draw} with {@code entityId} {@code ageTicks} into {@code pose} (or in none), and nothing remembers that it was. */
    public static void as(int entityId, ArmPose pose, float ageTicks, Runnable draw) {
        long now = time(entityId);
        standIn = entityId; stands = pose == null ? null : new Entry(pose, now - (long) (ageTicks * 50), now + 1000);
        try { draw.run(); } finally { standIn = Integer.MIN_VALUE; stands = null; }
    }
    public static boolean standsIn(int entityId) { return standIn == entityId; }

    /** What {@code entityId} is doing: what a film that has them in hand says, before anything the server showed. */
    private static Entry entry(int entityId) {
        if (standIn == entityId) return stands;
        UndoneFilm.Cue cue = UndoneFilm.cue(entityId);
        if (cue == null) return POSES.get(entityId);
        if (cue.pose() == null) return null;
        long now = time(entityId);
        return new Entry(cue.pose(), now - (long) (cue.age() * 50), now + 1000);
    }

    /** The entity's current pose, or null if it has none. */
    public static ArmPose get(int entityId) {
        Entry entry = entry(entityId);
        if (entry == null) {
            return null;
        }
        if (time(entityId) >= entry.endMillis) {
            POSES.remove(entityId);
            return null;
        }
        return entry.pose;
    }

    public static void clear() {
        POSES.clear();
        MIRRORED.clear();
    }

    /** For preview drivers: their own clock, or null for real time again. */
    public static void clock(LongSupplier milliseconds) {
        clock = milliseconds == null ? Util::getMillis : milliseconds;
    }

    /** Whose gesture is being looked at a little ahead of time, and by how many ticks: a Shade's shadow moves before they do. */
    private static int ahead = Integer.MIN_VALUE;
    private static float by;

    /** Runs {@code draw} with {@code entityId}'s gesture {@code ticks} further on. */
    public static void ahead(int entityId, float ticks, Runnable draw) {
        ahead = entityId; by = ticks;
        try { draw.run(); } finally { ahead = Integer.MIN_VALUE; }
    }

    /** Gesture phase survives hold refreshes, so hands do not snap back every server heartbeat. */
    public static float ageTicks(int entityId) {
        if (standIn == entityId) return stands == null ? 0 : Math.max(0, (time(entityId) - stands.startMillis) / 50F);
        UndoneFilm.Cue cue = UndoneFilm.cue(entityId);
        if (cue != null) return cue.age();
        Entry entry = POSES.get(entityId);
        if (entry == null) return 0;
        // Thrown by the blade's burst, the body goes by the film's own clock, as the arc it is carried along does.
        float thrown = entry.pose == ArmPose.END_THROWN ? com.jayptucker.heroesevolved.client.hole.LastCutClient.thrown(entityId) : -1;
        return thrown >= 0 ? thrown : Math.max(0, (time(entityId) - entry.startMillis) / 50F + (ahead == entityId ? by : 0));
    }

    /** How many ticks the gesture has left, or 0 for none. */
    public static float remainingTicks(int entityId) {
        Entry entry = entry(entityId);
        return entry == null ? 0 : Math.max(0, (entry.endMillis - time(entityId)) / 50F);
    }

    /** Which gesture this is, unlike every other one shown before or since, or 0 for none. */
    public static long key(int entityId) {
        if (standIn == entityId) return stands == null ? 0 : stands.pose.ordinal() + 1;
        // (In a film, whose clock slows and runs backwards, when it began moves about: it is which of the things they do that counts.)
        UndoneFilm.Cue cue = UndoneFilm.cue(entityId);
        if (cue != null) return cue.pose() == null ? 0 : -(cue.part() * 1024L + cue.pose().ordinal() + 1);
        Entry entry = get(entityId) == null ? null : POSES.get(entityId);
        return entry == null ? 0 : entry.startMillis * 1024 + entry.pose.ordinal() + 1;
    }

    /** When the gesture began, on {@link #now}'s clock, or that clock's time if there is none. */
    public static long began(int entityId) {
        Entry entry = entry(entityId);
        return entry == null ? time(entityId) : entry.startMillis;
    }

    /** The clock an entity's gestures run on, in milliseconds: real time for players, the mob clock for mobs. */
    public static long now(int entityId) {
        return time(entityId);
    }

    private static long time(int entity) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.level != null && mc.level.getEntity(entity) instanceof net.minecraft.world.entity.Mob)
            return (long) (com.jayptucker.heroesevolved.client.ClientMobTime.clock(entity, mc.level.getGameTime()) * 50);
        // Everyone's gestures slow with the slow motion in Sylar's death's film (client/hole/LastCutClient).
        return clock.getAsLong() - (long) (com.jayptucker.heroesevolved.client.hole.LastCutClient.lag(mc.getTimer().getGameTimeDeltaPartialTick(false)) * 50);
    }

    private record Entry(ArmPose pose, long startMillis, long endMillis) {
    }
}
