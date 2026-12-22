package com.jayptucker.heroesevolved.newpower;

import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Shots meeting a field: found, and turned. A field never catches a shot; it bends its path over the dome's face, so the
 * shot keeps its speed and only its direction changes (Telekinesis is the power that stops them dead).
 */
public final class Shots {
    private Shots() {}

    /** Fired by nobody friendly to {@code p}, and still flying. */
    public static boolean hostile(ServerPlayer p, Projectile shot) {
        if (shot.isRemoved() || shot.getDeltaMovement().lengthSqr() < .04) return false;
        Entity shooter = shot.getOwner();
        return shooter != p && !(shooter instanceof LivingEntity living && Allies.allied(p, living));
    }

    public static List<Projectile> near(ServerPlayer p, Vec3 at, double radius) {
        return ((ServerLevel) p.level()).getEntitiesOfClass(Projectile.class, new AABB(at, at).inflate(radius), s -> hostile(p, s));
    }

    /** Where a shot's path this tick or the next few first comes within {@code radius} of {@code centre}, or null. */
    public static Vec3 meets(Projectile shot, Vec3 centre, double radius) {
        Vec3 from = shot.position(), v = shot.getDeltaMovement(), d = from.subtract(centre);
        double a = v.lengthSqr(), b = d.dot(v), c = d.lengthSqr() - radius * radius;
        if (c <= 0) return b < 0 ? from : null;
        double disc = b * b - a * c;
        if (b >= 0 || disc < 0) return null;
        double t = (-b - Math.sqrt(disc)) / a;
        return t <= 1.6 ? from.add(v.scale(t)) : null;
    }

    /** Bends a shot that meets a dome: it slides off along the face, turned up and away, at the same speed. */
    public static Vec3 slide(Projectile shot, Vec3 at, Vec3 centre) {
        Vec3 out = at.subtract(centre).normalize(), v = shot.getDeltaMovement();
        Vec3 along = v.subtract(out.scale(v.dot(out)));
        if (along.lengthSqr() < 1e-3) along = new Vec3(0, 1, 0);
        return along.normalize().scale(.85).add(out.scale(.5)).add(0, .12, 0).normalize();
    }

    public static void turn(Projectile shot, Vec3 direction, ServerPlayer owner) {
        double speed = Math.max(.9, shot.getDeltaMovement().length());
        shot.setDeltaMovement(direction.normalize().scale(speed));
        shot.setYRot((float) Math.toDegrees(Math.atan2(direction.x, direction.z)));
        shot.setXRot((float) Math.toDegrees(Math.atan2(direction.y, direction.horizontalDistance())));
        if (owner != null) shot.setOwner(owner);
        shot.hurtMarked = true;
        shot.hasImpulse = true;
    }

    private static final String COUNTED = "heroesevolved_field_turned";

    /** A hostile shot {@code p}'s field turned aside: each one counts once toward Aurora's Evolved trial. */
    public static void counted(ServerPlayer p, Projectile shot) {
        if (shot.getPersistentData().getBoolean(COUNTED)) return;
        shot.getPersistentData().putBoolean(COUNTED, true);
        com.jayptucker.heroesevolved.progression.EvolutionTrials.advance(p, NewPowers.AURORA);
    }
}
