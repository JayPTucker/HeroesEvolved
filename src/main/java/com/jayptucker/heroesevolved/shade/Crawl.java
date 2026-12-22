package com.jayptucker.heroesevolved.shade;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * How something lying flat gets about: along the ground, up the wall it meets, over the ceiling and down the other side. It
 * is a spot on the face of a block ({@code at}, {@code face}), and a step moves the spot and may change the face. The player
 * moves themselves with it (client), the scout is moved with it (server), and the tests call it.
 *
 * <p>What a shadow slips under or between ({@link Shadows#passes}) is no wall to it.
 */
public final class Crawl {
    /** Kept clear of the surface by this much when it is looked for. */
    private static final double OFF = .06;

    public Vec3 at;
    public Direction face;
    /** After going round a corner the same key goes on the same way, until the keys are let go: the way across it, and which way round. */
    private @Nullable Vec3 across;
    private int still;

    public Crawl(Vec3 at, Direction face) { this.at = at; this.face = face; }

    private static Vec3 normal(Direction d) { return new Vec3(d.getStepX(), d.getStepY(), d.getStepZ()); }

    /** Where a body lying on this spot stands, for the game: its box is on the near side of the surface. */
    public static Vec3 body(Vec3 at, Direction face) {
        return switch (face) { case UP -> at; case DOWN -> at.add(0, -ShadeGeometry.THICK - .01, 0); default -> at.add(normal(face).scale(.12)).add(0, -.1, 0); };
    }
    public static Vec3 spot(Vec3 body, Direction face) {
        return switch (face) { case UP -> body; case DOWN -> body.add(0, ShadeGeometry.THICK + .01, 0); default -> body.subtract(normal(face).scale(.12)).add(0, .1, 0); };
    }

    /**
     * What a level push ({@code flat}: the way the keys point, on the ground) is on this face. Into a wall is up it; on a
     * ceiling it is as it is on the floor. Round a corner it keeps going until the keys are let go.
     */
    public Vec3 along(Vec3 flat) {
        if (flat.lengthSqr() < 1e-6) { if (++still > 2) across = null; return Vec3.ZERO; }
        still = 0;
        Vec3 n = normal(face), way;
        if (face.getAxis() == Direction.Axis.Y) way = flat;
        else {
            double into = -flat.dot(n);
            way = flat.add(n.scale(into)).add(0, into, 0);
        }
        if (across != null) { double k = way.dot(across); if (k < -.05) way = way.subtract(across.scale(2 * k)); }
        return way.lengthSqr() < 1e-6 ? Vec3.ZERO : way.normalize();
    }

    /** Goes {@code far} blocks along {@code way} (in this face's plane). Returns how far it got. */
    public double go(Level level, Vec3 way, double far, int power) {
        double went = 0;
        for (int i = 0; i < 24 && far - went > 1e-4; i++) {
            double step = Math.min(.24, far - went);
            Direction was = face;
            Vec3 from = at;
            if (!step(level, way, step, power)) {
                // Blocked slantwise: along whichever of the two ways is open.
                Vec3 a = axis(way, 0), b = axis(way, 1);
                if (!(a.lengthSqr() > .05 && step(level, a.normalize(), step * a.length(), power)) && !(b.lengthSqr() > .05 && step(level, b.normalize(), step * b.length(), power))) return went;
            }
            went += Math.max(.02, Math.min(step, from.distanceTo(at)));
            if (face != was) {
                // The way on round the corner: what was into the old face, or out over its edge.
                Vec3 on = Math.abs(way.dot(normal(face))) > .02 ? normal(was).scale(way.dot(normal(face)) < 0 ? 1 : -1) : way;
                Vec3 rest = way.subtract(normal(face).scale(way.dot(normal(face))));
                double turn = Math.abs(way.dot(normal(face)));
                way = rest.add(on.scale(turn));
                way = way.lengthSqr() < 1e-6 ? on : way.normalize();
                across = on;
            }
        }
        return went;
    }
    /** The part of {@code way} along one of the two axes of this face. */
    private Vec3 axis(Vec3 way, int which) {
        return switch (face.getAxis()) {
            case Y -> which == 0 ? new Vec3(way.x, 0, 0) : new Vec3(0, 0, way.z);
            case X -> which == 0 ? new Vec3(0, way.y, 0) : new Vec3(0, 0, way.z);
            default -> which == 0 ? new Vec3(0, way.y, 0) : new Vec3(way.x, 0, 0);
        };
    }

    private boolean step(Level level, Vec3 way, double far, int power) {
        Vec3 n = normal(face), over = at.add(n.scale(OFF));
        BlockHitResult wall = clip(level, over, over.add(way.scale(far + OFF)));
        if (wall != null) {
            if (face == Direction.UP) {
                // Up a step, as anyone would go; a door sill, a slab, a stair.
                Vec3 on = at.add(way.scale(far + OFF + .02));
                double g = Shadows.ground(level, on.x, at.y, on.z, power >= ShadeGeometry.WALLS ? .62 : 1.05, .1);
                if (!Double.isNaN(g) && dry(level, on, g, power)) { at = new Vec3(on.x, g, on.z); return true; }
            }
            if (power < ShadeGeometry.WALLS || wall.getDirection() == face) return false;
            face = wall.getDirection();
            at = wall.getLocation();
            return true;
        }
        Vec3 next = over.add(way.scale(far));
        if (face == Direction.UP) {
            double g = Shadows.ground(level, next.x, at.y, next.z, .3, power >= ShadeGeometry.WALLS ? .62 : 1.05);
            if (!Double.isNaN(g)) { if (!dry(level, next, g, power)) return false; at = new Vec3(next.x, g, next.z); return true; }
            if (power >= ShadeGeometry.WATER) for (double d = far + .5; d <= 8; d += .5) {
                // A gap a shadow can fall across: straight over it, to the far side.
                Vec3 there = at.add(way.scale(d));
                double h = Shadows.ground(level, there.x, at.y, there.z, .62, .62);
                if (!Double.isNaN(h)) { at = new Vec3(next.x, at.y, next.z); return true; }
            }
        } else {
            BlockHitResult under = clip(level, next, next.subtract(n.scale(OFF + .3)));
            if (under != null) { at = under.getLocation(); return true; }
        }
        if (power >= ShadeGeometry.WALLS) {
            // Over the edge, and on down the other side of it.
            Vec3 past = at.add(way.scale(far + .05)).subtract(n.scale(.3));
            BlockHitResult edge = clip(level, past, past.subtract(way.scale(far + .6)));
            if (edge != null && edge.getDirection() != face) { face = edge.getDirection(); at = edge.getLocation(); return true; }
        }
        if (face == Direction.UP) {
            double g = Shadows.ground(level, next.x, at.y, next.z, .1, ShadeGeometry.FALL);
            // It drops, and comes to no harm.
            if (!Double.isNaN(g) && dry(level, next, g, power)) { at = new Vec3(next.x, g, next.z); return true; }
        }
        return false;
    }

    /** Water holds a shadow up only from Level 10. */
    private static boolean dry(Level level, Vec3 at, double g, int power) {
        return power >= ShadeGeometry.WATER || level.getFluidState(BlockPos.containing(at.x, g - .05, at.z)).isEmpty();
    }

    /** Nothing under it any more (the block was dug out, or its host is gone): the nearest face, or the ground below. */
    public void settle(Level level) {
        Vec3 n = normal(face), over = at.add(n.scale(.2));
        if (face == Direction.UP) {
            double g = Shadows.ground(level, at.x, at.y, at.z, 1.05, .6);
            if (!Double.isNaN(g)) { at = new Vec3(at.x, g, at.z); return; }
        } else if (clip(level, over, over.subtract(n.scale(.6))) != null) return;
        double g = Shadows.ground(level, at.x, at.y, at.z, .1, ShadeGeometry.FALL);
        if (!Double.isNaN(g)) at = new Vec3(at.x, g, at.z);
        face = Direction.UP; across = null;
    }

    /** Whether a spot a client says it lies on can be one: real numbers, and not in the middle of something solid. */
    static boolean open(Level level, Vec3 at, Direction face) {
        Vec3 over = at.add(normal(face).scale(OFF));
        if (!Double.isFinite(over.x) || !Double.isFinite(over.y) || !Double.isFinite(over.z)) return false;
        BlockPos pos = BlockPos.containing(over);
        if (!level.hasChunkAt(pos)) return false;
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || Shadows.passes(state)) return true;
        Vec3 in = over.subtract(pos.getX(), pos.getY(), pos.getZ());
        return state.getCollisionShape(level, pos).toAabbs().stream().noneMatch(box -> box.contains(in));
    }

    /** The first solid face between two points, for something that slips under doors. */
    static @Nullable BlockHitResult clip(Level level, Vec3 from, Vec3 to) {
        return BlockGetter.traverseBlocks(from, to, level, (l, pos) -> {
            if (!l.hasChunkAt(pos)) return BlockHitResult.miss(to, Direction.UP, pos.immutable());
            BlockState state = l.getBlockState(pos);
            if (state.isAir() || Shadows.passes(state)) return null;
            VoxelShape shape = state.getCollisionShape(l, pos);
            return shape.isEmpty() ? null : shape.clip(from, to, pos);
        }, l -> null) instanceof BlockHitResult hit && hit.getType() != net.minecraft.world.phys.HitResult.Type.MISS ? hit : null;
    }

    /** How the keys point, over the ground: {@code forward} and {@code left} as the game's own input gives them. */
    public static Vec3 keys(float yaw, float forward, float left) {
        if (forward * forward + left * left < 1e-4) return Vec3.ZERO;
        double a = Math.toRadians(yaw), s = Mth.sin((float) a), c = Mth.cos((float) a);
        Vec3 way = new Vec3(-s * forward + c * left, 0, c * forward + s * left);
        return way.normalize();
    }
}
