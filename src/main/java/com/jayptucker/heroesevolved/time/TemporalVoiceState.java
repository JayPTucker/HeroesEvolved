package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.expansion.AdvancedTechniques;
import net.minecraft.server.MinecraftServer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Immutable server-tick snapshot. Voice callbacks never inspect entities or the mutable time-field maps. */
public final class TemporalVoiceState {
    /**
     * {@code slowed}: caught in slowed time only (Between Seconds or a speedster's Perception; not stopped or suspended),
     * at {@code rate}, the share of each tick that passes for them ({@link PlayerTimeSlow#rate}).
     */
    public record Listener(boolean affected, boolean perceives, boolean slowed, double rate) {}
    private static volatile Map<UUID, Listener> players = Map.of();

    private TemporalVoiceState() {}

    public static void publish(MinecraftServer server) {
        Map<UUID, Listener> next = new HashMap<>();
        for (var player : server.getPlayerList().getPlayers()) {
            // Perception slows those it catches as Between Seconds does (PlayerTimeSlow takes its interval), so their
            // voices drag too. It was counted with the stops until December 2026, so a speedster's slowmo cut voices
            // after their three-second dying fall while everything else in it ran on slowed (Discord).
            boolean held = TimeStopService.reaches(player) || SpaceTimeService.isSuspended(player);
            boolean perceives = player.isAlive() && !player.isSpectator() && TimeVeil.movesInTime(player);
            double rate = PlayerTimeSlow.rate(player);
            next.put(player.getUUID(), new Listener(held || TimeSlowService.reaches(player) || AdvancedTechniques.perceptionReaches(player)
                    || com.jayptucker.heroesevolved.redshift.SlowLight.playerInterval(player) > 1,
                    perceives, !held && !perceives && rate > 0 && rate < 1, rate));
        }
        players = Map.copyOf(next);
    }

    /**
     * Everyone caught in the changed time is silent, except voices between two temporal perceivers and between two
     * players caught in the same slowed time (they share its pace). A slowed speaker is not silent to those outside it
     * either: {@link #dragged} says who hears them dragged out instead of their ordinary voice.
     */
    public static boolean blocks(UUID speaker, UUID listener) {
        Listener from = players.get(speaker), to = players.get(listener);
        if (from != null && from.slowed && to != null && to.slowed) return false;
        return (from != null && from.affected || to != null && to.affected)
                // Radio receivers and server audio channels can have a non-player sender. Frozen microphones are
                // cancelled before radio input; a temporal listener can still hear the remaining radio output.
                && !((from == null || from.perceives) && to != null && to.perceives);
    }

    /**
     * Whether a sound {@code source} makes (their footsteps, a block they place or break) is lost on {@code listener}:
     * the source moves in time and the listener is caught in the changed time, so, like a voice, it never reaches them.
     * Narrower than {@link #blocks}: two players both caught still hear each other's world.
     */
    public static boolean unheard(UUID source, UUID listener) {
        Listener from = players.get(source), to = players.get(listener);
        return from != null && from.perceives && to != null && to.affected && !to.perceives;
    }

    /**
     * Whether {@code listener} hears {@code speaker}, caught in slowed time, dragged out (slow and low,
     * {@link TemporalVoice.Drag}) in place of their blocked ordinary voice: anyone outside that slowed time who isn't
     * themselves stopped. Two players slowed together hear each other plainly ({@link #blocks} is false for them).
     */
    public static boolean dragged(UUID speaker, UUID listener) {
        Listener from = players.get(speaker), to = players.get(listener);
        return from != null && from.slowed && (to == null || !to.slowed && (!to.affected || to.perceives));
    }

    /** Whether {@code speaker} is caught in slowed time now (their voice is dragged for those outside it). */
    public static boolean slowed(UUID speaker) {
        Listener from = players.get(speaker);
        return from != null && from.slowed;
    }

    /** How fast {@code speaker}'s dragged voice plays: their own rate, no slower than {@link TemporalVoice.Drag#FLOOR}. */
    public static double dragSpeed(UUID speaker) {
        Listener from = players.get(speaker);
        return from == null || !from.slowed ? 1 : Math.max(TemporalVoice.Drag.FLOOR, from.rate);
    }

    /**
     * Cancel before Simple Radio or another microphone plugin can retransmit a frozen speaker. A slowed speaker isn't
     * frozen: they still speak, to those slowed with them plainly and to everyone else dragged out.
     */
    public static boolean frozen(UUID speaker) {
        Listener from = players.get(speaker);
        return from != null && from.affected && !from.perceives && !from.slowed;
    }

    public static void clear() { players = Map.of(); }
}
