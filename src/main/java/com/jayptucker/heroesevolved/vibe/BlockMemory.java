package com.jayptucker.heroesevolved.vibe;

import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * What players (and their powers) did to the blocks of a chunk: broke, placed or blew up, by whom, with which power and
 * when. A Vibe user reads it by touching the spot (Read the Vibe), and Shift + Read the Vibe follows whoever made the
 * newest change into a vision.
 * <p>
 * Built to cost nothing while nobody reads: only players' own changes are kept (no leaves, crops, water, mobs or fake
 * players), at most {@link #CAP} per chunk for {@link #KEEP} ticks, saved with the chunk as an attachment (so an
 * unloaded chunk costs nothing), and a run of changes by one hand in one way within {@link #MERGE_TICKS} is one entry
 * ("Quake, 140 blocks"), so a crater is one line, not a hundred and forty writes of a new record.
 */
public final class BlockMemory {
    /** Changes kept per chunk (the oldest go first). */
    public static final int CAP = 64;
    /** How long a change is remembered: three in-game days. */
    public static final long KEEP = 24000L * 3;
    /** Changes by one hand in one way this close together are one entry. */
    public static final int MERGE_TICKS = 40;
    /** A change that close to a break by a power, or this far out of reach, is put down to that power. */
    static final int POWER_TICKS = 10, POWER_FAR_TICKS = 300;
    static final double REACH = 6;
    /** How far round the touched spot a read looks for changed blocks. */
    public static final double TOUCH_RADIUS = 2.5;

    public enum Kind { BROKE, PLACED, BLASTED }

    /**
     * One change: when, what kind, the first block it touched (and its block's id), the box every merged block lies in,
     * how many blocks, who (and where they stood) and the power they used (empty for bare hands and tools).
     */
    public record Change(long tick, Kind kind, String block, long first, long min, long max, int count, UUID actor,
                         String name, long from, String power) {
        static final Codec<Change> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.LONG.fieldOf("tick").forGetter(Change::tick),
                Codec.STRING.xmap(Kind::valueOf, Kind::name).fieldOf("kind").forGetter(Change::kind),
                Codec.STRING.fieldOf("block").forGetter(Change::block),
                Codec.LONG.fieldOf("first").forGetter(Change::first),
                Codec.LONG.fieldOf("min").forGetter(Change::min),
                Codec.LONG.fieldOf("max").forGetter(Change::max),
                Codec.INT.fieldOf("count").forGetter(Change::count),
                UUIDUtil.CODEC.fieldOf("actor").forGetter(Change::actor),
                Codec.STRING.fieldOf("name").forGetter(Change::name),
                Codec.LONG.fieldOf("from").forGetter(Change::from),
                Codec.STRING.optionalFieldOf("power", "").forGetter(Change::power)
        ).apply(i, Change::new));

        public BlockState state() {
            ResourceLocation id = ResourceLocation.tryParse(block);
            Block found = id == null ? Blocks.AIR : BuiltInRegistries.BLOCK.get(id);
            return found.defaultBlockState();
        }

        public BlockPos firstPos() { return BlockPos.of(first); }
        public AABB box() { return AABB.encapsulatingFullBlocks(BlockPos.of(min), BlockPos.of(max)); }
        public Vec3 stoodAt() { return Vec3.atBottomCenterOf(BlockPos.of(from)); }

        Change grown(BlockPos pos) {
            BlockPos lo = BlockPos.of(min), hi = BlockPos.of(max);
            return new Change(tick, kind, block, first,
                    new BlockPos(Math.min(lo.getX(), pos.getX()), Math.min(lo.getY(), pos.getY()), Math.min(lo.getZ(), pos.getZ())).asLong(),
                    new BlockPos(Math.max(hi.getX(), pos.getX()), Math.max(hi.getY(), pos.getY()), Math.max(hi.getZ(), pos.getZ())).asLong(),
                    count + 1, actor, name, from, power);
        }
    }

    /** One chunk's memory: newest last. Mutable; the chunk is marked unsaved after each change. */
    public static final class Memory {
        public static final Codec<Memory> CODEC = Change.CODEC.listOf().xmap(Memory::new, m -> m.changes);
        final List<Change> changes;

        Memory(List<Change> changes) { this.changes = new ArrayList<>(changes); }
        public static Memory empty() { return new Memory(List.of()); }
        public List<Change> changes() { return List.copyOf(changes); }
    }

    private BlockMemory() {}

    // --- Writing ---

    /** A person's hand (vibe/Belongings.person): not another mod's machine. */
    static boolean remembered(@Nullable Player player) { return Belongings.person(player); }

    /** A break event seen this tick, waiting for the tick's end to show whether the block really went. */
    private record Pending(ServerLevel level, BlockPos pos, BlockState was, Player player) {}
    private static final List<Pending> PENDING = new ArrayList<>();
    /** The most break events one tick waits on: a power's crater is merged into one entry anyway. */
    private static final int PENDING_MOST = 4096;

    /**
     * A {@code BreakEvent} nothing cancelled. It is also posted only to ask whether a block may change
     * ({@code WorldMutationPolicy.canEdit}: before an EMP or Kill Switch stalls a machine, a freeze turns water to ice, a
     * shape is checked, a block is placed), and those blocks still stand. So the break waits for the end of the tick
     * ({@link #settle}) and is remembered only if the block is gone by then: one place, whoever posted it.
     */
    public static void broke(ServerLevel level, BlockPos pos, BlockState was, Player player) {
        if (!remembered(player) || was.isAir() || PENDING.size() >= PENDING_MOST) return;
        PENDING.add(new Pending(level, pos.immutable(), was, player));
    }

    /** The end of the server tick: the breaks whose blocks are really gone are remembered; the probes are forgotten. */
    public static void settle() {
        if (PENDING.isEmpty()) return;
        List<Pending> due = List.copyOf(PENDING);
        PENDING.clear();
        for (Pending p : due)
            if (p.level.hasChunkAt(p.pos) && gone(p.was, p.level.getBlockState(p.pos))) note(p.level, p.pos, p.was, Kind.BROKE, p.player);
    }

    /**
     * Broken means gone: air, or bare water or lava, where the block stood. A block still there (a probe, a break cancelled
     * after the event) or turned into another (water frozen into ice, a block a power placed) was not broken.
     */
    static boolean gone(BlockState was, BlockState now) {
        return now.getBlock() != was.getBlock() && (now.isAir() || now.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock);
    }

    /** Forgets the breaks still waiting (the server stopping). */
    public static void clearPending() { PENDING.clear(); }

    /** {@code player} changed {@code before} at {@code pos} (broke or blew it up: the block that was; placed: the new one). */
    public static void note(ServerLevel level, BlockPos pos, BlockState block, Kind kind, Player player) {
        if (!remembered(player) || block.isAir() || !level.hasChunkAt(pos)) return;
        LevelChunk chunk = level.getChunkAt(pos);
        Memory memory = chunk.getData(ModDataAttachments.BLOCK_MEMORY);
        long now = level.getGameTime();
        String power = kind == Kind.PLACED && player.blockPosition().distSqr(pos) <= REACH * REACH ? ""
                : VibeSight.powerBehind(player.getUUID(), level, now, player.getEyePosition().distanceToSqr(Vec3.atCenterOf(pos)) > REACH * REACH);
        forget(memory, now);
        if (!memory.changes.isEmpty()) {
            Change last = memory.changes.getLast();
            if (last.actor().equals(player.getUUID()) && last.kind() == kind && last.power().equals(power)
                    && now - last.tick() <= MERGE_TICKS && last.box().inflate(16).contains(Vec3.atCenterOf(pos))) {
                memory.changes.set(memory.changes.size() - 1, last.grown(pos));
                chunk.setUnsaved(true);
                return;
            }
        }
        record(chunk, memory, new Change(now, kind, BuiltInRegistries.BLOCK.getKey(block.getBlock()).toString(), pos.asLong(),
                pos.asLong(), pos.asLong(), 1, player.getUUID(), player.getGameProfile().getName(),
                player.blockPosition().asLong(), power));
    }

    private static void record(LevelChunk chunk, Memory memory, Change change) {
        if (memory.changes.size() >= CAP) memory.changes.removeFirst();
        memory.changes.add(change);
        chunk.setData(ModDataAttachments.BLOCK_MEMORY, memory);
        chunk.setUnsaved(true);
    }

    /** Writes a change as given, with no merging (previews and admin staging: someone who isn't there). */
    public static void stage(ServerLevel level, Change change) {
        LevelChunk chunk = level.getChunkAt(change.firstPos());
        record(chunk, chunk.getData(ModDataAttachments.BLOCK_MEMORY), change);
    }

    private static void forget(Memory memory, long now) {
        memory.changes.removeIf(change -> now - change.tick() > KEEP || change.tick() > now);
    }

    // --- Reading ---

    /**
     * Changes touching the spot (any block of the change's box within {@code radius} of {@code at}), newest first, never
     * {@code except}'s own. Reads only loaded chunks.
     */
    public static List<Change> near(ServerLevel level, Vec3 at, double radius, @Nullable UUID except) {
        List<Change> found = new ArrayList<>();
        long now = level.getGameTime();
        int x0 = (int) Math.floor(at.x - radius) >> 4, x1 = (int) Math.floor(at.x + radius) >> 4;
        int z0 = (int) Math.floor(at.z - radius) >> 4, z1 = (int) Math.floor(at.z + radius) >> 4;
        for (int cx = x0; cx <= x1; cx++)
            for (int cz = z0; cz <= z1; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                LevelChunk chunk = level.getChunk(cx, cz);
                if (!chunk.hasData(ModDataAttachments.BLOCK_MEMORY)) continue;
                for (Change change : chunk.getData(ModDataAttachments.BLOCK_MEMORY).changes) {
                    if (now - change.tick() > KEEP || change.tick() > now || change.actor().equals(except)) continue;
                    if (distance(change.box(), at) <= radius) found.add(change);
                }
            }
        found.sort(Comparator.comparingLong(Change::tick).reversed());
        return found;
    }

    private static double distance(AABB box, Vec3 at) {
        double dx = Math.max(0, Math.max(box.minX - at.x, at.x - box.maxX));
        double dy = Math.max(0, Math.max(box.minY - at.y, at.y - box.maxY));
        double dz = Math.max(0, Math.max(box.minZ - at.z, at.z - box.maxZ));
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** How many changes this chunk remembers (admin status, tests). */
    public static int count(ServerLevel level, ChunkPos pos) {
        if (!level.hasChunk(pos.x, pos.z)) return 0;
        LevelChunk chunk = level.getChunk(pos.x, pos.z);
        return chunk.hasData(ModDataAttachments.BLOCK_MEMORY) ? chunk.getData(ModDataAttachments.BLOCK_MEMORY).changes.size() : 0;
    }

    /** Forgets this chunk's changes (admin). */
    public static void clear(ServerLevel level, ChunkPos pos) {
        if (!level.hasChunk(pos.x, pos.z)) return;
        LevelChunk chunk = level.getChunk(pos.x, pos.z);
        if (!chunk.hasData(ModDataAttachments.BLOCK_MEMORY)) return;
        chunk.removeData(ModDataAttachments.BLOCK_MEMORY);
        chunk.setUnsaved(true);
    }

    /** "Stone", or "140 blocks" for a merged change. */
    public static Component what(Change change) {
        return change.count() > 1 ? Component.translatable("vibe.heroesevolved.history.blocks", change.count())
                : change.state().getBlock().getName();
    }

    /** "12 seconds", "a minute", "2 hours", "a day". */
    public static Component ago(long ticks) {
        long seconds = Math.max(1, ticks / 20);
        String unit = seconds < 60 ? "seconds" : seconds < 3600 ? "minutes" : seconds < 86400 ? "hours" : "days";
        long amount = seconds < 60 ? seconds : seconds < 3600 ? seconds / 60 : seconds < 86400 ? seconds / 3600 : seconds / 86400;
        return amount == 1 ? Component.translatable("vibe.heroesevolved.history." + unit + "_one")
                : Component.translatable("vibe.heroesevolved.history." + unit, amount);
    }

    /** The line a read shows for one change. */
    public static Component line(Change change, long now) {
        String key = "vibe.heroesevolved.history." + change.kind().name().toLowerCase(java.util.Locale.ROOT);
        Component who = Component.literal(change.name()), what = what(change), when = ago(now - change.tick());
        return change.power().isEmpty() ? Component.translatable(key, who, what, when)
                : Component.translatable(key + "_power", who, what, when,
                        Component.translatable("ability.heroesevolved." + change.power()));
    }
}
