package com.jayptucker.heroesevolved.events;

import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import net.minecraft.Util;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.Collection;
import java.util.List;

/**
 * Whether a player is away from the keys (Trello #237: "make sure story events don't happen to an AFK player"). One
 * question, one place: every story and world event that picks a player to happen to, or near, asks {@link #away} before
 * it starts, and passes over anyone who is. An event already under way is left alone.
 *
 * <p>Away is vanilla's own idea of it ({@link ServerPlayer#getLastActionTime}, the clock behind
 * {@code player-idle-timeout}): nothing moved, turned, clicked, typed or picked up for {@code events.afkMinutes}
 * (five by default). It is wall-clock time, so it holds through lag and the slowed time of a time field. A fake player
 * (game tests, other mods' machines) has nobody at the keys to be away.</p>
 */
public final class Afk {
    private Afk() {}

    /** Whether {@code player} has done nothing at the keys for the configured minutes. */
    public static boolean away(ServerPlayer player) {
        if (player instanceof FakePlayer) return false;
        int minutes = HeroesEvolvedConfig.COMMON.afkMinutes.get();
        return minutes > 0 && Util.getMillis() - player.getLastActionTime() > minutes * 60_000L;
    }

    /** Whether {@code player} is at the keys: the opposite of {@link #away}. */
    public static boolean here(ServerPlayer player) { return !away(player); }

    /** The players in {@code players} who are at the keys. */
    public static List<ServerPlayer> here(Collection<? extends ServerPlayer> players) {
        return players.stream().filter(Afk::here).map(p -> (ServerPlayer) p).toList();
    }
}
