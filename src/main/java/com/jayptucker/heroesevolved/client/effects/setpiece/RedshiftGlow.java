package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.redshift.RedshiftGeometry;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** What the drawing of Redshift's world knows about a body, for the light on the body itself ({@code client/RedshiftLayer}). */
public final class RedshiftGlow {
    private RedshiftGlow() {}

    /** How fast they are going, 0 to 1. */
    /** The way they last went, or null for somebody who hasn't. */
    public static net.minecraft.world.phys.Vec3 way(int id, float partial) { return RedshiftBody.way(id, partial); }
    /** How far round their head's own light still has to come after it, degrees. */
    public static float headBehind(net.minecraft.world.entity.LivingEntity body, float partial) { return RedshiftBody.headBehind(body, partial); }
    public static float fast(int id, float partial) { return RedshiftBody.fast(id, partial); }

    /** How far off the way they face the way they go is, in radians, to their right. */
    public static float turn(LivingEntity body, float partial) {
        Vec3 way = RedshiftBody.way(body.getId());
        if (way == null) return 0;
        float yaw = Mth.rotLerp(partial, body.yBodyRotO, body.yBodyRot);
        return Mth.wrapDegrees(RedshiftGeometry.yaw(way) - yaw) * Mth.DEG_TO_RAD;
    }

    /** While they swing a foe round (Let Fly): how far round from the way their body faces it is, in degrees to their left. */
    public static float swinging(LivingEntity body, float yaw, float partial) {
        for (Active a : SetPieceClient.running(Piece.RS_FLING)) {
            if (a.origin().distanceToSqr(body.position()) > 4 || a.age(partial) > Math.abs(a.seed()) + 1 || body.level().getEntity(a.entity()) == null) continue;
            Vec3 to = body.level().getEntity(a.entity()).getPosition(partial).subtract(body.getPosition(partial));
            return -Mth.wrapDegrees(RedshiftGeometry.yaw(to) - yaw);
        }
        return 0;
    }

    /** How far somebody is running late for a Redshift (Too Late, Everybody Run), 0 to 1. */
    public static float late(int id) {
        Active a = SetPieceClient.boundTo(Piece.RS_LATE_FRIEND, id);
        if (a == null) return 0;
        float t = a.age(0), life = Math.max(10, a.seed());
        return Canvas.smooth(0, 6, t) * (1 - Canvas.smooth(life - 8, life, t));
    }
}
