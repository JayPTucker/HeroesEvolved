package com.jayptucker.heroesevolved.town;

import com.jayptucker.heroesevolved.structure.Finder;
import com.jayptucker.heroesevolved.village.Villages;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Rotation;
import org.jetbrains.annotations.Nullable;

/**
 * A town's observatory, if it is one of those that have one: about one in three ({@code TownPlan.LANDMARKS}), and always the
 * first town ({@link FirstTown}), whose observatory is Guynorman's lab: the same dome to the block, with the rooms he and
 * Lily live in behind it. He works in one or the other ({@code turning/Neighbour}).
 */
public final class Observatory {
    static final String ID = "landmarks/observatory";
    /** How many regions out a search looks: a town is a region or so apart, and one in three has a dome. */
    private static final int RINGS = 5;

    /** Where its drawing starts, and which way it is turned. */
    public record Dome(BlockPos origin, Rotation turn) {
        /** A cell of the drawing ({@code tools/generate-town-buildings.py}, {@code observatory}; layer 1 is where people stand), in the world. */
        public BlockPos cell(int x, int y, int z) { return origin.offset(new BlockPos(x, y, z).rotate(turn)); }
    }

    private Observatory() {}

    public static @Nullable Dome in(@Nullable TownPlan plan) {
        if (plan != null) for (TownPlan.Lot lot : plan.lots())
            if (lot.design() != null && (lot.design() == TownPlan.LAB || lot.design().id().equals(ID))) return new Dome(plan.origin(lot), plan.turn(lot));
        return null;
    }

    /** The observatory of the town generated round {@code bell}, or null. */
    public static @Nullable Dome in(ServerLevel level, BlockPos bell) { return in(TownStructure.planAt(level, bell)); }

    /**
     * The bell of the town {@code at} is in, if that town has an observatory; else null. A village is remembered only once
     * somebody comes near its bell, and an observatory can stand further off than that.
     */
    public static @Nullable BlockPos bell(ServerLevel level, BlockPos at) {
        TownPlan plan = TownStructure.planAt(level, at);
        if (in(plan) == null) return null;
        BlockPos green = plan.bell().atY(plan.lots().getFirst().ground() + 2);
        return level.hasChunkAt(green) && Villages.hasBell(level, green) ? Villages.bell(level, green) : null;
    }

    /** The nearest town with one, wherever it is: slow (it works out towns nobody has seen), so its answer is kept ({@code turning/TurningData}). */
    public static @Nullable Dome nearest(ServerLevel level, BlockPos near) {
        var start = Finder.nearest(level, TownStructure.TOWN, near, RINGS, s -> in(TownGround.plan(s)) != null);
        return start == null ? null : in(TownGround.plan(start));
    }
}
