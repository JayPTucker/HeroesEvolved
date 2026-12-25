package com.jayptucker.heroesevolved.duplication;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

/**
 * A bridge of their own backs, for as long as they hold on: ground, from above, to any person and to every one of them,
 * and nothing at all to anybody else. Kept on the server and, for whoever is crossing, on their own client. Asked by
 * {@code mixin/PaperCollisionMixin}.
 */
public final class PaperSolids {
    private static final double HALF = .55, THICK = .3, STEP = .62;
    public record Bridge(Level level, int owner, Vec3 from, Vec3 to, long start, int ticks) {
        /** How much of it is there yet: it goes out a body at a time, as fast as anybody can run. */
        public double out(double time) { return Math.clamp((time - start + 2) * .85 / Math.max(.1, from.distanceTo(to)), 0, 1); }
        public boolean over(long time) { return time - start > ticks; }
    }
    private static final List<Bridge> SERVER = new ArrayList<>(), CLIENT = new ArrayList<>();

    private PaperSolids() {}

    private static List<Bridge> in(Level level) { return level.isClientSide ? CLIENT : SERVER; }
    public static void add(Level level, int owner, Vec3 from, Vec3 to, int ticks) { in(level).add(new Bridge(level, owner, from, to, level.getGameTime(), ticks)); }
    public static List<Bridge> all(Level level) { List<Bridge> all = in(level); all.removeIf(b -> b.level != level && level.isClientSide || b.over(b.level.getGameTime())); return List.copyOf(all); }
    static void clear() { SERVER.clear(); }

    private static boolean holds(Entity body) { return body instanceof Player || body instanceof com.jayptucker.heroesevolved.shapeshift.ShapeDecoy; }

    public static List<VoxelShape> with(Entity body, AABB area, List<VoxelShape> was) {
        List<Bridge> near = in(body.level());
        if (near.isEmpty() || !(body instanceof LivingEntity) || !holds(body)) return was;
        List<VoxelShape> out = null;
        for (Bridge b : near) {
            if (b.level != body.level() || body.position().distanceToSqr(b.from) > 2500 || b.over(body.level().getGameTime())) continue;
            double far = b.from.distanceTo(b.to), there = b.out(body.level().getGameTime());
            Vec3 way = b.to.subtract(b.from).scale(1 / Math.max(.1, far));
            for (double d = 0; d <= far * there; d += .5) {
                Vec3 at = b.from.add(way.scale(d));
                if (body.getY() < at.y - STEP) continue;
                AABB part = new AABB(at.x - HALF, at.y - THICK, at.z - HALF, at.x + HALF, at.y, at.z + HALF);
                if (!part.intersects(area)) continue;
                if (out == null) out = new ArrayList<>(was);
                out.add(Shapes.create(part));
            }
        }
        return out == null ? was : out;
    }
}
