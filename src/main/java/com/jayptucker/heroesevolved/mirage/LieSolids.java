package com.jayptucker.heroesevolved.mirage;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * The few things a Mirage tells that stop a body: a whole house that is true for ten seconds, to whoever isn't welcome
 * (Safe as Houses); a front its own side can climb on (Good Enough for Us); and the ground that goes on past its edge, to
 * whoever is walking on it ({@link AirPath}). Asked by {@code mixin/LieCollisionMixin} for every body that moves, on the
 * server and on the client it belongs to.
 */
public final class LieSolids {
    /** What this client knows of: {@code client/ClientLies} and {@code client/ClientAirWalk} fill it in. */
    public static BiConsumer<Entity, Consumer<AABB>> client = (body, out) -> {};

    private LieSolids() {}

    public static List<VoxelShape> with(Entity body, AABB area, List<VoxelShape> was) {
        if (!(body instanceof LivingEntity)) return was;
        List<VoxelShape> out = new ArrayList<>();
        AABB in = body.getBoundingBox().deflate(.02);
        // Never shut on somebody who is standing in it.
        Consumer<AABB> each = box -> { if (box.intersects(area) && !box.intersects(in)) out.add(Shapes.create(box)); };
        if (body.level().isClientSide) client.accept(body, each);
        else if (Lies.any()) for (Lie l : Lies.in(body.level())) if (l.picture != null && (l.is(MirageGeometry.SOLID) || l.is(MirageGeometry.HOLDS)) && l.at.distanceToSqr(body.position()) < 24 * 24)
            boxes(l.picture.touch, l.is(MirageGeometry.SOLID) && !l.owner((LivingEntity) body), l.is(MirageGeometry.HOLDS) && l.owner((LivingEntity) body), body, each);
        if (out.isEmpty()) return was;
        out.addAll(was);
        return out;
    }

    /** {@code stops}: its faces are walls to this one; {@code holds}: its top is ground, from above only. */
    public static void boxes(List<AABB> faces, boolean stops, boolean holds, Entity body, Consumer<AABB> out) {
        for (AABB face : faces) {
            if (stops) out.accept(face);
            if (holds && body.getY() >= face.maxY - .05) out.accept(new AABB(face.minX - .2, face.maxY - .2, face.minZ - .2, face.maxX + .2, face.maxY, face.maxZ + .2));
        }
    }
}
