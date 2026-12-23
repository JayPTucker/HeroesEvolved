package com.jayptucker.heroesevolved.reborn;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * The line round a main quest's place that nobody crosses without its team ({@link Team}): how far from the place somebody is,
 * who counts as there together, and putting whoever came too near back where they stood. {@link Ship} and {@link NoonTower} ask it.
 */
final class KeepOut {
    private KeepOut() {}

    /** How far {@code at} is from {@code place} across the ground, 0 over it; very far for somebody high above it or deep under. */
    static double off(AABB place, Vec3 at, double under, double over) {
        double y = at.y - place.minY;
        if (y < -under || y > over) return 1e6;
        return Math.hypot(Math.max(0, Math.max(place.minX - at.x, at.x - place.maxX)), Math.max(0, Math.max(place.minZ - at.z, at.z - place.maxZ)));
    }
    /** Everybody within {@code round} of it, whoever is inside it too. */
    static List<ServerPlayer> round(ServerLevel world, AABB place, double under, double over, double round) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : world.players()) if (p.isAlive() && !p.isSpectator() && off(place, p.position(), under, over) <= round) out.add(p);
        return out;
    }

    /** Open ground {@code far} from it, straight out past {@code at}; for somebody over it or in it, out past {@code front}, a point on its edge. */
    static Vec3 outside(ServerLevel world, AABB place, Vec3 at, Vec3 front, double far) {
        Vec3 edge = new Vec3(Math.clamp(at.x, place.minX, place.maxX), 0, Math.clamp(at.z, place.minZ, place.maxZ)), way = new Vec3(at.x - edge.x, 0, at.z - edge.z);
        if (way.lengthSqr() < .01) {
            Vec3 middle = place.getCenter();
            edge = front;
            way = new Vec3(front.x - middle.x, 0, front.z - middle.z);
            // (Square on to that side, not slanting off it.)
            way = Math.abs(way.x) / place.getXsize() > Math.abs(way.z) / place.getZsize() ? new Vec3(way.x, 0, 0) : new Vec3(0, 0, way.z);
        }
        way = way.normalize().scale(far);
        double x = edge.x + way.x, z = edge.z + way.z;
        // (Ground nobody has loaded has no height at all: it would put them under the world.)
        world.getChunk((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4);
        return new Vec3(x, world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z)), z);
    }

    /** {@code p} is at {@code to}, unhurt by getting there, and going {@code going}. */
    static void put(ServerLevel world, ServerPlayer p, Vec3 to, float yaw, Vec3 going) {
        p.stopRiding();
        p.teleportTo(world, to.x, to.y, to.z, yaw, p.getXRot());
        p.setPos(to);
        p.setDeltaMovement(going);
        p.hurtMarked = true;
        p.resetFallDistance();
    }
}
