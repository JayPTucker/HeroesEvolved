package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.network.TimeHeldPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Whether changed time holds a player: stopped (their input refused, {@link TimeStopService#isStopped}), slowed (their
 * stride and hands slowed by {@link PlayerTimeSlow}), or free. Their client is told only when it changes, and shows a
 * small note while it lasts (TimeHeldClient). The quiet chat hint alone was easy to miss, and a frozen player didn't know
 * why they couldn't move (Trello).
 */
public final class TimeHeld {
    public static final int FREE = 0, SLOWED = 1, STOPPED = 2;
    /**
     * Standing outside time by your own hand (Stopped Clock): held as stopped time holds a body, but no note (nobody is
     * messing with your time; you chose it).
     */
    public static final int OUTSIDE = 3;
    /**
     * Added to {@link #SLOWED} or {@link #STOPPED} for a time user who could join the time that holds them with their own
     * slow or stop ({@link TemporalSharing#mayJoin}): their note says so.
     */
    public static final int JOIN = 4;
    /** What each player was last told, by id; free players are left out. */
    private static final Map<UUID, Integer> TOLD = new HashMap<>();

    private TimeHeld() {}

    /** Called every server tick with the numbers {@link PlayerTimeSlow} slows the player by. */
    static void update(ServerPlayer player, int slowInterval, double drag) {
        int state = held(player, slowInterval, drag), was = TOLD.getOrDefault(player.getUUID(), FREE);
        if (state == was) return;
        if (state == FREE) TOLD.remove(player.getUUID());
        else TOLD.put(player.getUUID(), state);
        if (player.connection != null) PacketDistributor.sendToPlayer(player, new TimeHeldPayload(state));
        // Walking into stopped time (or out of it) changes whom they see as they are: at once, not at the next refresh,
        // so a frozen player sees the traveller held where they were the moment time took them.
        if (((state & ~JOIN) == STOPPED || (was & ~JOIN) == STOPPED) && player.connection != null) TimeVeil.refresh(player);
    }

    /** Stopped, slowed (and not a runner wading through it, who moves in time), or free. */
    static int held(ServerPlayer player, int slowInterval, double drag) {
        if (!player.isAlive() || player.isSpectator()) return FREE;
        if (StoppedClock.outside(player)) return OUTSIDE;
        int state = TimeStopService.isStopped(player) ? STOPPED : slowInterval > 1 && drag >= 1 ? SLOWED : FREE;
        return state != FREE && TemporalSharing.mayJoin(player) ? state | JOIN : state;
    }

    /** What {@code player}'s client was last told (for tests and the admin view), with {@link #JOIN} added if it applies. */
    public static int state(ServerPlayer player) { return TOLD.getOrDefault(player.getUUID(), FREE); }

    /** A player who leaves starts free when they come back; their client starts free too. */
    public static void forget(ServerPlayer player) { TOLD.remove(player.getUUID()); }

    public static void clear() { TOLD.clear(); }
}
