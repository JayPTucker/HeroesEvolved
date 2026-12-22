package com.jayptucker.heroesevolved.builds;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The way a build comes down, shared by the server that lands it ({@link BuildFalls}) and the drawing of it
 * ({@code client/effects/setpiece/BuildArt}): out of the sky behind whoever it belongs to, low over their head so they can
 * see what it is, and into the ground ahead of them.
 */
public final class BuildGeometry {
    /** It starts this far behind them and this far up, and passes this far to one side, where it can be looked at. */
    static final double BEHIND = 90, HIGH = 95, ASIDE = 30;
    /** It gathers speed as it comes. */
    private static final double EASE = 1.6;

    private BuildGeometry() {}

    /** Where it starts from, for someone at {@code owner}, to come down on {@code land}; {@code side} is 1 or -1. */
    static Vec3 from(Vec3 owner, Vec3 land, int side) {
        Vec3 way = land.subtract(owner).multiply(1, 0, 1);
        way = way.lengthSqr() < 1 ? new Vec3(1, 0, 0) : way.normalize();
        Vec3 back = owner.subtract(way.scale(BEHIND)).add(-way.z * side * ASIDE * 2, 0, way.x * side * ASIDE * 2);
        return new Vec3(back.x, Math.max(owner.y, land.y) + HIGH, back.z);
    }

    /** Where its middle is, {@code fallen} (0 to 1) of the way down. */
    public static Vec3 at(Vec3 from, Vec3 land, float fallen) { return from.lerp(land, Math.pow(Mth.clamp(fallen, 0, 1), EASE)); }
}
