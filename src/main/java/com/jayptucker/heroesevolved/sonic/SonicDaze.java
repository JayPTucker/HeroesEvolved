package com.jayptucker.heroesevolved.sonic;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.SonicDazePayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Ears that ring and sight that swims: how long and how hard a sonic's voice has hit a body, 0 to 1. Every sonic hit
 * ({@link SonicService#hit}) adds {@link #exposure(float)}, more for a harder hit, so a tapped Cry leaves a whine of a
 * couple of seconds and a full held scream (eight pulses or more) leaves a body reeling for ten. It holds for
 * {@link #HOLD} ticks after the last hit and then drains by {@link #DRAIN} a tick.
 *
 * <p>The server keeps the level only so it can send it: each hit sends the new level and the kick that raised it to the
 * body itself (if it is a player) and to everyone watching ({@link SonicDazePayload}), and every client runs the same
 * drain ({@link #decayed}) from the moment it heard, so nothing is sent while it fades. What it looks like is the client's:
 * a player hears the ringing and sees double from inside ({@code client/SonicDazeClient}); everyone sees a struck body
 * jolt, a dazed one reel, and a shivering halo of sound round its head ({@code SonicArt.drawLive}). Someone who comes
 * into sight of a dazed body while it reels is sent where it stands ({@link #tracking}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class SonicDaze {
    /** What one hit adds: a little for being hit at all, and more per point of damage. */
    public static final float PER_HIT = .04F, PER_DAMAGE = .025F;
    /** How long a daze holds after the last hit, in ticks, and how much it drains each tick after that. */
    public static final int HOLD = 10;
    public static final float DRAIN = .005F;

    private static final Map<UUID, Exposure> EXPOSED = new HashMap<>();

    private static final class Exposure {
        final LivingEntity body;
        float level;
        long at;

        Exposure(LivingEntity body) { this.body = body; }
    }

    private SonicDaze() {}

    /** How much a sonic hit of {@code damage} adds. */
    public static float exposure(float damage) { return PER_HIT + PER_DAMAGE * Math.max(0, damage); }

    /** A level {@code level} reached {@code ticks} ago, drained since: the one rule the server and every client run. */
    public static float decayed(float level, float ticks) {
        return Math.max(0, level - DRAIN * Math.max(0, ticks - HOLD));
    }

    /** How long a daze at {@code level} takes to clear, in ticks. */
    public static int lasts(float level) { return HOLD + (int) Math.ceil(Math.max(0, level) / DRAIN); }

    /** How dazed this body is now, 0 to 1. */
    public static float level(LivingEntity body) {
        Exposure e = EXPOSED.get(body.getUUID());
        return e == null ? 0 : decayed(e.level, body.level().getGameTime() - e.at);
    }

    /**
     * Rings {@code body}'s ears by {@code amount} more (capped at 1). Creative and spectating players, and anything that
     * can't be hurt, are left alone. Returns the new level.
     */
    public static float expose(LivingEntity body, float amount) {
        if (amount <= 0 || !body.isAlive() || body.isInvulnerable()) return level(body);
        if (body instanceof Player p && (p.isCreative() || p.isSpectator())) return 0;
        Exposure e = EXPOSED.computeIfAbsent(body.getUUID(), id -> new Exposure(body));
        long now = body.level().getGameTime();
        e.level = Math.min(1, decayed(e.level, now - e.at) + amount);
        e.at = now;
        send(body, e.level, amount);
        return e.level;
    }

    /**
     * Sets a body's daze to {@code level} outright, creative players included: the admin command that lets you see and hear
     * it without being shouted at. Returns false for a body that isn't alive.
     */
    public static boolean set(LivingEntity body, float level) {
        if (!body.isAlive()) return false;
        if (level <= 0) { clear(body); return true; }
        Exposure e = EXPOSED.computeIfAbsent(body.getUUID(), id -> new Exposure(body));
        float before = decayed(e.level, body.level().getGameTime() - e.at);
        e.level = Math.min(1, level);
        e.at = body.level().getGameTime();
        send(body, e.level, Math.max(0, e.level - before));
        return true;
    }

    /** Their own ears, for as long as this: what's left when an Encore is over. Nothing that would take their sight. */
    static void deafen(ServerPlayer p, int ticks) { set(p, Math.min(.6F, ticks * DRAIN + .05F)); }

    /** Clears a body's daze at once (an admin command). */
    public static boolean clear(LivingEntity body) {
        if (EXPOSED.remove(body.getUUID()) == null) return false;
        send(body, 0, 0);
        return true;
    }

    private static void send(LivingEntity body, float level, float kick) {
        SonicDazePayload payload = new SonicDazePayload(body.getId(), level, kick);
        if (body instanceof ServerPlayer player) PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, payload);
        else PacketDistributor.sendToPlayersTrackingEntity(body, payload);
    }

    /** A player who starts watching a body that is still reeling is told how dazed it is now (no jolt: the hit is past). */
    @SubscribeEvent
    public static void tracking(PlayerEvent.StartTracking event) {
        if (!(event.getEntity() instanceof ServerPlayer viewer) || !(event.getTarget() instanceof LivingEntity body)) return;
        Exposure e = EXPOSED.get(body.getUUID());
        if (e == null || e.body != body) return;
        float now = level(body);
        if (now > 0) PacketDistributor.sendToPlayer(viewer, new SonicDazePayload(body.getId(), now, 0));
    }

    /** Forgets bodies whose ears have stopped ringing, or that are gone. */
    public static void tick() {
        for (var entry : List.copyOf(EXPOSED.entrySet())) {
            Exposure e = entry.getValue();
            boolean gone = e.body.isRemoved() || !e.body.isAlive();
            if (gone || decayed(e.level, e.body.level().getGameTime() - e.at) <= 0) EXPOSED.remove(entry.getKey(), e);
        }
    }

    public static void clear() { EXPOSED.clear(); }
}
