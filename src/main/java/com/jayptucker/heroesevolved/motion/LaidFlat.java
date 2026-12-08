package com.jayptucker.heroesevolved.motion;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.LaidFlatPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Bodies held flat on the server, shown flat to everyone watching.
 *
 * <p>Anything that knocks a player down forces {@code Pose.SLEEPING} on the server (the Last Day's wave, the Wither's
 * death blast, Sylar's duel, a Regeneration body, an awakening's recovery). Vanilla never sends a forced pose: every
 * other client works the pose out again each tick from what it can see, so the body stood back up for everyone but its
 * owner. This watches every player's forced pose and tells those tracking them when it starts and stops
 * ({@code client/LaidFlatClient} forces it there too). Callers keep setting the pose as they always have; nothing
 * else needs to know.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class LaidFlat {
    private static final Set<UUID> FLAT = new HashSet<>();

    private LaidFlat() {}

    /** Whether this player's body is held flat (a forced sleeping pose, not a bed). */
    public static boolean flat(ServerPlayer p) { return p.getForcedPose() == Pose.SLEEPING && !p.isSleeping() && p.isAlive(); }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer p) check(p);
    }

    /**
     * Tells those watching {@code p} if their body has gone flat or got up since last asked. Every real player is asked
     * on their own tick; a fake player (a preview's stand-in, a game test's) has no player tick, so whatever drives it
     * asks.
     */
    public static void check(ServerPlayer p) {
        boolean now = flat(p);
        if (now == FLAT.contains(p.getUUID())) return;
        if (now) FLAT.add(p.getUUID());
        else FLAT.remove(p.getUUID());
        PacketDistributor.sendToPlayersTrackingEntity(p, new LaidFlatPayload(p.getId(), now));
    }

    /** Someone comes into sight lying down. */
    @SubscribeEvent
    public static void tracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof ServerPlayer p && event.getEntity() instanceof ServerPlayer watcher && FLAT.contains(p.getUUID()))
            PacketDistributor.sendToPlayer(watcher, new LaidFlatPayload(p.getId(), true));
    }

    @SubscribeEvent
    public static void loggedOut(PlayerEvent.PlayerLoggedOutEvent event) { forget(event.getEntity()); }

    /**
     * A respawn or a change of dimension makes a new body: it is told again on its next tick if it is still flat. Those
     * who saw it lying are told it is up first: a respawned body keeps its entity id, and a client still holding that id
     * flat drew the new body lying down until its owner logged out and back in (December 2026).
     */
    @SubscribeEvent
    public static void respawned(PlayerEvent.PlayerRespawnEvent event) { forget(event.getEntity()); }

    @SubscribeEvent
    public static void changedDimension(PlayerEvent.PlayerChangedDimensionEvent event) { forget(event.getEntity()); }

    private static void forget(net.minecraft.world.entity.player.Player p) {
        if (FLAT.remove(p.getUUID()) && p instanceof ServerPlayer player && player.getServer() != null)
            PacketDistributor.sendToAllPlayers(new LaidFlatPayload(p.getId(), false));
    }

    /**
     * Gets a body up that nothing holds down any more: the server's forced pose is cleared and everyone watching is
     * told on the next tick ({@link #check}). For a waking that owns the body outright (the bunker's pod opening), where
     * a pose left over from before (the Last Day's knockout) would keep them lying on the floor.
     */
    public static void getUp(ServerPlayer p) {
        if (p.getForcedPose() == Pose.SLEEPING && !p.isSleeping()
                && !com.jayptucker.heroesevolved.regeneration.BodyService.isDowned(p)) p.setForcedPose(null);
        check(p);
    }
}
