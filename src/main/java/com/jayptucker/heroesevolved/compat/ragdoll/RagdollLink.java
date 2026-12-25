package com.jayptucker.heroesevolved.compat.ragdoll;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.server.level.ServerPlayer;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The one place that talks to Ragdoll Reactions (Leonardoinc22's mod on Sable Player Ragdoll, which knocks a player
 * into a physics ragdoll when the world throws them). It is optional: never on our classpath, never shipped, its licence
 * forbids redistribution, so it is reached by name and every call is guarded. If it changes, this logs once and does
 * nothing, which leaves our moves exactly as they are without it.
 * <p>
 * Why we ask: its "Impact" trigger samples each player's horizontal speed every tick and ragdolls anyone whose speed
 * jumps or drops by more than a few blocks a second within three ticks (a crash, a launch), once the client's own
 * report agrees. A fighting-style dodge is exactly that on purpose: standing to over a block a tick in one tick, then
 * stopped dead at the end or at a wall. So a dodge threw the player on the ground (Barry, December 2026). The mod
 * already lets riptide, elytra and creative flight be, and offers {@code ReactionSuppressions.suppress(player,
 * gameTime, ticks)} for the rest; we call it for each move of ours, which also clears its motion samples, so the dash
 * is never measured. Somebody the server puts a few blocks away in one tick (a scene, a command) looks the same to it, so
 * every such step is held too ({@code mixin/PutSomewhereMixin}).
 * <p>
 * {@link #ownMove} also remembers the hold here, so {@link #held} answers whether a player is in one of our moves
 * whether or not the mod is installed (the game tests ask it).
 */
public final class RagdollLink {
    private static final String SUPPRESSIONS = "dev.leo.ragdollreactions.physics.ReactionSuppressions";
    private static final Map<UUID, Long> HELD = new HashMap<>();
    private static boolean linked, absent, broken;
    private static MethodHandle suppress;

    /** How long reactions are held off somebody the server has just put somewhere: its samples go back three ticks, and their game answers later. */
    public static final int PUT = 20;

    private RagdollLink() {}

    /**
     * A move of ours is about to throw this player around for {@code ticks}: no ragdoll reaction may read it as a crash
     * until it has settled. A longer hold already running is kept.
     */
    public static void ownMove(ServerPlayer player, int ticks) {
        if (player == null || ticks <= 0) return;
        long now = player.serverLevel().getGameTime(), until = now + ticks;
        Long held = HELD.get(player.getUUID());
        if (held != null && held > now && held >= until) return;
        HELD.put(player.getUUID(), until);
        if (!link()) return;
        try {
            suppress.invokeExact(player, now, ticks);
        } catch (Throwable t) {
            fail("hold its reactions off a move", t);
        }
    }

    /** Whether a move of ours still holds ragdoll reactions off this player. */
    public static boolean held(ServerPlayer player) {
        Long until = HELD.get(player.getUUID());
        return until != null && player.serverLevel().getGameTime() < until;
    }

    /** Whether Ragdoll Reactions is installed and answered (for logs and checks). */
    public static boolean present() { return link(); }

    public static void forget(ServerPlayer player) { HELD.remove(player.getUUID()); }

    public static void clear() { HELD.clear(); }

    private static boolean link() {
        if (linked) return !absent && !broken;
        linked = true;
        Class<?> suppressions;
        try {
            suppressions = Class.forName(SUPPRESSIONS);
        } catch (ClassNotFoundException | LinkageError notInstalled) {
            absent = true;
            return false;
        }
        try {
            suppress = MethodHandles.publicLookup().findStatic(suppressions, "suppress",
                    MethodType.methodType(void.class, ServerPlayer.class, long.class, int.class));
            HeroesEvolved.LOGGER.info("Ragdoll Reactions found: fighting-style dodges hold its impact ragdolls off");
            return true;
        } catch (Throwable t) {
            fail("find ReactionSuppressions.suppress", t);
            return false;
        }
    }

    private static void fail(String what, Throwable t) {
        if (!broken) HeroesEvolved.LOGGER.warn("Ragdoll Reactions link failed ({}); dodges may ragdoll with it installed", what, t);
        broken = true;
    }
}
