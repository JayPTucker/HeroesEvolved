package com.jayptucker.heroesevolved.story.prologue;

import com.jayptucker.heroesevolved.network.BreachActorsPayload;
import com.jayptucker.heroesevolved.story.prologue.LastDayFinale.Finale;
import com.jayptucker.heroesevolved.time.intro.city.CityGrid;
import com.jayptucker.heroesevolved.vibe.BreachSnapshot;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The hall Peter's breach came out in on the Last Day ({@link LastDayFinale} has the film's timing and places): where its two
 * mouths stand, where whoever was there stood watching it, and who is seen through it. The way back (time/wayback) holds
 * that moment still.
 */
public final class LastDayBreach {
    private LastDayBreach() {}

    /** The street mouth for a slab at {@code pinned}: on the road beside it, its face along the avenue. */
    static Vec3 entry(Vec3 pinned) { return new Vec3(4.5, CityGrid.STREET_Y + 1, Math.floor(pinned.z) + 3.5); }

    /** The hall mouth: in the aisle of the stasis hall, its face down the hall. */
    static Vec3 exit(BlockPos origin) {
        return new Vec3(origin.getX() + 0.5, origin.getY() + 1, origin.getZ() + 49.5);
    }

    /**
     * Where the {@code i}th member watches the film from: either side of the aisle, about seven blocks down the hall from
     * its mouth (the burst reaches {@link Finale#BURST} before the cut to their eyes, so they must stand well beyond it),
     * the rest a row further back.
     */
    public static Vec3 watching(Vec3 exit, int i) {
        double side = i % 2 == 0 ? -4.5 : 4.5, back = 5 + 1.5 * (i / 2 % 4);
        return new Vec3(exit.x + side, exit.y, exit.z + back);
    }

    /** The yaw and pitch that look from {@code eye} at {@code at}. */
    public static float[] facing(Vec3 eye, Vec3 at) {
        Vec3 d = at.subtract(eye);
        return new float[] {(float) (Math.atan2(-d.x, d.z) * 180 / Math.PI),
                (float) (-Math.atan2(d.y, d.horizontalDistance()) * 180 / Math.PI)};
    }

    /** Who stands near a mouth's far side, for everyone looking through it (both sides of it, as a viber's breach shares them). */
    public static void actors(ServerLevel city, int view, Vec3 far, List<ServerPlayer> members) {
        if (members.isEmpty()) return;
        double reach = BreachSnapshot.REACH;
        List<Entity> near = city.getEntities((Entity) null, new AABB(far, far).inflate(reach),
                e -> e.isAlive() && !e.isSpectator() && !e.isInvisible() && BreachActorsPayload.Actor.showable(e) && e.distanceToSqr(far) <= reach * reach);
        near.sort(Comparator.comparingDouble(e -> e.distanceToSqr(far)));
        int ahead = 0, behind = 0;
        List<BreachActorsPayload.Actor> shown = new ArrayList<>();
        for (Entity e : near) {
            boolean front = e.getBoundingBox().getCenter().z >= far.z;
            if (front ? ahead >= BreachActorsPayload.LIMIT / 2 : behind >= BreachActorsPayload.LIMIT / 2) continue;
            var actor = BreachActorsPayload.Actor.capture(city, e);
            if (actor == null) continue;
            shown.add(actor);
            if (front) ahead++; else behind++;
        }
        BreachActorsPayload payload = new BreachActorsPayload(view, shown);
        for (ServerPlayer p : members) PacketDistributor.sendToPlayer(p, payload);
    }
}
