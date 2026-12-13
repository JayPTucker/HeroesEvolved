package com.jayptucker.heroesevolved.ability.service;

import com.jayptucker.heroesevolved.cryo.CryoService;
import com.jayptucker.heroesevolved.events.EclipseService;
import com.jayptucker.heroesevolved.intro.PowerIntroService;
import com.jayptucker.heroesevolved.time.TimeStopService;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import net.minecraft.server.level.ServerPlayer;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** One authoritative gate shared by packets, sustained powers and rewind transactions. */
public final class PowerRules {
    private static final Set<UUID> REWINDING = new HashSet<>();
    private PowerRules() {}
    public static boolean immobilized(ServerPlayer player) {
        return com.jayptucker.heroesevolved.expansion.ExpansionSkills.preserved(player) || CryoService.isFrozen(player) || TimeStopService.isStopped(player) || REWINDING.contains(player.getUUID())
                || com.jayptucker.heroesevolved.story.bunker.CryoChamberService.isInside(player);
    }
    public static boolean canAct(ServerPlayer player) {
        return !com.jayptucker.heroesevolved.expansion.ExpansionSkills.preserved(player)
                && canActWithoutPreservation(player);
    }
    /** Only the cocoon's explicit release may ignore its own preservation lock. */
    public static boolean canActWithoutPreservation(ServerPlayer player) {
        return !TimeStopService.isStopped(player) && canActHeldInTime(player);
    }
    /**
     * Everything {@link #canActWithoutPreservation} asks but stopped time. A time user frozen in someone else's Still
     * World may still press their own slow or stop to move in it ({@link com.jayptucker.heroesevolved.time.TemporalSharing#press}),
     * and an empath's borrowed field lasts while another's stops them, as its owner's does. A viber walking unseen in a
     * vision is out of their body (in adventure mode, not spectator, since Trello #278): no strike, dodge, combo, Super or
     * held power reaches the place they are shown ({@link com.jayptucker.heroesevolved.vibe.VibeVisions#ghost}).
     */
    public static boolean canActHeldInTime(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && !com.jayptucker.heroesevolved.vibe.VibeVisions.ghost(player)
                && !CryoService.isFrozen(player)
                && !REWINDING.contains(player.getUUID())
                && !com.jayptucker.heroesevolved.story.bunker.CryoChamberService.isInside(player)
                && !EclipseService.arePowersSuppressed(player) && !PowerIntroService.isActive(player)
                && !TimeIntroService.blocksPowers(player)
                && !com.jayptucker.heroesevolved.endgame.EndBattle.interference(player)
                && !com.jayptucker.heroesevolved.company.SuppressorField.suppresses(player)
                && !com.jayptucker.heroesevolved.dampener.Dampening.dampened(player)
                && !com.jayptucker.heroesevolved.story.sylar.CollectionArena.stolen(player)
                && !com.jayptucker.heroesevolved.story.sylar.SylarDrain.held(player)
                && !com.jayptucker.heroesevolved.regeneration.BodyService.isDowned(player)
                && !com.jayptucker.heroesevolved.energy.OverexertionService.collapsed(player)
                // Outside time (Stopped Clock) you can't act; its own key lets time catch up (AbilityUseService).
                && !com.jayptucker.heroesevolved.time.StoppedClock.outside(player);
    }
    public static void rewinding(ServerPlayer player, boolean active) {
        if (active) REWINDING.add(player.getUUID()); else REWINDING.remove(player.getUUID());
    }
    public static void clear() { REWINDING.clear(); }
}
