package com.jayptucker.heroesevolved.story.prologue;

import com.jayptucker.heroesevolved.mixin.ChunkMapAccess;
import com.jayptucker.heroesevolved.time.intro.IntroBlast;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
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
 * The film's far shots need the city round Ted on every watcher's client. They stand in the stasis hall, about two
 * hundred blocks south of ground zero, and a server sends a player only the chunks within their view distance of their
 * own chunk: Ted knelt on bare haze, a lit window floating beside him. So while they're in the hall for the film, the
 * centre of what each is sent ({@code ChunkMap.updateChunkTracking}, through {@code FilmChunkFocusMixin}) is moved from
 * their own chunk toward ground zero, just far enough that it falls {@link #MARGIN} chunks inside their view distance, and
 * never so far that the hall round them drops out. The city is held loaded through the run, so there is always something
 * to send. Server thread only.
 */
public final class FilmChunks {
    /** Chunks kept between ground zero and the edge of what's sent, and between the watcher and the other edge. */
    static final int MARGIN = 3;

    private static final Map<UUID, ServerPlayer> WATCHING = new HashMap<>();

    private FilmChunks() {}

    /** Where {@code player}'s chunks are centred: {@code own}, or moved toward ground zero while they watch the film. */
    public static ChunkPos center(ServerPlayer player, ChunkPos own, int viewDistance) {
        if (WATCHING.isEmpty() || WATCHING.get(player.getUUID()) != player || !TimeIntroService.isCity(player.level())) return own;
        return toward(own, new ChunkPos(BlockPos.containing(IntroBlast.CENTER)), viewDistance);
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
     * Who is watching now (everyone else goes back to their own chunk). Asked again every second for those watching, so a
     * changed view distance or a step to another chunk is followed; the tracking returns at once when nothing changed.
     */
    static void update(ServerLevel city, Collection<ServerPlayer> watching, long tick) {
        if (WATCHING.isEmpty() && watching.isEmpty()) return;
        List<ServerPlayer> released = WATCHING.values().stream().filter(p -> !watching.contains(p)).toList();
        released.forEach(p -> WATCHING.remove(p.getUUID()));
        for (ServerPlayer p : released) track(city, p);
        for (ServerPlayer p : watching) {
            boolean fresh = WATCHING.put(p.getUUID(), p) != p;
            if (fresh || tick % 20 == 0) track(city, p);
        }
    }

    /** Whether {@code player}'s chunks are being centred for the film (for tests and the admin view). */
    public static boolean watching(ServerPlayer player) { return WATCHING.get(player.getUUID()) == player; }

    private static void track(ServerLevel city, ServerPlayer player) {
        // Only the level they're in tracks them; one they've left has nothing to redo.
        if (player.level() != city || player.isRemoved()) return;
        ((ChunkMapAccess) city.getChunkSource().chunkMap).heroesEvolved$updateChunkTracking(player);
    }
}
