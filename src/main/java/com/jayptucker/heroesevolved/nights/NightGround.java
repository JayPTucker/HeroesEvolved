package com.jayptucker.heroesevolved.nights;

import com.jayptucker.heroesevolved.dungeon.Dungeons;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

/** Where somebody very tall can stand at night: open ground under the sky, out of any town, by the trees if there are any. */
public final class NightGround {
    /** How far above or below the people it is for the ground may lie. */
    private static final int CLIMB = 14;
    /** How deep under the open ground a group is out of reach: nothing comes down a mine for them. */
    static final int DEEP = 12;

    private NightGround() {}

    /** The top of {@code under} a body can stand on, 0 to 1, or -1: farmland and paths are a little low, and still ground. */
    public static double top(ServerLevel world, BlockPos under) {
        BlockState state = world.getBlockState(under);
        if (state.isFaceSturdy(world, under, Direction.UP)) return 1;
        var shape = state.getCollisionShape(world, under, CollisionContext.empty());
        double top = shape.isEmpty() ? 0 : shape.max(Direction.Axis.Y);
        return top > .9 && top <= 1 && shape.min(Direction.Axis.X) <= 0 && shape.max(Direction.Axis.X) >= 1 ? top : -1;
    }

    /** The open ground at {@code x}, {@code z}, if one of them has room there and it is within reach of {@code level}; or null. */
    public static @Nullable Vec3 at(ServerLevel world, double x, double z, double level) {
        BlockPos column = BlockPos.containing(x, 0, z);
        if (!world.hasChunkAt(column)) return null;
        BlockPos under = new BlockPos(column.getX(), world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ()) - 1, column.getZ());
        double top = top(world, under);
        if (top < 0 || Math.abs(under.getY() + 1 - level) > CLIMB || !world.getFluidState(under.above()).isEmpty() || world.getBlockState(under).is(BlockTags.LOGS)) return null;
        Vec3 to = new Vec3(under.getX() + .5, under.getY() + top, under.getZ() + .5);
        if (!world.noCollision(new AABB(to, to).inflate(.45, 0, .45).expandTowards(0, 2.9, 0).move(0, .02, 0))) return null;
        return Nights.sheltered(world, under.above()) || Dungeons.at(world, to) != null ? null : to;
    }

    /** Whether a group at {@code at} is so far down that nothing up here would find them. */
    static boolean deep(ServerLevel world, BlockPos at) {
        return world.hasChunkAt(at) && !world.canSeeSky(at) && world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()) - at.getY() > DEEP;
    }

    /** How much of a wood it stands in, 0 to 1. */
    static double trees(ServerLevel world, Vec3 at) {
        BlockPos foot = BlockPos.containing(at);
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(foot.offset(-3, 1, -3), foot.offset(3, 4, 3))) {
            BlockState s = world.getBlockState(p);
            if (s.is(BlockTags.LOGS)) n += 3; else if (s.is(BlockTags.LEAVES)) n++;
        }
        return Math.min(1, n / 12.0);
    }

    /** Whether nothing solid lies between the two. */
    static boolean clear(ServerLevel world, Vec3 from, Vec3 to) {
        return world.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty())).getType() == HitResult.Type.MISS;
    }

    /**
     * Up to {@code count} places on one side of {@code centre}, {@code near} to {@code far} blocks off and no wider apart than
     * {@code arc} degrees, along the trees where there are any. Empty if there is nowhere.
     */
    public static List<Vec3> side(ServerLevel world, Vec3 centre, int count, double near, double far, float arc, Predicate<Vec3> may) {
        RandomSource random = world.random;
        List<Vec3> best = List.of();
        double worth = 0;
        float first = random.nextFloat() * 360;
        for (int side = 0; side < 3; side++) {
            float heading = first + side * 120;
            record Spot(Vec3 at, double worth) {}
            List<Spot> spots = new ArrayList<>();
            for (int i = 0; i < 30; i++) {
                double a = Math.toRadians(heading + (random.nextFloat() - .5F) * arc), d = Mth.lerp(random.nextDouble(), near, far);
                Vec3 at = at(world, centre.x + Math.cos(a) * d, centre.z + Math.sin(a) * d, centre.y);
                if (at != null && may.test(at)) spots.add(new Spot(at, .3 + trees(world, at) + random.nextDouble() * .2));
            }
            spots.sort(Comparator.comparingDouble(Spot::worth).reversed());
            List<Vec3> chosen = new ArrayList<>();
            double sum = 0;
            for (Spot s : spots) {
                if (chosen.size() >= count) break;
                if (chosen.stream().anyMatch(o -> o.distanceToSqr(s.at) < 3.4 * 3.4)) continue;
                chosen.add(s.at);
                sum += s.worth;
            }
            if (sum > worth) { worth = sum; best = chosen; }
        }
        return best;
    }

    /** The open ground nearest {@code from} that is outside whatever town it is in: past the last lamp. Null if there is none in reach. */
    static @Nullable Vec3 edge(ServerLevel world, Vec3 from) {
        Vec3 best = null;
        double nearest = Double.MAX_VALUE;
        for (int i = 0; i < 24; i++) {
            double a = Math.PI * 2 * i / 24;
            for (double d = 8; d <= 150 && d < nearest; d += 4) {
                double x = from.x + Math.cos(a) * d, z = from.z + Math.sin(a) * d;
                BlockPos column = BlockPos.containing(x, from.y, z);
                if (!world.hasChunkAt(column)) break;
                if (Nights.sheltered(world, column)) continue;
                Vec3 at = at(world, x + Math.cos(a) * 3, z + Math.sin(a) * 3, from.y);
                if (at == null) continue;
                best = at;
                nearest = d;
            }
        }
        return best;
    }
}
