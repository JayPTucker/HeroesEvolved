package com.jayptucker.heroesevolved.assembly;

import com.jayptucker.heroesevolved.newpower.Press;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;

/**
 * Where a piece would go if the key were let go of now, and what it would make: what the thin lines show, and what {@link Works#put}
 * then does. One question, asked once, so the ghost is never wrong.
 *
 * @param with the thing of theirs it would lock with, or null
 * @param built it would stand on something else they've built (a bridge, a stair), and take that for its plate
 */
record Fit(BitKind kind, Vec3 at, float yaw, boolean flat, boolean hung, int wide, List<BlockPos> cells, @Nullable Work with, boolean built) {
    MachineKind makes() { return with != null ? with.machine() ? with.kind() : MachineKind.of(with.bits.getFirst(), kind) : built ? MachineKind.of(BitKind.PLATE, kind) : null; }
    /** It would be the third, and have it do it twice. */
    boolean third() { return with != null && with.machine(); }
    int costs() { return cells.isEmpty() ? Matter.PIECE : cells.size(); }

    static Fit look(ServerPlayer p, BitKind kind, Press how, int wide) { return kind == BitKind.PLATE ? plate(p, how, wide) : point(p, kind, how); }

    private static BlockHitResult aim(ServerPlayer p) {
        Vec3 eye = p.getEyePosition();
        return p.serverLevel().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(AssemblyGeometry.REACH)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
    }

    // ---- A plate, on the blocks' own grid
    private static Fit plate(ServerPlayer p, Press how, int wide) {
        ServerLevel level = p.serverLevel();
        Direction facing = p.getDirection();
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle(), feet = p.position();
        // Looked straight at, it goes on that.
        Work aimed = how == Press.TAP ? Works.aimed(p, AssemblyGeometry.REACH, w -> w.takes(BitKind.PLATE)) : null;
        if (aimed != null) return new Fit(BitKind.PLATE, aimed.at, p.getYRot(), false, aimed.hung, 1, List.of(), aimed, false);
        BlockHitResult hit = aim(p);
        boolean flat = how == Press.AIR || how == Press.SPRINT || how == Press.TAP && p.getXRot() > AssemblyGeometry.FLAT_PITCH;
        BlockPos base;
        BlockPos under = BlockPos.containing(feet.x, feet.y - .5, feet.z);
        if (how == Press.DODGE) {
            LivingEntity foe = AssemblyMoves.attacker(p, 6);
            Vec3 to = foe == null ? AssemblyMoves.forward(p) : foe.position().subtract(feet).multiply(1, 0, 1);
            to = to.lengthSqr() < 1e-4 ? AssemblyMoves.forward(p) : to.normalize();
            facing = Direction.getNearest(to.x, 0, to.z);
            base = middled(feet.add(to.scale(1.35)).add(0, .1, 0), facing, false, wide);
        } else if (how == Press.AIR || flat && how == Press.TAP && p.getXRot() >= AssemblyGeometry.UNDER_PITCH) base = middled(new Vec3(feet.x, under.getY() + .1, feet.z), facing, true, wide);
        else if (how == Press.SPRINT) base = middled(feet.add(AssemblyMoves.forward(p).scale(2.6)).add(0, .1, 0), facing, true, wide);
        else if (flat) {
            // Over a drop it's the step you take next; on solid ground it lies on top.
            BlockPos ahead = under.relative(facing, 2);
            base = middled(Vec3.atBottomCenterOf(level.getBlockState(ahead).getCollisionShape(level, ahead).isEmpty() ? ahead : ahead.above()).add(0, .1, 0), facing, true, wide);
        } else {
            Vec3 there = hit.getType() == HitResult.Type.BLOCK ? hit.getLocation().add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(.02)) : down(p, eye.add(look.scale(AssemblyGeometry.AIR)), how, -1);
            if (hit.getType() == HitResult.Type.BLOCK && hit.getDirection() == Direction.DOWN) there = there.subtract(0, 1, 0);
            base = middled(there, facing, false, wide);
        }
        List<BlockPos> cells = AssemblyGeometry.plate(base, facing, flat, wide);
        Work with = how == Press.AIR || how == Press.SPRINT ? null : touching(p, cells);
        Vec3 foot = AssemblyGeometry.foot(cells);
        BlockPos below = BlockPos.containing(foot.x, foot.y - .1, foot.z);
        return new Fit(BitKind.PLATE, foot, facing.toYRot(), flat, level.getBlockState(below).getCollisionShape(level, below).isEmpty(), wide, cells, with, false);
    }
    /** The lowest cell that puts a plate's middle nearest {@code at}. */
    private static BlockPos middled(Vec3 at, Direction facing, boolean flat, int wide) {
        BlockPos there = BlockPos.containing(at), best = there;
        double nearest = 1e9;
        for (int side = -1; side <= 1; side++) for (int far = flat ? -1 : 0; far <= 0; far++) {
            BlockPos base = there.relative(facing.getClockWise(), side).relative(facing, far);
            Vec3 foot = AssemblyGeometry.foot(AssemblyGeometry.plate(base, facing, flat, wide));
            double off = foot.subtract(at).multiply(1, 0, 1).lengthSqr() + (side == 0 && far == 0 ? -1e-3 : 0);
            if (off < nearest) { nearest = off; best = base; }
        }
        return best;
    }

    // ---- Anything else, which stands where it's put
    private static Fit point(ServerPlayer p, BitKind kind, Press how) {
        ServerLevel level = p.serverLevel();
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        float yaw = p.getYRot();
        if (how == Press.DODGE) {
            LivingEntity foe = AssemblyMoves.attacker(p, 6);
            Vec3 at = foe == null ? p.position().add(AssemblyMoves.forward(p).scale(1.2)) : foe.position();
            return new Fit(kind, at, yaw, false, false, 1, List.of(), null, false);
        }
        if (how == Press.AIR) return new Fit(kind, p.position().add(0, -.1, 0), yaw, false, true, 1, List.of(), null, false);
        Work aimed = Works.aimed(p, AssemblyGeometry.REACH, w -> w.takes(kind));
        if (aimed != null) return new Fit(kind, aimed.at, yaw, false, aimed.hung, 1, List.of(), aimed, false);
        BlockHitResult hit = aim(p);
        Vec3 at = null;
        boolean hung = false;
        if (hit.getType() == HitResult.Type.BLOCK) {
            if (hit.getDirection() == Direction.UP) at = hit.getLocation();
            else {
                // Against a wall it lies on the floor just in front, if there's one close below.
                BlockPos front = hit.getBlockPos().relative(hit.getDirection());
                for (int down = 0; down <= 3 && at == null; down++) {
                    BlockPos q = front.below(down);
                    if (level.getBlockState(q).getCollisionShape(level, q).isEmpty() && level.getBlockState(q.below()).isFaceSturdy(level, q.below(), Direction.UP)) at = Vec3.atBottomCenterOf(q);
                }
            }
        }
        if (at == null) {
            Vec3 air = eye.add(look.scale(AssemblyGeometry.AIR));
            at = hit.getType() == HitResult.Type.BLOCK ? hit.getLocation().subtract(look.scale(.4)).subtract(0, .3, 0) : down(p, air, how, -.3);
            hung = at.y > air.y - .5;
        }
        Work with = touching(p, kind, at);
        BlockPos on = BlockPos.containing(at.x, at.y - .1, at.z);
        boolean built = with == null && AssemblyTerrain.get(level).owned(level, on, p.getUUID()) && Works.plateAt(p, on) == null;
        return new Fit(kind, at, yaw, false, hung, 1, List.of(), with, built);
    }

    /**
     * Nothing there to put it on. Looking level, or a bit up, it's the floor under there they mean, so that's where it stands; looking up, or
     * sneaking (which is exactly there), it hangs where they're looking, its middle on that.
     */
    private static Vec3 down(ServerPlayer p, Vec3 air, Press how, double middle) {
        if (how != Press.SNEAK && p.getXRot() > -AssemblyGeometry.LEVEL) {
            BlockHitResult floor = p.serverLevel().clip(new ClipContext(air, air.subtract(0, AssemblyGeometry.DROPS, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            if (floor.getType() == HitResult.Type.BLOCK && floor.getDirection() == Direction.UP) return floor.getLocation().add(0, .02, 0);
        }
        return air.add(0, middle, 0);
    }

    /** The nearest thing of theirs that a piece of {@code kind} here would lock with. */
    static @Nullable Work touching(ServerPlayer p, BitKind kind, Vec3 at) {
        return Works.of(p).stream().filter(w -> w.level == p.level() && w.takes(kind) && w.touches(at)).min(Comparator.comparingDouble(w -> w.far(at))).orElse(null);
    }
    private static @Nullable Work touching(ServerPlayer p, List<BlockPos> cells) {
        Work best = null;
        double nearest = 1e9;
        for (Work w : Works.of(p)) {
            if (w.level != p.level() || !w.takes(BitKind.PLATE)) continue;
            for (BlockPos c : cells) {
                double off = Math.sqrt(new net.minecraft.world.phys.AABB(c).distanceToSqr(w.at.add(0, .3, 0)));
                if (off < nearest && off <= (w.machine() ? 1.6 : AssemblyGeometry.TOUCH_PLATE)) { nearest = off; best = w; }
            }
        }
        return best;
    }
}
