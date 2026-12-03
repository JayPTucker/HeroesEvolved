package com.jayptucker.heroesevolved.effects;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Keeps every scripted camera out of blocks: an Ultimate's shots ({@code client/UltimateCamera}), a finisher's side view
 * ({@code client/FinisherClient}) and the Cyclone and Tempest views ({@code TempestCamera}). One rule for all of them
 * (Trello, November 2026, after views ended up inside walls):
 * <ul>
 *   <li>The point a camera looks at is lifted out of the ground if it is buried (a key aimed at the feet on a slope).</li>
 *   <li>From there the way to the wanted eye is traced with eight rays round the line, as vanilla's third-person camera
 *   does, so a wall beside the line can't cut the view either; the eye stops short of the first block.</li>
 *   <li>Last, a small box round the eye must touch nothing, or the eye steps back toward what it looks at until it
 *   doesn't.</li>
 * </ul>
 * Null means even the point it looks at is buried: the caller falls back to an ordinary view. It is plain geometry
 * on a {@code Level}, with no client types, so the game tests can check it ({@code CameraClearanceGameTests}).
 */
public final class CameraClearance {
    /** Half the side of the box kept clear round the eye: more than the near plane, so no face cuts into the view. */
    public static final double SKIN = .2;
    /** How far the rays sit off the line, and how far short of a block the eye stops. */
    private static final double SPREAD = .1, MARGIN = .3, STEP = .25;
    /** How far a buried point is lifted, at most. */
    private static final double LIFT = 3;

    private CameraClearance() {}

    /** Whether nothing solid touches a small box round {@code at}. */
    public static boolean clear(Level level, Vec3 at) {
        return Double.isFinite(at.x) && Double.isFinite(at.y) && Double.isFinite(at.z)
                && level.noCollision(new AABB(at, at).inflate(SKIN));
    }

    /** {@code at} if open, else the nearest open point straight above it (up to {@link #LIFT} blocks), else null. */
    public static Vec3 open(Level level, Vec3 at) {
        for (double up = 0; up <= LIFT; up += STEP) {
            Vec3 lifted = at.add(0, up, 0);
            if (clear(level, lifted)) return lifted;
        }
        return null;
    }

    /**
     * Where a camera that wants to stand at {@code wanted}, looking at {@code anchor}, can stand: {@code wanted} when
     * the way to it is open, otherwise pulled in along that way to just short of the first block. Null if even the
     * anchor is buried.
     */
    public static Vec3 eye(Level level, Vec3 anchor, Vec3 wanted, Entity viewer) {
        Vec3 from = open(level, anchor);
        if (from == null || !clear(level, from)) return null;
        Vec3 path = wanted.subtract(from);
        double length = path.length();
        if (!Double.isFinite(length)) return null;
        if (length < 1e-4) return from;
        double reach = length;
        for (int i = 0; i < 8; i++) {
            Vec3 nudge = new Vec3((i & 1) == 0 ? -SPREAD : SPREAD, (i & 2) == 0 ? -SPREAD : SPREAD, (i & 4) == 0 ? -SPREAD : SPREAD);
            Vec3 a = from.add(nudge), b = wanted.add(nudge);
            var hit = level.clip(new ClipContext(a, b, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, viewer));
            if (hit.getType() != HitResult.Type.MISS) reach = Math.min(reach, hit.getLocation().distanceTo(a) - MARGIN);
        }
        Vec3 dir = path.scale(1 / length);
        reach = Math.max(0, reach);
        Vec3 eye = from.add(dir.scale(reach));
        while (reach > 0 && !clear(level, eye)) {
            reach = Math.max(0, reach - STEP);
            eye = from.add(dir.scale(reach));
        }
        return eye;
    }
}
