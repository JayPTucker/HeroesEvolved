package com.jayptucker.heroesevolved.assembly;

import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Whatever's made of blocks, laid a few cells at a time: plates by themselves, stairs, bridges, huts, doors. Every cell is a leased
 * block ({@link AssemblyTerrain}) that gives nothing when it's broken and goes safely by itself, and costs one Matter, which comes home.
 */
final class Builds {
    static final int CELLS_PER_TICK = 24, GLOBAL_CELL_BUDGET = 96, MAX_JOBS = 48;

    static final class Job {
        final ServerPlayer owner; final ServerLevel level; final ArrayDeque<BlockPos> pending;
        final List<BlockPos> built = new ArrayList<>(); final int duration; final String type;
        /** An emergency build (Second Foundation) spends nothing. */
        final boolean free;
        /** The plate this is, if it's one. */
        @Nullable Work work;
        /** Cells a tick, and the game time the first may land (a paced build matches its drawing). */
        int rate = CELLS_PER_TICK; long startAt;
        Job(ServerPlayer owner, Collection<BlockPos> shape, int duration, String type, boolean free) {
            this.owner = owner; level = owner.serverLevel(); pending = new ArrayDeque<>(new LinkedHashSet<>(shape));
            this.duration = duration; this.type = type; this.free = free;
        }
        Job paced(int delay, int rate) { this.startAt = level.getGameTime() + delay; this.rate = rate; return this; }
    }

    private static final List<Job> JOBS = new ArrayList<>();
    /** Cells whose lease ran out this tick, by owner: their Matter flies home together. */
    private static final Map<UUID, List<BlockPos>> EXPIRED = new HashMap<>();

    private Builds() {}

    /** Everybody's builds share {@link #MAX_JOBS}; when they're all taken, the builder is told so (it once did nothing). */
    static boolean busy(ServerPlayer p) { return JOBS.size() >= MAX_JOBS && !AssemblyMoves.refuse(p, "assembly.heroesevolved.too_many"); }
    static int building(ServerPlayer p) { return (int) JOBS.stream().filter(j -> j.owner == p && !j.type.equals("plate")).count(); }

    /**
     * Whether any cell of {@code shape} can take Matter, asked without breaking anything: the real break event is posted by the job, only
     * when a cell lands (a probe that posts one records echoes and mirrors breaks into snapshots). Tells the builder why when none can.
     */
    static boolean buildable(ServerPlayer p, ServerLevel level, List<BlockPos> shape) {
        AssemblyTerrain terrain = AssemblyTerrain.get(level);
        List<BlockPos> open = shape.stream().filter(pos -> terrain.available(p, pos)).toList();
        if (open.stream().anyMatch(pos -> WorldMutationPolicy.mayAffect(p, level, pos))) return !busy(p);
        if (open.isEmpty()) AssemblyMoves.refuse(p, "assembly.heroesevolved.no_room");
        else WorldMutationPolicy.tell(p, level, open.getFirst());
        return false;
    }

    /** A plate's cells land one a tick after it has flown there, exactly when the drawing shows them. */
    static void plate(Work w) {
        Job job = new Job(w.owner, w.cells, (int) (w.until - w.now()) + 40, "plate", false).paced(AssemblyGeometry.PLATE_DELAY, 1);
        job.work = w;
        JOBS.add(job);
    }
    /** More of it. */
    static void widen(Work w, List<BlockPos> more) {
        List<BlockPos> all = new ArrayList<>(w.cells);
        all.addAll(more);
        w.cells = List.copyOf(all);
        Job job = new Job(w.owner, more, (int) (w.until - w.now()) + 40, "plate", false).paced(0, 1);
        job.work = w;
        JOBS.add(job);
    }
    /** Something whose drawing shows each cell land: so many a tick, after so long. */
    static void paced(ServerPlayer p, List<BlockPos> shape, int duration, String type, int delay, int rate) { JOBS.add(new Job(p, shape, duration, type, false).paced(delay, rate)); }
    /** A plate that swings or turns: the same blocks, somewhere else. What there's no room for flies home. */
    static void move(Work w, List<BlockPos> to, float yaw, int delay) {
        cancel(w);
        AssemblyTerrain terrain = AssemblyTerrain.get(w.level);
        int had = 0;
        for (BlockPos c : w.cells) if (terrain.owned(w.level, c, w.owner.getUUID()) && terrain.remove(w.level, c, w.owner.getUUID())) had++;
        List<BlockPos> fits = to.stream().filter(c -> terrain.available(w.owner, c)).limit(had).toList();
        if (had > fits.size()) Matter.returned(w.owner, centroid(w.cells), had - fits.size());
        w.cells = List.copyOf(fits); w.yaw = yaw; w.tell = true;
        if (fits.isEmpty()) return;
        w.at = AssemblyGeometry.foot(w.cells);
        Job job = new Job(w.owner, fits, (int) (w.until - w.now()) + 40, "plate", true).paced(delay, CELLS_PER_TICK);
        job.work = w;
        JOBS.add(job);
    }
    /** For as long as whatever's on top of it. */
    static void keep(Work w) { AssemblyTerrain terrain = AssemblyTerrain.get(w.level); for (BlockPos c : w.cells) terrain.keep(c, w.until + 40); }
    static void cancel(Work w) { JOBS.removeIf(j -> j.work == w); }
    static boolean pending(Work w) { return JOBS.stream().anyMatch(j -> j.work == w); }
    /** Whether there's any of it left. */
    static boolean stands(Work w) {
        AssemblyTerrain terrain = AssemblyTerrain.get(w.level);
        return pending(w) || w.cells.stream().anyMatch(c -> terrain.owned(w.level, c, w.owner.getUUID()));
    }

    /** One of the bigger things. Something that can't be begun at all is refused before anything's paid for it. */
    static @Nullable Job begin(ServerPlayer p, List<BlockPos> shape, int duration, String type) {
        if (shape.isEmpty() || busy(p)) return null;
        Job job = new Job(p, shape, duration, type, false);
        build(job, 4, 48);
        if (job.built.isEmpty()) {
            AssemblyMoves.refuse(p, Matter.of(p) <= 0 ? "assembly.heroesevolved.no_matter" : "assembly.heroesevolved.no_room");
            return null;
        }
        if (!job.pending.isEmpty()) JOBS.add(job);
        rise(p, shape);
        AssemblyMoves.sound(p, p.position(), SoundEvents.AMETHYST_CLUSTER_PLACE, .9F, 1.2F);
        return job;
    }
    /** At once, and free: for when there isn't time. */
    static List<BlockPos> emergency(ServerPlayer p, List<BlockPos> shape, int duration) {
        Job job = new Job(p, shape, duration, "shelter", true);
        build(job, 16, 72);
        if (!job.pending.isEmpty() && job.built.size() >= 4) JOBS.add(job);
        return job.built;
    }

    /** Matter streaming from the builder's hands into a construct's shape, course by course ({@code AssemblyArt.rise}). */
    static void rise(ServerPlayer p, List<BlockPos> shape) {
        if (shape.isEmpty()) return;
        Vec3 center = centroid(shape);
        double size = 0;
        for (BlockPos pos : shape) size = Math.max(size, Vec3.atCenterOf(pos).distanceTo(center));
        SetPiecePayload.send(p.serverLevel(), Piece.MATTER_RISE, center, p.position(), (float) Math.max(1.5, size + .5), p);
    }
    static Vec3 centroid(Collection<BlockPos> cells) {
        double x = 0, y = 0, z = 0;
        for (BlockPos pos : cells) { x += pos.getX() + .5; y += pos.getY() + .5; z += pos.getZ() + .5; }
        int n = Math.max(1, cells.size());
        return new Vec3(x / n, y / n, z / n);
    }

    private static int build(Job job, int budget, int attempts) {
        int placed = 0; AssemblyTerrain terrain = AssemblyTerrain.get(job.level);
        while (!job.pending.isEmpty() && placed < budget && attempts-- > 0) {
            if (terrain.count(job.owner.getUUID()) >= AssemblyTerrain.OWNER_LIMIT) { job.pending.clear(); break; }
            // Every cell is one Matter: short of it, the construct stops where it is.
            if (!job.free && !Matter.take(job.owner)) { job.pending.clear(); break; }
            BlockPos pos = job.pending.removeFirst();
            if (!terrain.place(job.owner, pos, job.duration)) { if (!job.free) Matter.give(job.owner, 1); continue; }
            job.built.add(pos); placed++;
        }
        if (placed > 0) Matter.sync(job.owner, false);
        return placed;
    }

    /** Taken apart on purpose: what's left of it flies home (or, with Unstable Lattice, goes through whoever's near first). */
    static int collapse(ServerPlayer p, ServerLevel level, List<BlockPos> cells, boolean longWay) {
        AssemblyTerrain terrain = AssemblyTerrain.get(level);
        List<BlockPos> gone = new ArrayList<>();
        for (BlockPos pos : cells) {
            boolean mine = terrain.owned(level, pos, p.getUUID());
            if (terrain.remove(level, pos, p.getUUID()) && mine) gone.add(pos);
        }
        if (gone.isEmpty()) return 0;
        if (longWay && AssemblySkills.has(p, AssemblySkills.LATTICE)) Shards.longWay(p, centroid(gone), Math.min(6, gone.size() / 3 + 1));
        Matter.returned(p, centroid(gone), gone.size());
        return gone.size();
    }
    static void drop(ServerPlayer p, String type) { JOBS.removeIf(j -> j.owner == p && j.type.equals(type)); }

    /** {@link AssemblyTerrain} reports a cell whose lease ran out; its Matter flies home with the rest at the tick's end. */
    static void expired(UUID owner, BlockPos pos) { EXPIRED.computeIfAbsent(owner, id -> new ArrayList<>()).add(pos); }

    static void tick(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) AssemblyTerrain.get(level).tick(level);
        if (!EXPIRED.isEmpty()) {
            for (var pool : Chips.CHIPS.pools()) {
                List<BlockPos> theirs = EXPIRED.remove(pool.player.getUUID());
                if (theirs != null) Matter.returned(pool.player, centroid(theirs), theirs.size());
            }
            EXPIRED.clear();
        }
        int budget = GLOBAL_CELL_BUDGET;
        for (Job job : List.copyOf(JOBS)) {
            if (!MatterAssemblyService.valid(job.owner, job.level)) { JOBS.remove(job); continue; }
            if (job.level.getGameTime() < job.startAt) continue;
            if (budget > 0) budget -= build(job, Math.min(job.rate, budget), job.rate == 1 ? 3 : 96);
            if (job.pending.isEmpty()) JOBS.remove(job);
        }
    }
    static int pending(ServerPlayer p) { return JOBS.stream().filter(j -> j.owner == p).mapToInt(j -> j.pending.size()).sum(); }
    static void forget(ServerPlayer p) { JOBS.removeIf(j -> j.owner == p); }
    static void clear() { JOBS.clear(); EXPIRED.clear(); }

    static List<BlockPos> reversed(List<BlockPos> cells) { List<BlockPos> out = new ArrayList<>(cells); Collections.reverse(out); return out; }
}
