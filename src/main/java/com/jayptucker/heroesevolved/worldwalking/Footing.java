package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.speed.SpeedService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.NodeEvaluator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The one net under everything this power does to where a body is: a walk in the old land ({@link Walk}), a step, a seam, a
 * door, an exile. Room for a body is only half of a good place: open air is all there is under a world, over a hole in the
 * End and beside the last island, so something has to be <em>under</em> it too. Ask here, and never of the room alone.
 *
 * <p>It is only for where the power puts them. Whoever jumps into the void still falls into it.
 */
public final class Footing {
    /** How far round a place another is looked for: sideways, down and up. */
    private static final int WIDE = 6, DOWN = 8, UP = 24;

    /** The first thing under a body: how high its top is, and whether it burns whoever comes down on it (lava, magma, a fire). */
    record Floor(double y, boolean burns) {}

    private Footing() {}

    /**
     * What {@code body}, a box, would come down on in {@code level}, or null if there is nothing under it but the void. Where
     * the ground isn't loaded nobody can say, and it is taken to be there.
     */
    static @Nullable Floor under(ServerLevel level, AABB body) {
        double in = Math.min(.05, body.getXsize() / 4);
        Floor best = null;
        boolean burns = false;
        for (int i = 0; i < 5; i++) {
            double x = i == 4 ? body.getCenter().x : (i & 1) == 0 ? body.minX + in : body.maxX - in, z = i == 4 ? body.getCenter().z : i < 2 ? body.minZ + in : body.maxZ - in;
            Floor here = under(level, x, body.minY, z);
            if (here == null) continue;
            burns |= here.burns;
            if (best == null || here.y > best.y) best = here;
        }
        return best == null ? null : new Floor(best.y, burns);
    }
    private static @Nullable Floor under(ServerLevel level, double x, double feet, double z) {
        int bx = BlockPos.containing(x, 0, 0).getX(), bz = BlockPos.containing(0, 0, z).getZ(), bottom = level.getMinBuildHeight();
        LevelChunk chunk = level.getChunkSource().getChunkNow(bx >> 4, bz >> 4);
        if (chunk == null) return new Floor(feet, false);
        // A column with nothing in it at all is the End between two islands: no need to look down it.
        if (chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, bx & 15, bz & 15) < bottom) return null;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(bx, 0, bz);
        for (int y = Math.min((int) Math.floor(feet + 1e-4), level.getMaxBuildHeight() - 1); y >= bottom; y--) {
            BlockState state = chunk.getBlockState(at.setY(y));
            if (state.isAir()) continue;
            boolean burns = NodeEvaluator.isBurningBlock(state) || state.getFluidState().is(FluidTags.LAVA) || state.is(Blocks.CACTUS);
            if (!state.getFluidState().isEmpty()) return new Floor(y + 1, burns);
            var shape = state.getCollisionShape(level, at);
            if (!shape.isEmpty()) return new Floor(y + shape.max(net.minecraft.core.Direction.Axis.Y), burns);
            // A fire has no shape of its own.
            if (burns) return new Floor(y, true);
        }
        return null;
    }
    private static AABB box(Entity body, Vec3 at) { return body.getBoundingBox().move(at.subtract(body.position())); }
    static @Nullable Floor under(Entity body, Vec3 at) { return body.level() instanceof ServerLevel level ? under(level, box(body, at)) : null; }

    /** Whether the power may put {@code body} at {@code at}: there is room, and something under it. One that is over the void already, by its own doing, may be moved about over it. */
    static boolean good(Entity body, Vec3 at) { return SpeedService.safe(body, at) && (under(body, at) != null || under(body, body.position()) == null); }

    /**
     * How much of the way from {@code from} to {@code to} (all of it open) a step may take: all of it, across whatever gap,
     * unless it would end over the void. Then it stops a little short of the edge.
     */
    static Vec3 along(Entity body, Vec3 from, Vec3 to) {
        if (under(body, to) != null || under(body, from) == null) return to;
        double far = from.distanceTo(to);
        for (double d = far; d > 0; d -= .25) if (under(body, from.lerp(to, d / far)) != null) {
            // A body that has just stepped slides on a little.
            Vec3 back = from.lerp(to, Math.max(0, d - .6) / far);
            return under(body, back) != null ? back : from;
        }
        return from;
    }

    /** Somewhere to be left standing: room, and ground or water under it. */
    static boolean stands(Entity body, Vec3 at) {
        if (!SpeedService.safe(body, at)) return false;
        Floor floor = under(body, at);
        return floor != null && !floor.burns;
    }

    /**
     * And nothing to drift off into: a body is still moving as it is let go of, and the further it has to fall the further
     * it is carried. One corner over a ledge high above a lake of lava is standing room, and they came down in the lava.
     */
    private static boolean roomy(ServerLevel level, AABB body) {
        Floor floor = under(level, body);
        if (floor == null || floor.burns) return false;
        double drop = body.minY - floor.y, wide = drop < 1 ? .7 : Math.min(6, 1 + 1.4 * Math.sqrt(drop));
        int n = (int) Math.ceil(wide);
        for (int i = -n; i <= n; i++) for (int j = -n; j <= n; j++) {
            Floor by = under(level, body.getCenter().x + i * wide / n, body.minY, body.getCenter().z + j * wide / n);
            if (by == null || by.burns) return false;
        }
        return true;
    }

    /** The same, for a body that is walking in the old land: to them this world's blocks are nothing, so it is asked without them. */
    static boolean stands(ServerLevel level, AABB body) {
        Floor floor = under(level, body);
        return floor != null && !floor.burns && level.noCollision(body);
    }

    /**
     * The nearest place to {@code wish} where {@code body} can be left: there, if it will do, or as near as may be, up more
     * readily than down. Null if there is none near. No pocket deep in the ground counts, nor the top of a world's roof:
     * there is room in both and no way out of either.
     */
    static @Nullable Vec3 near(Entity body, Vec3 wish) {
        Vec3 at = near(body, wish, true);
        return at != null ? at : near(body, wish, false);
    }
    /** {@code clear}: with nothing to drift off into either. Whoever has their feet on a narrow way over the void is moved a few blocks for that and no more. */
    private static @Nullable Vec3 near(Entity body, Vec3 wish, boolean clear) {
        if (!(body.level() instanceof ServerLevel level) || !Double.isFinite(wish.lengthSqr())) return null;
        boolean stands = stands(body, wish);
        if (stands && (!clear || roomy(level, box(body, wish)))) return wish;
        boolean down = stands && wish.y - under(body, wish).y < 1;
        int roof = level.dimensionType().hasCeiling() ? level.getMinBuildHeight() + level.dimensionType().logicalHeight() : Integer.MAX_VALUE;
        Vec3 best = down ? wish : null;
        double least = down ? 9.5 : Double.MAX_VALUE;
        for (int y = -DOWN; y <= UP; y++) for (int x = -WIDE; x <= WIDE; x++) for (int z = -WIDE; z <= WIDE; z++) {
            double d = x * x + z * z + y * y * (y < 0 ? 2 : 1);
            if (d >= least) continue;
            Vec3 at = new Vec3(Math.floor(wish.x) + .5 + x, Math.floor(wish.y) + y + .001, Math.floor(wish.z) + .5 + z);
            if (at.y < roof && stands(body, at) && !OldLand.deep(level, at) && (!clear || roomy(level, box(body, at)))) { best = at; least = d; }
        }
        return best;
    }

    /** Where {@code body} comes back to: {@code wish} or near it; failing that {@code from}, where they went in, or near that. */
    static Vec3 back(Entity body, Vec3 wish, @Nullable Vec3 from) {
        // They may have come a long way from it.
        if (from != null) body.level().getChunkAt(BlockPos.containing(from));
        for (boolean clear : new boolean[]{true, false}) for (Vec3 by : from == null ? new Vec3[]{wish} : new Vec3[]{wish, from}) {
            Vec3 at = near(body, by, clear);
            if (at != null) return at;
        }
        return from == null ? wish : from;
    }
}
