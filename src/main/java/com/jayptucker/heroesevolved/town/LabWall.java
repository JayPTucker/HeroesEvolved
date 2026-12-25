package com.jayptucker.heroesevolved.town;

import com.jayptucker.heroesevolved.structure.Blueprint;
import com.jayptucker.heroesevolved.village.VillageTickets;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * The stretch of Guynorman's kitchen wall that a later step of the story blows out (docs/agents/new-world.md, "The lab"): as it
 * was built, with a hole through it, or with the tarpaulin they hang over that. It is all above the lab's floor, so none of
 * it opens or shows what is underneath ({@link Downstairs}), which stays sealed whatever the wall is.
 */
public final class LabWall {
    /** The stretch, in the cells of the lab's drawing, both ends included. */
    static final int[] FROM = {4, 1, 30}, TO = {10, 5, 32};

    public enum State {
        WHOLE(null), HOLE("town/landmarks/lab_hole"), PATCHED("town/landmarks/lab_hole_patched");
        final @Nullable String drawing;
        State(@Nullable String drawing) { this.drawing = drawing; }
    }

    private LabWall() {}

    /** Makes the wall of the first town's lab {@code state}; false in a world without it, or while it isn't loaded. */
    public static boolean set(ServerLevel world, State state) {
        TownPlan plan = FirstTown.plan(world);
        TownPlan.Lot lab = plan == null ? null : plan.lot(TownPlan.LAB);
        if (lab == null) return false;
        Observatory.Dome dome = new Observatory.Dome(plan.origin(lab), plan.turn(lab));
        if (!VillageTickets.there(world, dome.cell(FROM[0], FROM[1], FROM[2]), dome.cell(TO[0], TO[1], TO[2]))) return false;
        // As it was built first, whatever it is now; then what is different.
        put(world, dome, "town/" + TownPlan.LAB.id(), 0, 0, 0);
        if (state.drawing != null) put(world, dome, state.drawing, FROM[0], FROM[1], FROM[2]);
        return true;
    }

    /** Shows {@code p} alone the wall as {@code state}, on their own screen; null, what is really there. */
    public static void show(net.minecraft.server.level.ServerPlayer p, @Nullable State state) {
        ServerLevel world = p.serverLevel();
        TownPlan plan = FirstTown.plan(world);
        TownPlan.Lot lab = plan == null ? null : plan.lot(TownPlan.LAB);
        if (lab == null) return;
        Observatory.Dome dome = new Observatory.Dome(plan.origin(lab), plan.turn(lab));
        java.util.Map<BlockPos, BlockState> cells = new java.util.HashMap<>();
        if (state != null && state.drawing != null) for (Blueprint.Cell cell : Blueprint.load(state.drawing).cells())
            cells.put(cell.offset(), cell.state() == null ? Blocks.AIR.defaultBlockState() : cell.state().rotate(dome.turn()));
        for (int x = FROM[0]; x <= TO[0]; x++) for (int y = FROM[1]; y <= TO[1]; y++) for (int z = FROM[2]; z <= TO[2]; z++) {
            BlockPos at = dome.cell(x, y, z);
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket(at, cells.getOrDefault(new BlockPos(x - FROM[0], y - FROM[1], z - FROM[2]), world.getBlockState(at))));
        }
    }

    private static void put(ServerLevel world, Observatory.Dome dome, String drawing, int dx, int dy, int dz) {
        for (Blueprint.Cell cell : Blueprint.load(drawing).cells()) {
            int x = cell.offset().getX() + dx, y = cell.offset().getY() + dy, z = cell.offset().getZ() + dz;
            if (x < FROM[0] || y < FROM[1] || z < FROM[2] || x > TO[0] || y > TO[1] || z > TO[2]) continue;
            BlockPos at = dome.cell(x, y, z);
            BlockState now = cell.state() == null ? Blocks.AIR.defaultBlockState() : cell.state().rotate(dome.turn());
            world.setBlock(at, now, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        // Outside the wall is the lot's own grass, which the drawing says nothing about: what hung or fell there is cleared first.
        if (dx == 0) for (int x = FROM[0]; x <= TO[0]; x++) for (int y = FROM[1]; y <= TO[1]; y++) {
            BlockPos at = dome.cell(x, y, TO[2]);
            if (!world.getBlockState(at).isAir()) world.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }
}
