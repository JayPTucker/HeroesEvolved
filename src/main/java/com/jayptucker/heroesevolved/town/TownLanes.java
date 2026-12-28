package com.jayptucker.heroesevolved.town;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.radio.BandChatter;
import com.jayptucker.heroesevolved.village.Growth;
import com.jayptucker.heroesevolved.village.PlayerBuilt;
import com.jayptucker.heroesevolved.village.PlayerHomes;
import com.jayptucker.heroesevolved.village.Rebuild;
import com.jayptucker.heroesevolved.village.VillageMemory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * How a generated town gets bigger than it was made (docs/agents/new-world.md, "Towns"): when every lot it was laid out with
 * has been built on, its people lay a new lane off one of its side streets, with empty lots along both sides
 * ({@link TownPlan#grown}). It takes them two days like any building of theirs ({@code village/Rebuild}). The plan with the
 * lanes in it is kept here, and {@link TownStructure#planAt} answers with it from then on.
 */
public final class TownLanes extends SavedData {
    private static final Factory<TownLanes> FACTORY = new Factory<>(TownLanes::new, TownLanes::load);
    private static final String NAME = HeroesEvolved.MOD_ID + "_town_lanes";
    /** The towns that have laid any, by their middle. */
    private final Map<Long, TownPlan> grown = new HashMap<>();

    /** The town generated to {@code built} as it is now. */
    static TownPlan now(ServerLevel level, TownPlan built) {
        TownLanes data = level.getDataStorage().get(FACTORY, NAME);
        return data == null ? built : data.grown.getOrDefault(built.centre.asLong(), built);
    }

    /**
     * Has the town whose bell is {@code bell} start on a new lane. Null if there is no town there, it is laying one already,
     * or there is no open land for one near enough to be loaded.
     */
    public static @Nullable Rebuild.Site lay(ServerLevel level, BlockPos bell) {
        TownPlan plan = TownStructure.planAt(level, bell);
        if (plan == null || Rebuild.laying(level, bell) != null) return null;
        TownPlan.Land land = land(level);
        TownPlan next = plan.grown(land);
        if (next == null) return null;
        TownPlan.Street lane = next.streets.getLast();
        Map<BlockPos, BlockState> work = TownGround.lane(level, plan, next, lane, land);
        // Eight blocks of it at a time, outward from the town: cleared from the top, then laid from the bottom.
        List<BlockPos> order = new ArrayList<>(work.keySet());
        order.sort(Comparator.<BlockPos>comparingInt(at -> {
            BlockPos in = next.in(at.getX(), at.getZ());
            return Math.floorDiv(lane.along(in.getX(), in.getZ()) * lane.way(), TownPlan.NODE);
        }).thenComparingInt(at -> work.get(at).isAir() ? -at.getY() : 10_000 + at.getY()));
        TownPlan.Rect r = lane.rect();
        BlockPos middle = next.at(r.midU(), r.midV()).atY(lane.height((lane.from() + lane.to()) >> 1) / 2);
        TownLanes data = level.getDataStorage().computeIfAbsent(FACTORY, NAME);
        data.grown.put(plan.centre.asLong(), next);
        data.setDirty();
        HeroesEvolved.LOGGER.info("The town at {} will lay a lane of {} blocks with {} lots at {}", bell.toShortString(), lane.heights.length, next.lots.size() - plan.lots.size(), middle.toShortString());
        return Rebuild.street(level, bell, middle, order, order.stream().map(work::get).toList());
    }

    /** For the admin console: starts the town at {@code at} on a lane, and says how that went. */
    public static String layNear(ServerLevel level, BlockPos at) {
        VillageMemory.Village v = VillageMemory.near(level, at);
        if (v == null || TownStructure.planAt(level, v.bell()) == null) return "No town of the new world here.";
        return lay(level, v.bell()) != null ? v.name() + " has started on a new lane."
                : v.name() + " can't lay a lane now: it is laying one already, or has no open, loaded land for one.";
    }

    /** The lane is down: its name goes up at the corner and word gets round. */
    public static void laid(ServerLevel level, BlockPos bell) {
        TownPlan plan = TownStructure.planAt(level, bell);
        if (plan == null) return;
        TownGround.name(level, plan, plan.streets.getLast());
        String name = VillageMemory.of(level, bell).name();
        BandChatter.news(level, bell, name + "'s laid a new street. Plenty of room on it, if you know anyone looking.", 24_000);
        for (var p : level.players())
            if (p.blockPosition().distSqr(bell) <= 160 * 160)
                p.sendSystemMessage(net.minecraft.network.chat.Component.literal(name + " has laid a new street, with room for more homes.").withStyle(net.minecraft.ChatFormatting.GREEN));
    }

    /** The land as it stands: water where it isn't loaded, and open where it is wild ground nobody has built on. */
    static TownPlan.Land land(ServerLevel level) {
        return new TownPlan.Land() {
            @Override public int at(int x, int z) {
                BlockPos column = new BlockPos(x, 0, z);
                if (!level.hasChunkAt(column)) return WATER;
                BlockPos ground = Growth.surface(level, column);
                return level.getFluidState(ground).isEmpty() && level.getFluidState(ground.above()).isEmpty() ? ground.getY() + 1 : WATER;
            }
            @Override public boolean open(BoundingBox box) {
                for (int x = box.minX(); x <= box.maxX(); x++)
                    for (int z = box.minZ(); z <= box.maxZ(); z++) {
                        BlockPos column = new BlockPos(x, 0, z);
                        if (!level.hasChunkAt(column)) return false;
                        BlockPos ground = Growth.surface(level, column);
                        if (!Growth.natural(level.getBlockState(ground)) || !level.getFluidState(ground.above()).isEmpty()) return false;
                        for (int y = ground.getY() - 1, top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z); y <= top; y++) if (PlayerBuilt.is(level, column.atY(y))) return false;
                    }
                // Nor at anybody's door: a street and its lots keep as far from a home as a village's houses do.
                return !PlayerHomes.round(level, box, PlayerHomes.BESIDE).beside(box.minX(), box.minZ(), box.maxX(), box.maxZ(), PlayerHomes.BESIDE);
            }
        };
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag towns = new ListTag();
        grown.values().forEach(p -> towns.add(p.save()));
        tag.put("towns", towns);
        return tag;
    }

    private static TownLanes load(CompoundTag tag, HolderLookup.Provider registries) {
        TownLanes data = new TownLanes();
        for (Tag t : tag.getList("towns", Tag.TAG_COMPOUND)) { TownPlan p = TownPlan.load((CompoundTag) t); data.grown.put(p.centre.asLong(), p); }
        return data;
    }

    /** Forgets the lanes of the town at {@code bell} (tests). */
    static void forget(ServerLevel level, TownPlan plan) {
        TownLanes data = level.getDataStorage().get(FACTORY, NAME);
        if (data != null && data.grown.remove(plan.centre.asLong()) != null) data.setDirty();
    }
}
