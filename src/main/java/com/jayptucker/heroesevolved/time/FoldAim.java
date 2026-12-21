package com.jayptucker.heroesevolved.time;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Fold Space's aim at a ledge overhead. From below, a ledge's top can't be seen, only its lip, one block high: a crosshair
 * a hair over it met nothing at all, and the fold went on to its full range, hundreds of blocks into the sky; a hair
 * under it, the fold stopped in the air beside the wall (the user, December 21, 2026, at the End's obsidian towers). So
 * looking up, with nothing to stand on under the crosshair, the fold lands on the ledge whose lip is nearest it, if one is
 * close enough. Aimed well clear of any ledge it still folds into open air.
 */
public final class FoldAim {
    /** How far off the crosshair a lip may be: this many degrees, never under {@code LEAST} blocks nor past {@code MOST}. */
    public static final double DEGREES = 5, LEAST = 1.5, MOST = 6;
    /** Looking up at least this far (degrees). Level or down, tops can be seen and the plain aim answers. */
    public static final float LOOK_UP = 12;

    private FoldAim() {}

    public static double tolerance(double distance) { return Mth.clamp(distance * Math.tan(Math.toRadians(DEGREES)), LEAST, MOST); }

    /** Where the ledge nearest {@code p}'s crosshair would have them stand, within {@code reach} along their aim, or null. */
    public static Vec3 ledge(ServerPlayer p, double reach) {
        if (p.getXRot() > -LOOK_UP) return null;
        ServerLevel level = p.serverLevel();
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle().normalize(), best = null;
        double nearest = Double.MAX_VALUE;
        LongOpenHashSet seen = new LongOpenHashSet();
        for (double d = 2; d <= reach; d++) {
            Vec3 at = eye.add(look.scale(d));
            double r = tolerance(d);
            BlockPos low = BlockPos.containing(at.x - r, at.y - r - 1, at.z - r), high = BlockPos.containing(at.x + r, at.y + r, at.z + r);
            if (empty(level, low, high)) continue;
            for (BlockPos pos : BlockPos.betweenClosed(low, high)) {
                // Above where they stand, and each block weighed once.
                if (pos.getY() < p.getY() + 1 || !seen.add(pos.asLong()) || !level.hasChunkAt(pos)) continue;
                BlockState state = level.getBlockState(pos);
                if (state.isAir() || !holds(level, pos, state)) continue;
                Vec3 lip = lip(eye, pos);
                double along = lip.subtract(eye).dot(look);
                if (along < 2 || along > reach) continue;
                double off = lip.distanceTo(eye.add(look.scale(along)));
                if (off > tolerance(along) || off / along >= nearest - 1e-6) continue;
                Vec3 stand = Vec3.atBottomCenterOf(pos.above());
                if (!SpaceTimeService.safe(p, stand) || level.clip(new ClipContext(eye, lip, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() != HitResult.Type.MISS) continue;
                nearest = off / along;
                best = stand;
            }
        }
        return best;
    }

    /** Whether someone can stand on it: a sturdy top, or bars (two of the End's towers are caged in them). */
    private static boolean holds(ServerLevel level, BlockPos pos, BlockState state) {
        return state.isFaceSturdy(level, pos, Direction.UP) || state.getBlock() instanceof IronBarsBlock;
    }

    /** The nearest point of its top edge, a hair up and out toward the eye, so a clear line to it touches nothing. */
    private static Vec3 lip(Vec3 eye, BlockPos pos) {
        Vec3 edge = new Vec3(Mth.clamp(eye.x, pos.getX(), pos.getX() + 1), pos.getY() + 1, Mth.clamp(eye.z, pos.getZ(), pos.getZ() + 1));
        Vec3 out = eye.subtract(edge).multiply(1, 0, 1);
        return edge.add(out.lengthSqr() < 1e-6 ? Vec3.ZERO : out.normalize().scale(.05)).add(0, .05, 0);
    }

    /** Nothing but air in the chunk sections this box touches: most of a long look into the sky, passed over at once. */
    private static boolean empty(ServerLevel level, BlockPos low, BlockPos high) {
        int bottom = Math.max(low.getY(), level.getMinBuildHeight()), top = Math.min(high.getY(), level.getMaxBuildHeight() - 1);
        if (bottom > top) return true;
        for (int x = SectionPos.blockToSectionCoord(low.getX()); x <= SectionPos.blockToSectionCoord(high.getX()); x++)
            for (int z = SectionPos.blockToSectionCoord(low.getZ()); z <= SectionPos.blockToSectionCoord(high.getZ()); z++) {
                if (!level.hasChunk(x, z)) continue;
                var chunk = level.getChunk(x, z);
                for (int y = bottom >> 4; y <= top >> 4; y++) if (!chunk.getSection(chunk.getSectionIndexFromSectionY(y)).hasOnlyAir()) return false;
            }
        return true;
    }
}
