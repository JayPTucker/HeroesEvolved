package com.jayptucker.heroesevolved.company;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

import static com.jayptucker.heroesevolved.company.CompanyGeometry.*;

/**
 * Where an agent can get down out of someone's sight and still come up to shoot at them. Only geometry over the blocks,
 * so the tactics ({@link RaidTactics}), the tests and a preview ask the same thing.
 *
 * <p>A spot is a block he can stand in whose crouched chest the threat's eyes can't see. If his standing eyes can (a
 * fence, a wall, a block and a slab: about chest high), he comes up where he is to shoot ({@code low}); if not (a wall
 * taller than he is), he steps to a neighbouring block that can see out ({@code peek}). A spot that hides his crouched
 * head too is better than one that hides only his chest (a one-block wall).</p>
 */
public final class Cover {
    private Cover() {}

    /** A place to crouch, where he comes out to shoot (itself, for a low wall), and whether it hides his head too. */
    public record Spot(BlockPos pos, BlockPos peek, boolean low, boolean whole) {
        public Vec3 at() { return Vec3.atBottomCenterOf(pos); }
        public Vec3 peekAt() { return Vec3.atBottomCenterOf(peek); }
    }

    /** Whether someone can stand at {@code pos}: a sturdy floor, two open blocks, no water. */
    public static boolean standable(Level level, BlockPos pos) {
        if (!level.hasChunkAt(pos) || !level.hasChunkAt(pos.below())) return false;
        BlockPos floor = pos.below();
        return level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP) && open(level, pos) && open(level, pos.above())
                && level.getFluidState(pos).isEmpty();
    }

    private static boolean open(Level level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    /** Whether a block stands between {@code eye} and the point {@code height} above {@code pos}'s floor. */
    public static boolean hidden(Level level, Vec3 eye, BlockPos pos, double height, @Nullable Entity looker) {
        Vec3 point = Vec3.atBottomCenterOf(pos).add(0, height, 0);
        var clip = new ClipContext(eye, point, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                looker != null ? net.minecraft.world.phys.shapes.CollisionContext.of(looker) : net.minecraft.world.phys.shapes.CollisionContext.empty());
        var hit = level.clip(clip);
        return hit.getType() == HitResult.Type.BLOCK && !hit.getBlockPos().equals(pos) && !hit.getBlockPos().equals(pos.above())
                && hit.getLocation().distanceToSqr(point) > .04;
    }

    /** Whether {@code spot} still hides a crouched man from {@code threat} (they haven't walked round it, or come too close). */
    public static boolean holds(Level level, Spot spot, LivingEntity threat) {
        Vec3 t = threat.position();
        double dx = t.x - (spot.pos.getX() + .5), dz = t.z - (spot.pos.getZ() + .5);
        if (dx * dx + dz * dz < (COVER_NEAR - 2) * (COVER_NEAR - 2)) return false;
        return hidden(level, threat.getEyePosition(), spot.pos, CROUCH_CHEST, threat);
    }

    /**
     * The best cover for {@code agent} against {@code threat}, or null: within {@link CompanyGeometry#COVER_SEARCH} of him,
     * between {@link CompanyGeometry#COVER_NEAR} and {@code reach} of the threat (best at {@code best}), not {@code taken}
     * by another of his squad. With {@code front} (the way the rest of his squad lies from the threat), he is the flanker,
     * and wants a spot round the side.
     */
    public static @Nullable Spot find(Level level, LivingEntity agent, LivingEntity threat, double reach, double best,
                                      Predicate<BlockPos> taken, @Nullable Vec3 front) {
        Vec3 eye = threat.getEyePosition(), t = threat.position();
        BlockPos home = agent.blockPosition();
        double far = Math.min(COVER_FAR, reach);
        record Candidate(BlockPos pos, double score) {}
        List<Candidate> near = new ArrayList<>();
        int s = COVER_SEARCH;
        for (int dx = -s; dx <= s; dx++) for (int dz = -s; dz <= s; dz++) {
            if (dx * dx + dz * dz > s * s) continue;
            for (int dy = -3; dy <= 3; dy++) {
                BlockPos pos = home.offset(dx, dy, dz);
                double hx = pos.getX() + .5 - t.x, hz = pos.getZ() + .5 - t.z, hd = Math.sqrt(hx * hx + hz * hz);
                if (hd < COVER_NEAR || hd > far || Math.abs(pos.getY() - t.y) > 6 || taken.test(pos) || !standable(level, pos)) continue;
                double score = Math.sqrt(dx * dx + dy * dy * 4 + dz * dz) + Math.abs(hd - best) * .6;
                if (front != null) score += (hx * front.x + hz * front.z) / hd * 5 + 5;
                near.add(new Candidate(pos, score));
            }
        }
        near.sort(Comparator.comparingDouble(Candidate::score));
        Spot found = null;
        double foundScore = Double.MAX_VALUE;
        int looked = 0;
        for (Candidate c : near) {
            if (c.score >= foundScore || ++looked > 80) break;
            if (!hidden(level, eye, c.pos, CROUCH_CHEST, threat)) continue;
            boolean whole = hidden(level, eye, c.pos, CROUCH_EYE + .1, threat);
            BlockPos peek = !hidden(level, eye, c.pos, STAND_EYE, threat) ? c.pos : null;
            if (peek == null) for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos n = c.pos.relative(d);
                if (standable(level, n) && !hidden(level, eye, n, STAND_EYE, threat)) { peek = n; break; }
            }
            if (peek == null) continue;
            double score = c.score + (whole ? 0 : 3) + (peek.equals(c.pos) ? 0 : .5);
            if (score < foundScore) {
                foundScore = score;
                found = new Spot(c.pos, peek, peek.equals(c.pos), whole);
            }
        }
        return found;
    }
}
