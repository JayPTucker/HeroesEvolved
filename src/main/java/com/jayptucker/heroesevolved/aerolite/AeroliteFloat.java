package com.jayptucker.heroesevolved.aerolite;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Aerolite falls up. Raw Aerolite, its ingot and its block, dropped, rise and hover {@link #HOVER} blocks over whatever
 * is under them (ground, a slab, the top of water or lava), bobbing slowly, and are picked up as usual. Over a lift they
 * ride it to its top like anything else.
 *
 * <p>It never drifts off: the height it wants is always measured from the ground found below it within
 * {@link #SEARCH} blocks, and with nothing under it that close (a drop off a cliff, the void) it simply falls until there
 * is. Its sideways drift is damped, so a thrown piece settles within a few blocks. The item entity's own gravity is
 * switched off ({@code setNoGravity}, synced) and this sets its climb each tick, on the server and on each client alike,
 * from {@link AeroliteMaterialItem#onEntityItemUpdate}.</p>
 */
public final class AeroliteFloat {
    /** How high a piece hovers over the ground, and how far down it looks for ground. */
    public static final double HOVER = 1.5;
    public static final int SEARCH = 24;
    /** The slow bob on top of the item renderer's own: its height and its pace (radians a tick). */
    public static final double BOB = 0.12, BOB_PACE = 0.06;
    /** The fastest it rises or settles, and how much of the way to that each tick closes. */
    public static final double RISE = 0.15, SETTLE = 0.3, EASE = 0.25;
    /** Plain gravity for an item with nothing under it (vanilla's item gravity). */
    public static final double FALL = 0.04;
    /** Sideways drift kept each tick while it floats. */
    public static final double DRAG = 0.9;

    private AeroliteFloat() {}

    /** Whether a dropped stack of this floats: Raw Aerolite, the ingot and the block. */
    public static boolean floats(ItemStack stack) {
        return stack.getItem() instanceof AeroliteMaterialItem || stack.getItem() instanceof AeroliteMaterialItem.Block;
    }

    /** One tick of floating, before vanilla's own item tick moves it. */
    public static void hover(ItemEntity item) {
        if (!item.isNoGravity()) item.setNoGravity(true);
        Level level = item.level();
        Vec3 v = item.getDeltaMovement();
        double target = AeroliteLift.top(level, item.getX(), item.getY(), item.getZ());
        if (Double.isNaN(target)) {
            double ground = ground(level, item.getX(), item.getY(), item.getZ());
            if (Double.isNaN(ground)) {
                // Nothing under it close enough: it falls like any item until there is.
                item.setDeltaMovement(v.x, v.y - FALL, v.z);
                return;
            }
            target = ground + HOVER + BOB * Math.sin(item.getAge() * BOB_PACE + item.bobOffs);
        }
        double wanted = Mth.clamp((target - item.getY()) * SETTLE, -2 * RISE, RISE);
        // Vanilla multiplies the motion by 0.98 after the move; undo that to find last tick's real speed, then ease.
        double moved = v.y / 0.98;
        double climb = moved + (wanted - moved) * EASE;
        item.setDeltaMovement(v.x * DRAG, climb, v.z * DRAG);
    }

    /**
     * The top of whatever is under {@code (x, y, z)}: the first block down that something rests on (its collision
     * shape's top) or the surface of a fluid, within {@link #SEARCH} blocks; NaN if there is nothing that close.
     */
    public static double ground(Level level, double x, double y, double z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(Mth.floor(x), Mth.floor(y), Mth.floor(z));
        int floor = level.getMinBuildHeight();
        for (int i = 0; i <= SEARCH && pos.getY() >= floor; i++, pos.move(Direction.DOWN)) {
            if (!level.hasChunkAt(pos)) return Double.NaN;
            BlockState state = level.getBlockState(pos);
            FluidState fluid = state.getFluidState();
            if (!fluid.isEmpty()) return pos.getY() + fluid.getHeight(level, pos);
            VoxelShape shape = state.getCollisionShape(level, pos);
            if (!shape.isEmpty()) return pos.getY() + shape.max(Direction.Axis.Y);
        }
        return Double.NaN;
    }
}
