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
    /** One reaching no further than this from its middle comes that way; a bigger one from further back and higher, and longer, so it is as well clear of them. */
    private static final double SMALL = 32;
    /** How long a small one is in the sky, and the most longer a great one is. */
    static final int FALL = 180, LONGER = 120;
    /** It gathers speed as it comes. */
    private static final double EASE = 1.6;

    private BuildGeometry() {}

    /** How long one that reaches {@code reach} blocks from its middle is in the sky, in ticks. */
    static int ticks(double reach) { return FALL + (int) Mth.clamp((reach - SMALL) * .9, 0, LONGER); }

    /** Where one that reaches {@code reach} from its middle starts from, for someone at {@code owner}, to come down on {@code land}; {@code side} is 1 or -1. */
    static Vec3 from(Vec3 owner, Vec3 land, int side, double reach) {
        double more = Math.max(0, reach - SMALL);
        Vec3 way = land.subtract(owner).multiply(1, 0, 1);
        way = way.lengthSqr() < 1 ? new Vec3(1, 0, 0) : way.normalize();
        Vec3 back = owner.subtract(way.scale(BEHIND + more * 1.2)).add(-way.z * side * ASIDE * 2, 0, way.x * side * ASIDE * 2);
        return new Vec3(back.x, Math.max(owner.y, land.y) + HIGH + more * 1.9, back.z);
    }

    /** Where its middle is, {@code fallen} (0 to 1) of the way down. */
    public static Vec3 at(Vec3 from, Vec3 land, float fallen) { return from.lerp(land, Math.pow(Mth.clamp(fallen, 0, 1), EASE)); }
}
