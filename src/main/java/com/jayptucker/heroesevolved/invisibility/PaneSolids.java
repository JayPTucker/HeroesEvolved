package com.jayptucker.heroesevolved.invisibility;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A pane isn't a block, but it stops whoever isn't on its owner's side, and a flat one holds anybody up. Asked by
 * {@code mixin/PaneCollisionMixin} for every body that moves, on the server and on the client it belongs to. (No mob can plan its way
 * round one, so it walks into it: that's what it's for.)
 */
public final class PaneSolids {
    /** One as this side knows it. {@code stops}: whether it's in this client's own way. */
    public record Solid(Pane.Kind kind, Vec3 at, Vec3 normal, double width, double height, boolean stops) {}
    /** What this client has been told of ({@code client/ClientPanes} fills it in). */
    public static Supplier<List<Solid>> client = List::of;
    /** And what it's been told of that's a wall of sound ({@code client/ClientNotes}): only what's in its own way. */
    public static Supplier<List<Solid>> heard = List::of;
    private static final double THIN = .12;

    private PaneSolids() {}

    public static List<VoxelShape> with(Entity body, AABB area, List<VoxelShape> was) {
        if (!(body instanceof LivingEntity who)) return was;
        List<VoxelShape> out = null;
        if (body.level().isClientSide) {
            for (Solid s : client.get()) if (s.stops || s.kind.flat()) out = add(s, body, area, out);
            for (Solid s : heard.get()) out = add(s, body, area, out);
        } else {
            for (Pane p : Panes.standing()) {
                if (p.level != body.level() || !p.kind.flat() && !ForceFieldService.foe(p.owner, who)) continue;
                out = add(new Solid(p.kind, p.at(), p.normal(), p.width, p.height, true), body, area, out);
            }
            for (Solid s : com.jayptucker.heroesevolved.sonic.Walls.solids(who)) out = add(s, body, area, out);
        }
        if (out == null) return was;
        out.addAll(was);
        return out;
    }
    private static List<VoxelShape> add(Solid s, Entity body, AABB area, List<VoxelShape> out) {
        // A bridge has blocks of its own, and nobody stands on what's over their head or under somebody else's feet.
        if (s.kind == Pane.Kind.BRIDGE || s.kind == Pane.Kind.STEP || s.kind == Pane.Kind.UMBRELLA || s.kind == Pane.Kind.FLOOR) return out;
        if (s.at.distanceToSqr(body.position()) > 200) return out;
        AABB box = body.getBoundingBox().deflate(.02);
        if (s.kind.flat()) {
            if (body.getY() < s.at.y - .62) return out;
            return part(new AABB(s.at.x - s.width / 2, s.at.y - .2, s.at.z - s.width / 2, s.at.x + s.width / 2, s.at.y, s.at.z + s.width / 2), box, area, out);
        }
        Vec3[] f = ForceGeometry.frame(s.normal);
        int n = Math.max(2, (int) Math.ceil(s.width / .3));
        double low = s.at.y - s.height / 2, high = s.at.y + s.height / 2;
        for (int i = 0; i <= n; i++) {
            Vec3 p = s.at.add(f[0].scale(s.width * (i / (double) n - .5)));
            out = part(new AABB(p.x - THIN, low, p.z - THIN, p.x + THIN, high, p.z + THIN), box, area, out);
        }
        return out;
    }
    private static List<VoxelShape> part(AABB part, AABB box, AABB area, List<VoxelShape> out) {
        if (!part.intersects(area) || part.intersects(box)) return out;
        if (out == null) out = new ArrayList<>();
        out.add(Shapes.create(part));
        return out;
    }
}
