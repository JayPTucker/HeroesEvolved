package com.jayptucker.heroesevolved.time;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Records block-entity data (container contents, a furnace's progress) even when its block state does not change.
 * <p>
 * A capture runs every few ticks for each time user, and saving every block entity in 64 blocks each time (a storage
 * room's chests, hundreds of item stacks) cost milliseconds a tick (December 2026 performance audit). So a block entity
 * is saved again only when it said it changed ({@code Level.blockEntityChanged}, which every {@code setChanged} goes
 * through and chunk saving itself relies on, heard by {@code mixin/BlockEntityChangedMixin}), when it is a new object,
 * or when {@link #REFRESH_TICKS} (staggered by place) have passed, which bounds how stale a block entity that changes
 * without saying so (a furnace's cook timer) can be. Unchanged data is shared between frames: a restore copies it.
 */
public final class TimeRewindContainers {
    public record Cell(BlockState state, CompoundTag data) {}
    public record Frame(Map<BlockPos, Cell> cells, boolean complete) {}
    /** What a capture last saved of a block entity: that very object, its data, and the server tick it was saved. */
    private record Seen(BlockEntity entity, CompoundTag data, int savedAt) {}
    /** One player's last capture, and when it was taken. */
    private record Recorded(Map<BlockPos, Seen> seen, int at) {}

    /** At most this long, plus up to as long again staggered by place, between two saves of a quiet block entity. */
    static final int REFRESH_TICKS = 60;
    /** Changes are heard this long after the last capture; a capture after a longer gap starts over. */
    private static final int WATCH_TICKS = 100;
    /** Older change marks are forgotten: every Seen older than this is re-saved by age anyway. */
    private static final int CHANGE_MEMORY_TICKS = 2 * REFRESH_TICKS + WATCH_TICKS;

    private static final Map<UUID, Recorded> SEEN = new HashMap<>();
    /** Server tick each block entity last reported a change, per world, while any capture is recent. */
    private static final Map<ResourceKey<Level>, Long2IntOpenHashMap> CHANGED = new HashMap<>();
    /** Read first by the mixin on every block-entity change in the game, so it costs nothing while no one records. */
    public static boolean watching;
    private static int watchingUntil, lastPrune;

    private TimeRewindContainers() {}

    public static Frame capture(ServerPlayer player) {
        var level = player.serverLevel(); double radius = TimeRewindBlocks.RECORDING_RADIUS;
        int now = level.getServer().getTickCount();
        if (!watching || now >= watchingUntil) {
            // Changes in a gap were not heard: nothing kept from before it can be trusted.
            SEEN.clear(); CHANGED.clear(); lastPrune = now;
        }
        watching = true;
        watchingUntil = now + WATCH_TICKS;
        if (now - lastPrune >= WATCH_TICKS) prune(now);

        Recorded last = SEEN.get(player.getUUID());
        Map<BlockPos, Seen> before = last == null ? Map.of() : last.seen;
        Long2IntOpenHashMap changed = CHANGED.get(level.dimension());
        Map<BlockPos, Seen> seen = new HashMap<>();
        Map<BlockPos, Cell> cells = new HashMap<>();
        int chunks = (int) Math.ceil(radius / 16) + 1;
        for (int x = -chunks; x <= chunks; x++) for (int z = -chunks; z <= chunks; z++) {
            var chunk = level.getChunkSource().getChunkNow(player.chunkPosition().x + x, player.chunkPosition().z + z);
            if (chunk == null) continue;
            for (var entry : chunk.getBlockEntities().entrySet()) {
                if (player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(entry.getKey())) > radius * radius) continue;
                BlockPos pos = entry.getKey().immutable();
                BlockEntity block = entry.getValue();
                Seen kept = before.get(pos);
                if (kept == null || kept.entity != block || stale(kept, pos, changed, now))
                    kept = new Seen(block, block.saveWithFullMetadata(level.registryAccess()), now);
                seen.put(pos, kept);
                cells.put(pos, new Cell(block.getBlockState(), kept.data));
                if (cells.size() > 2048) {
                    // Kept, so a crowded place is not saved in full every capture only to be refused again.
                    SEEN.put(player.getUUID(), new Recorded(seen, now));
                    return new Frame(Map.of(), false);
                }
            }
        }
        SEEN.put(player.getUUID(), new Recorded(seen, now));
        return new Frame(Map.copyOf(cells), true);
    }

    private static boolean stale(Seen seen, BlockPos pos, Long2IntOpenHashMap changed, int now) {
        if (now - seen.savedAt >= REFRESH_TICKS + Math.floorMod(pos.hashCode(), REFRESH_TICKS)) return true;
        return changed != null && changed.getOrDefault(pos.asLong(), Integer.MIN_VALUE) >= seen.savedAt;
    }

    /** A block entity at {@code pos} changed ({@code Level.blockEntityChanged}); the mixin calls this only while watching. */
    public static void changed(ServerLevel level, BlockPos pos) {
        var server = level.getServer();
        if (!server.isSameThread()) return;
        int now = server.getTickCount();
        if (now >= watchingUntil) {
            // No capture for a while: stop listening and let go of what was kept.
            watching = false; SEEN.clear(); CHANGED.clear();
            return;
        }
        CHANGED.computeIfAbsent(level.dimension(), key -> new Long2IntOpenHashMap()).put(pos.asLong(), now);
    }

    private static void prune(int now) {
        lastPrune = now;
        SEEN.values().removeIf(recorded -> now - recorded.at > WATCH_TICKS);
        int cutoff = now - CHANGE_MEMORY_TICKS;
        for (Long2IntOpenHashMap marks : CHANGED.values())
            marks.long2IntEntrySet().removeIf((Long2IntMap.Entry mark) -> mark.getIntValue() < cutoff);
    }

    /** Lets go of what this player's captures kept (the same moments {@link TimeRewindEntities#forget} is called). */
    public static void forget(UUID player) {
        SEEN.remove(player);
    }

    public static void clear() {
        SEEN.clear(); CHANGED.clear();
        watching = false; watchingUntil = 0; lastPrune = 0;
    }

    public static void restore(ServerPlayer player, Frame frame) {
        restore(player, player.serverLevel(), frame);
    }
    /** Puts the recorded contents back in {@code level} (the world the frame was taken in). */
    public static void restore(ServerPlayer player, net.minecraft.server.level.ServerLevel level, Frame frame) {
        for (var entry : frame.cells.entrySet()) {
            var entity = level.getBlockEntity(entry.getKey());
            if (entity != null && level.getBlockState(entry.getKey()).getBlock() == entry.getValue().state.getBlock()
                    && WorldMutationPolicy.canEdit(player, level, entry.getKey())) {
                entity.loadWithComponents(entry.getValue().data.copy(), level.registryAccess()); entity.setChanged();
                level.sendBlockUpdated(entry.getKey(), entity.getBlockState(), entity.getBlockState(), 3);
            }
        }
    }
}
