package com.jayptucker.heroesevolved.story.prologue;

import com.jayptucker.heroesevolved.mixin.ChunkMapAccess;
import com.jayptucker.heroesevolved.time.intro.IntroBlast;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What a film's far shots need on every watcher's client. The Last Day's need the city round Ted: they stand in the stasis hall, about two
 * hundred blocks south of ground zero, and a server sends a player only the chunks within their view distance of their
 * own chunk: Ted knelt on bare haze, a lit window floating beside him. So while they're in the hall for the film, the
 * centre of what each is sent ({@code ChunkMap.updateChunkTracking}, through {@code FilmChunkFocusMixin}) is moved from
 * their own chunk toward ground zero, just far enough that it falls {@link #MARGIN} chunks inside their view distance, and
 * never so far that the hall round them drops out. The city is held loaded through the run, so there is always something
 * to send. The new world's title flies from the crater to the first town the same way, over an {@link Aim} of its own
 * ({@code newworld/TitleLand}). Server thread only.
 */
public final class FilmChunks {
    /** Chunks kept between ground zero and the edge of what's sent, and between the watcher and the other edge. */
    public static final int MARGIN = 3;

    /** Where a watcher's chunks are centred, given the chunk they stand in and how many round it they are sent. */
    @FunctionalInterface
    public interface Aim { ChunkPos center(ChunkPos own, int viewDistance); }
    private record Watching(ServerPlayer player, ServerLevel level, Aim aim) {}

    private static final Aim GROUND_ZERO = (own, viewDistance) -> toward(own, new ChunkPos(BlockPos.containing(IntroBlast.CENTER)), viewDistance);
    private static final Map<UUID, Watching> WATCHING = new HashMap<>();

    private FilmChunks() {}

    /** Where {@code player}'s chunks are centred: {@code own}, or moved toward what they are watching. */
    public static ChunkPos center(ServerPlayer player, ChunkPos own, int viewDistance) {
        if (WATCHING.isEmpty()) return own;
        Watching w = WATCHING.get(player.getUUID());
        return w == null || w.player != player || w.level != player.level() ? own : w.aim.center(own, viewDistance);
    }

    /** {@code own} moved toward {@code target} until it is {@link #MARGIN} inside {@code viewDistance}, at most as far again. */
    public static ChunkPos toward(ChunkPos own, ChunkPos target, int viewDistance) {
        double dx = target.x - own.x, dz = target.z - own.z, d = Math.sqrt(dx * dx + dz * dz);
        int keep = Math.max(0, viewDistance - MARGIN);
        double shift = Math.min(d - keep, keep);
        if (shift <= 0 || d <= 0) return own;
        return new ChunkPos(own.x + (int) Math.round(dx / d * shift), own.z + (int) Math.round(dz / d * shift));
    }

    /**
     * Who is watching the Last Day's film now (everyone else there goes back to their own chunk). Asked again every second for
     * those watching, so a changed view distance or a step to another chunk is followed; the tracking returns at once when
     * nothing changed.
     */
    static void update(ServerLevel city, Collection<ServerPlayer> watching, long tick) {
        if (WATCHING.isEmpty() && watching.isEmpty()) return;
        for (Watching w : List.copyOf(WATCHING.values())) if (w.level == city && !watching.contains(w.player)) release(w.player);
        for (ServerPlayer p : watching) {
            if (!watching(p)) watch(p, city, GROUND_ZERO);
            else if (tick % 20 == 0) follow(p);
        }
    }

    /** From now on what {@code player} is sent of {@code level} is centred by {@code aim}, until {@link #release}. */
    public static void watch(ServerPlayer player, ServerLevel level, Aim aim) {
        WATCHING.put(player.getUUID(), new Watching(player, level, aim));
        track(level, player);
    }

    /** Asks their {@link Aim} again. Nothing is done when its answer is the same. */
    public static void follow(ServerPlayer player) {
        Watching w = WATCHING.get(player.getUUID());
        if (w != null && w.player == player) track(w.level, player);
    }

    /** They are sent what is round them again. */
    public static void release(ServerPlayer player) {
        Watching w = WATCHING.get(player.getUUID());
        if (w == null || w.player != player) return;
        WATCHING.remove(player.getUUID());
        track(w.level, player);
    }

    /** Whether {@code player}'s chunks are being centred for a film (for tests and the admin view). */
    public static boolean watching(ServerPlayer player) { Watching w = WATCHING.get(player.getUUID()); return w != null && w.player == player; }

    private static void track(ServerLevel level, ServerPlayer player) {
        // Only the level they're in tracks them; one they've left has nothing to redo.
        if (player.level() != level || player.isRemoved()) return;
        ((ChunkMapAccess) level.getChunkSource().chunkMap).heroesEvolved$updateChunkTracking(player);
    }
}
