package com.jayptucker.heroesevolved.overgrowth;

import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.Grown;
import com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.Kind;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Plants aren't blocks, but they are solid: what a body meets of them, worked out from the same ages the drawing reads.
 * A hedge stops foes and lets friends by; a trunk stops anyone; a crown, a bough and a Runner are ground to stand on, from
 * above only, so nobody is caught under one. Asked by {@code mixin/PlantCollisionMixin} for every body that moves, on the
 * server and on the client it belongs to.
 */
public final class GrowthSolids {
    /** What this client knows is growing ({@code client/ClientPlants} fills it in). */
    public static Supplier<Collection<? extends Grown>> client = List::of;
    private static final double STEP = .62, THIN = .24;
    /** Whether this client's {@code entity} is an Overgrowth, awake (the same). */
    public static Predicate<Entity> planter = e -> false;

    private GrowthSolids() {}

    private static Collection<? extends Grown> in(Level level) { return level.isClientSide ? client.get() : Garden.solids(level); }

    /** {@code was}, and whatever plants stand in {@code area} for this body. */
    public static List<VoxelShape> with(Entity body, AABB area, List<VoxelShape> was) {
        if (!(body instanceof LivingEntity)) return was;
        Collection<? extends Grown> near = in(body.level());
        if (near.isEmpty()) return was;
        List<VoxelShape> out = new ArrayList<>();
        AABB box = body.getBoundingBox();
        for (Grown g : near) boxes(g, body, part -> { if (part.intersects(area) && !part.intersects(box.deflate(.02))) out.add(Shapes.create(part)); });
        if (out.isEmpty()) return was;
        out.addAll(was);
        return out;
    }

    /** Whether this body's own power is Overgrowth, on either side. */
    public static boolean wields(Entity body) {
        return body instanceof ServerPlayer p ? NewPowers.wields(p, NewPowers.OVERGROWTH) : body.level().isClientSide && planter.test(body);
    }

    /** Whether there is a plant's top just under these feet. */
    public static boolean holdsUp(Entity body) {
        Collection<? extends Grown> near = in(body.level());
        if (near.isEmpty()) return false;
        AABB under = body.getBoundingBox().setMaxY(body.getY() + .01).expandTowards(0, -.08, 0);
        boolean[] any = {false};
        for (Grown g : near) { boxes(g, body, part -> any[0] |= part.intersects(under)); if (any[0]) return true; }
        return false;
    }

    private static AABB post(Vec3 at, double r, double low, double high) { return new AABB(at.x - r, at.y + low, at.z - r, at.x + r, at.y + high, at.z + r); }
    private static void top(Entity body, Vec3 at, double r, Consumer<AABB> out) { if (body.getY() >= at.y - STEP) out.accept(post(at, r, -THIN, 0)); }

    static void boxes(Grown g, Entity body, Consumer<AABB> out) {
        Vec3 root = g.root();
        double far = body.position().distanceToSqr(root);
        if (far > 4000) return;
        switch (g.kind()) {
            case HEDGE, CANE -> {
                if (!g.stops(body)) return;
                double high = GrowthGeometry.hedge(g.growth(), g.lived(), g.is(GrowthGeometry.TALL)) * g.size();
                for (Vec3 at : GrowthGeometry.fine(g.path(), .6)) out.accept(post(at, GrowthGeometry.HEDGE_THICK, -.3, high));
            }
            case TREE -> {
                if (g.is(GrowthGeometry.CARRIED)) return;
                double high = GrowthGeometry.tree(g.growth(), g.lived(), g.size(), g.is(GrowthGeometry.LIFT)), r = GrowthGeometry.trunk(g.growth(), g.size());
                if (g.is(GrowthGeometry.LEAN)) {
                    double k = GrowthGeometry.ease(g.lived() / 12);
                    for (Vec3 at : GrowthGeometry.fine(g.path(), .5)) if (at.y - root.y <= k * 20) top(body, at, .6, out);
                    return;
                }
                out.accept(post(root, r, 0, high - .3));
                top(body, root.add(0, high, 0), g.is(GrowthGeometry.LIFT) ? 1.9 : Math.max(r, GrowthGeometry.crown(g.growth(), g.size()) * .55), out);
            }
            case HOLLOW -> { if (g.on() != body) out.accept(post(root, GrowthGeometry.HOLLOW, 0, GrowthGeometry.HOLLOW_HIGH)); }
            case CACTUS -> out.accept(post(root, .34, 0, 1.3 * GrowthGeometry.back(g.lived() / 8)));
            case RUNNER -> { for (Vec3 at : GrowthGeometry.fine(g.path(), .5)) top(body, at, GrowthGeometry.RUNNER_WIDE * .5, out); }
            case BOUGH -> { for (Vec3 at : GrowthGeometry.fine(g.path(), .5)) top(body, at, .75, out); }
            case TRELLIS -> { if (g.is(GrowthGeometry.NET)) for (Vec3 at : GrowthGeometry.fine(g.path(), .6)) top(body, at, g.size() * .5, out); }
            default -> {}
        }
    }

    /** An Overgrowth goes up the side of a tree as if it were a ladder. */
    public static boolean leaves(LivingEntity body) {
        if (!body.horizontalCollision || !wields(body)) return false;
        BlockPos at = body.blockPosition();
        for (Direction side : Direction.Plane.HORIZONTAL) for (int up = 0; up < 2; up++) if (body.level().getBlockState(at.relative(side).above(up)).is(BlockTags.LEAVES)) return true;
        return false;
    }
    /** Whether they climb what they are on twice as fast: anyone on a trellis, an Overgrowth on anything that grows. */
    public static boolean quick(LivingEntity body) {
        return climbs(body) || wields(body) && (leaves(body) || body.getInBlockState().is(BlockTags.CLIMBABLE) && !body.getInBlockState().is(Blocks.LADDER));
    }

    /** Vines up a wall, or the steep of a Runner: something to climb. */
    public static boolean climbs(LivingEntity body) {
        Collection<? extends Grown> near = in(body.level());
        if (near.isEmpty()) return false;
        Vec3 at = body.position();
        for (Grown g : near) {
            if (g.kind() == Kind.TRELLIS && !g.is(GrowthGeometry.NET)) {
                Vec3 low = g.root(), high = g.path().getLast();
                double up = low.y + (high.y - low.y) * GrowthGeometry.ease(g.lived() / 14);
                Vec3 to = at.subtract(low), across = new Vec3(-g.dir().z, 0, g.dir().x);
                if (at.y > low.y - 1 && at.y < up + .3 && Math.abs(to.dot(across)) < g.size() * .5 + .2 && Math.abs(to.dot(g.dir())) < .9) return true;
            } else if (g.kind() == Kind.RUNNER) {
                List<Vec3> path = g.path();
                for (int i = 1; i < path.size(); i++) {
                    Vec3 a = path.get(i - 1), b = path.get(i);
                    if (Math.abs(b.y - a.y) < .7 * a.distanceTo(b)) continue;
                    if (GrowthGeometry.flat(a, at) < 1 && at.y > Math.min(a.y, b.y) - 1.2 && at.y < Math.max(a.y, b.y) + .5) return true;
                }
            }
        }
        return false;
    }
}
