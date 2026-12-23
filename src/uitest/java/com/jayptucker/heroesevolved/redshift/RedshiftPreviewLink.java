package com.jayptucker.heroesevolved.redshift;

import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** What the photographs of Redshift (uitest/NewPowersPreview) set up by hand, from inside its own package. */
public final class RedshiftPreviewLink {
    private RedshiftPreviewLink() {}

    public static void reset(ServerPlayer p) {
        RedshiftService.forget(p);
        LateLight.clear();
        OpenRoads.clear();
    }

    /** They ran through these points, the last of which is where they stand; an image every four blocks. */
    public static void ran(ServerPlayer p, Vec3... points) {
        Run.Runner r = Run.of(p);
        r.road.dark();
        r.road = new Road(p);
        r.imageAt = -100;
        for (int i = 1; i < points.length; i++) {
            Vec3 a = points[i - 1], d = points[i].subtract(a);
            for (double s = 0; s <= d.length(); s += .5) {
                Vec3 at = a.add(d.normalize().scale(Math.min(s, d.length())));
                r.road.step(at, RedshiftGeometry.yaw(d), (float) (r.phase += .36), 1, false);
                if (r.road.length() - r.imageAt >= RedshiftGeometry.SPACING) Run.leave(p);
            }
            r.way = d.normalize();
        }
        r.road.step(points[points.length - 1], p.getYRot(), (float) r.phase, 1, false);
        r.last = p.position();
        r.quiet = 7;
        r.road.sync(com.jayptucker.heroesevolved.network.RoadPayload.LIVE, 0);
    }
    public static int out(ServerPlayer p) { return Run.out(p); }
    /** At top speed from the next step. */
    public static void quick(ServerPlayer p) { p.setSprinting(true); Run.quicken(p, 1); }
    /** The Starbow shut: Past Red is there to be taken. */
    public static void bow(ServerPlayer p) { LateImages.IMAGES.fill(p); LateImages.IMAGES.glow(p, 1); LateImages.IMAGES.sync(p, true); }
    public static void past(ServerPlayer p) { bow(p); LateImages.IMAGES.surge(p, false); }
    public static void over(ServerPlayer p) { LateImages.IMAGES.endSurge(p); }

    public static void exposure(ServerPlayer p) { if (!LongExposure.canUse(p) || !LongExposure.activate(p, 3)) refused("long exposure"); }
    public static void round(ServerPlayer p) { if (!LongWayRound.canUse(p) || !LongWayRound.activate(p, 3)) refused("the long way round"); }
    /** A blow of {@code foe}'s on them. */
    public static void blow(ServerPlayer p, net.minecraft.world.entity.Entity foe) { p.hurt(p.damageSources().mobAttack((net.minecraft.world.entity.LivingEntity) foe), 8); }
    private static void refused(String what) { PreviewQuiet.report("NEW_POWERS FAIL " + what + " refused"); }
    /** Tells everyone what a runner nobody ticks has on them. */
    public static void tell(ServerPlayer p) { LateImages.IMAGES.pool(p); LateImages.IMAGES.sync(p, true); }
}
