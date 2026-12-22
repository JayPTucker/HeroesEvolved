package com.jayptucker.heroesevolved.village;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.AABB;

import java.util.List;
import java.util.Optional;

/**
 * Questions about a village every village event asks: where its bell is, how far it reaches, who belongs to it, and
 * whether there can be a village at a place at all.
 */
public final class Villages {
    /**
     * How far a village reaches from its bell before anything is known of it, and the least it ever reaches. A remembered
     * town reaches further as it grows: ask {@link #reach}, never this, for what is in a town.
     */
    public static final int RADIUS = 64;
    /** The furthest a town ever reaches, and the open ground past its last house that still counts as in it. */
    public static final int FURTHEST = 160, EDGE = 16;
    /** A house's length, near enough: homes are remembered by a corner. */
    private static final int HOUSE = 12;
    /** A resident's bed or work this far past the edge of town is part of the town (the house a player added to it). */
    private static final int NEXT_DOOR = 48;

    private static final List<MemoryModuleType<GlobalPos>> PLACES = List.of(MemoryModuleType.HOME, MemoryModuleType.JOB_SITE,
            MemoryModuleType.POTENTIAL_JOB_SITE, MemoryModuleType.MEETING_POINT);

    private Villages() {}

    // ------------------------------------------------------------------
    // Where there is a village
    // ------------------------------------------------------------------

    /**
     * Whether the bell at {@code bell} is a village's: villages are only ever generated with the world. A bell a player
     * put down makes no village of its own (a family brought home used to become a town with a name and a notice board),
     * unless it stands in a generated village, or a town is already remembered there. Everything that looks for a village
     * asks this, through {@link #nearestBell}, {@link #bell} and {@link #hasBell}: never search for meeting points directly.
     */
    public static boolean townBell(ServerLevel level, BlockPos bell) {
        if (VillageMemory.answers(level, bell)) return true;
        VillageMemory data = VillageMemory.get(level);
        // A bell out of sight keeps the answer it had when last seen: its marks can't be read, and no chunk is loaded to look.
        if (!level.hasChunkAt(bell)) return !data.isHomeBell(bell);
        boolean home = PlayerBuilt.is(level, bell) && !Towns.generatedAt(level, bell);
        data.homeBell(bell, home);
        return !home;
    }

    /** Whether a village can be founded at {@code bell}: a village's bell stands there ({@link #townBell}), or it is a generated one's ground. */
    static boolean canFound(ServerLevel level, BlockPos bell) {
        if (level.hasChunkAt(bell) && Towns.generatedAt(level, bell)) return true;   // some generated villages have no bell
        boolean there = level.hasChunkAt(bell)
                ? PoiTypes.forState(level.getBlockState(bell)).filter(t -> t.is(PoiTypes.MEETING)).isPresent()
                : level.getPoiManager().exists(bell, t -> t.is(PoiTypes.MEETING));
        return there && townBell(level, bell);
    }

    /** Whether {@code pos} is in a village, remembered or generated: another mod's village may only begin where this is so. */
    public static boolean inVillage(ServerLevel level, BlockPos pos) {
        return hasBell(level, pos) || level.hasChunkAt(pos) && Towns.generatedAt(level, pos);
    }

    /** The village bell nearest {@code near} within {@code reach}. */
    public static Optional<BlockPos> nearestBell(ServerLevel level, BlockPos near, int reach) {
        return level.getPoiManager().findClosest(poi -> poi.is(PoiTypes.MEETING), at -> townBell(level, at), near, reach, PoiManager.Occupancy.ANY);
    }

    /**
     * The bell of the village at {@code near}: the nearest within {@link #RADIUS}, or that of the town that has grown out
     * this far, or {@code near} itself if there is no village.
     */
    public static BlockPos bell(ServerLevel level, BlockPos near) {
        return at(level, near).orElse(near);
    }

    /** Whether there is a village at {@code near} ({@link #bell}). */
    public static boolean hasBell(ServerLevel level, BlockPos near) { return at(level, near).isPresent(); }

    private static Optional<BlockPos> at(ServerLevel level, BlockPos near) {
        return nearestBell(level, near, RADIUS).or(() -> Optional.ofNullable(VillageMemory.near(level, near)).map(VillageMemory.Village::bell));
    }

    // ------------------------------------------------------------------
    // How far it reaches
    // ------------------------------------------------------------------

    /** How far from its bell the village round {@code bell} reaches now. */
    public static int reach(ServerLevel level, BlockPos bell) {
        VillageMemory.Village v = VillageMemory.find(level, bell);
        return v == null ? RADIUS : v.reach;
    }

    /** Whether {@code pos} is within the village round {@code bell}. */
    public static boolean within(ServerLevel level, BlockPos bell, BlockPos pos) {
        long r = reach(level, bell);
        return pos.distSqr(bell) <= r * r;
    }

    /** Whether {@code pos} is {@code v}'s, not a town's whose bell is nearer to it: where two towns' edges meet, one counts it. */
    static boolean owns(ServerLevel level, VillageMemory.Village v, BlockPos pos) { return VillageMemory.near(level, pos) == v; }

    /**
     * Measures {@code v} again: out to its furthest building (the village it was generated as, and every home it has built
     * since), and to the beds and work of its people, wherever players have built on to it. A town only ever gets bigger.
     */
    static void measure(ServerLevel level, VillageMemory.Village v, List<Villager> people) {
        double far = 0;
        var start = Towns.start(level, v.bell);
        if (start != null)
            for (var piece : start.getPieces()) {
                // Its buildings and streets; a generated town's ground is one piece far wider than it.
                if (!(piece instanceof net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece)) continue;
                var box = piece.getBoundingBox();
                far = Math.max(far, Math.hypot(Math.max(Math.abs(box.minX() - v.bell.getX()), Math.abs(box.maxX() - v.bell.getX())),
                        Math.max(Math.abs(box.minZ() - v.bell.getZ()), Math.abs(box.maxZ() - v.bell.getZ()))));
            }
        for (Projects.Home h : v.homes) far = Math.max(far, across(v.bell, h.origin()) + HOUSE);
        for (Homes.Owned o : v.owned.values()) far = Math.max(far, across(v.bell, o.home().origin()) + HOUSE);
        int reach = Math.max(v.reach, (int) Math.ceil(far) + EDGE);
        // Nearest first, so a street of houses players built counts all the way along.
        for (double d : people.stream().flatMap(x -> List.of(MemoryModuleType.HOME, MemoryModuleType.JOB_SITE).stream()
                        .filter(x.getBrain()::hasMemoryValue).map(m -> x.getBrain().getMemory(m).orElse(null)))
                .filter(at -> at != null && at.dimension() == level.dimension()).mapToDouble(at -> across(v.bell, at.pos())).sorted().toArray())
            if (d <= reach + NEXT_DOOR) reach = Math.max(reach, (int) Math.ceil(d) + EDGE);
        reach = Math.min(FURTHEST, reach);
        if (reach <= v.reach) return;
        v.reach = reach;
        VillageMemory.get(level).setDirty();
    }

    private static double across(BlockPos a, BlockPos b) { return Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ()); }

    // ------------------------------------------------------------------
    // Where they are
    // ------------------------------------------------------------------

    /** The worlds with villages of their own: the old one, and the new one with its towns. Everything a village does by itself runs in each. */
    public static List<ServerLevel> worlds(net.minecraft.server.MinecraftServer server) {
        ServerLevel there = com.jayptucker.heroesevolved.newworld.NewWorld.world(server);
        return there == null ? List.of(server.overworld()) : List.of(server.overworld(), there);
    }

    /** The world whose villages someone in {@code level} means: their own if it has any, or the old one. */
    public static ServerLevel world(ServerLevel level) { return worlds(level.getServer()).contains(level) ? level : level.getServer().overworld(); }

    // ------------------------------------------------------------------
    // Who belongs to it
    // ------------------------------------------------------------------

    /** Living villagers who belong to the village round {@code bell}. */
    public static List<Villager> members(ServerLevel level, BlockPos bell) {
        double reach = reach(level, bell) + 48;
        return level.getEntitiesOfClass(Villager.class, new AABB(bell).inflate(reach, 64, reach), v -> v.isAlive() && belongs(level, bell, v));
    }

    /** Near the bell, or living, working or meeting in the village (past {@link #RADIUS}, never another town's people). */
    public static boolean belongs(ServerLevel level, BlockPos bell, Villager v) {
        if (Villagers.inStasis(v)) return false;
        double nearest = v.blockPosition().distSqr(bell);
        if (nearest <= (long) RADIUS * RADIUS) return true;
        var brain = v.getBrain();
        for (var place : PLACES) {
            // Check before fetching: fetching a memory a brain doesn't register throws.
            if (!brain.hasMemoryValue(place)) continue;
            GlobalPos at = brain.getMemory(place).orElse(null);
            if (at != null && at.dimension() == level.dimension()) nearest = Math.min(nearest, at.pos().distSqr(bell));
        }
        if (nearest <= (long) RADIUS * RADIUS) return true;
        VillageMemory.Village town = VillageMemory.find(level, bell);
        if (town == null) return false;
        VillageMemory.Village home = Settlers.homeOf(level, v);
        if (home != null && home != town) return false;
        // One of its own, in a house just past its edge: still its own, and the town reaches out to them (measure).
        double reach = home == town ? town.reach + NEXT_DOOR : town.reach;
        return nearest <= reach * reach;
    }
}
