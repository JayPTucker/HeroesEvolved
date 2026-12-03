package com.jayptucker.heroesevolved.invisibility;

import com.jayptucker.heroesevolved.ability.ProjectileRanges;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * The shapes of the force fields, shared by the server (what blocks, holds and hits) and {@code ForceArt} (what is
 * drawn), so the picture never lies about the field.
 */
public final class ForceGeometry {
    private ForceGeometry() {}

    /** How far in front of the eyes the Lens Shield stands, and its half-width (Wide Lens adds half again). */
    public static final double SHIELD_DISTANCE = 1.15, SHIELD_RADIUS = 1.45, WIDE_SHIELD_RADIUS = 2.15;
    /** How far the shield's centre bows out toward the threat: the lens's sag at its middle. */
    public static final double SHIELD_SAG = 0.32;
    /** Force Push: the wave's speed in blocks a tick, its reach (Hard Push reaches farther) and its half-width. */
    public static final double PUSH_SPEED = 2.6, PUSH_RANGE = ProjectileRanges.FORCE_PUSH, HARD_PUSH_RANGE = ProjectileRanges.HARD_FORCE_PUSH, PUSH_RADIUS = 1.9;
    /** The Force Barrier's height in blocks. */
    public static final int WALL_HEIGHT = 4;
    /** Force Nova's reach. */
    public static final double NOVA_RADIUS = 12;
    /** Shelter bubbles cover friends this close to the caster. */
    public static final double SHELTER_REACH = 3.5;
    /** A variant flag packed into a set piece's scale (all real sizes stay well below it). */
    public static final float SHELTER_FLAG = 32;

    /** The middle of the Lens Shield for a player looking along {@code look} from {@code eye}. */
    public static Vec3 shieldCentre(Vec3 eye, Vec3 look) { return eye.add(look.scale(SHIELD_DISTANCE)); }

    /** Whether a point lies on the shield's face: in front of it, near its plane and within its radius. */
    public static boolean onShield(Vec3 eye, Vec3 look, double radius, Vec3 point, double thickness) {
        Vec3 centre = shieldCentre(eye, look), offset = point.subtract(centre);
        double along = offset.dot(look);
        double across = offset.subtract(look.scale(along)).length();
        return across <= radius && along >= -thickness && along <= thickness + SHIELD_SAG;
    }

    /** Whether a threat coming from {@code from} meets the shield's face (it covers about 70° each side of the aim). */
    public static boolean shieldFaces(Vec3 eye, Vec3 look, Vec3 from) {
        Vec3 to = from.subtract(eye);
        return to.lengthSqr() < 1e-6 || to.normalize().dot(look) > 0.34;
    }

    /** The longest Force Bridge, in blocks along its heading. */
    public static final int BRIDGE_REACH = 12;

    /**
     * A Force Bridge's heading: one of the eight compass and diagonal directions, as one step on the block grid
     * ({@code x} and {@code z} each −1, 0 or 1).
     */
    public record Heading(int x, int z) {
        /** The heading nearest a horizontal direction. */
        public static Heading of(double dx, double dz) {
            int octant = Math.floorMod((int) Math.round(Math.atan2(dz, dx) / (Math.PI / 4)), 8);
            return new Heading((int) Math.round(Math.cos(octant * Math.PI / 4)), (int) Math.round(Math.sin(octant * Math.PI / 4)));
        }
        /** The heading nearest where a player with this yaw faces. */
        public static Heading ofYaw(float yaw) {
            double r = Math.toRadians(yaw);
            return of(-Math.sin(r), Math.cos(r));
        }
        public boolean diagonal() { return x != 0 && z != 0; }
        /** How far one step goes across the ground: a block, or about 1.41 on a diagonal. */
        public double stride() { return diagonal() ? Math.sqrt(2) : 1; }
        /** How many steps a full-length bridge takes on this heading (twelve, or eight on a diagonal). */
        public int steps() { return (int) Math.round(BRIDGE_REACH / stride()); }
    }

    /**
     * How far a bridge rises each step for a look {@code pitch} (degrees, negative is up): the look's own angle, so
     * a diagonal bridge climbs as steeply as a straight one, up to 45 degrees; nearly level looks lay it flat.
     */
    public static double bridgeSlope(Heading h, float pitch) {
        double rise = Mth.clamp(Math.tan(Math.toRadians(-pitch)), -1, 1);
        return Math.abs(rise) < .15 ? 0 : rise * h.stride();
    }

    /**
     * One cell of a Force Bridge. The bridge runs along {@code h} from {@code origin} (the walker's feet over the
     * first step), rising {@code slope} blocks per step; {@code lane} is −1, 0 or 1 across its width. Straight, the
     * lanes sit side by side. On a diagonal the step's own cell is joined by the two cells that fill the corners
     * behind it ({@code lane} −1 and 1), so the span is a solid band you can walk, and each of those sits half a step
     * back, so even a 45-degree diagonal climbs no more than a block from one cell to the next. The client rebuilds the
     * same cells from the piece's origin and target, so the drawn steps are the solid ones.
     */
    public static BlockPos bridgeCell(Vec3 origin, Heading h, double slope, int i, int lane) {
        int dx, dz; double along = i;
        if (h.diagonal()) {
            dx = lane < 0 ? 0 : lane > 0 ? -h.x : 0; dz = lane < 0 ? -h.z : 0;
            if (lane != 0) along -= .5;
        } else { dx = -h.z * lane; dz = h.x * lane; }
        return BlockPos.containing(origin.x + h.x * i + dx, 0, origin.z + h.z * i + dz).atY(Mth.floor(origin.y + slope * along + 1e-4) - 1);
    }

    /**
     * Where a bridge's piece ends: one step past its last, so the heading always reads from origin to target, even
     * for a one-step span. {@link #bridgeSpan} reads it back.
     */
    public static Vec3 bridgeEnd(Vec3 origin, Heading h, double slope, int steps) {
        return origin.add(h.x * steps, slope * steps, h.z * steps);
    }
    /** The heading, slope and number of steps of a bridge drawn from {@code origin} to {@code end}. */
    public record Span(Vec3 origin, Heading heading, double slope, int length) {}
    public static Span bridgeSpan(Vec3 origin, Vec3 end) {
        Vec3 d = end.subtract(origin);
        int steps = (int) Math.round(Math.max(Math.abs(d.x), Math.abs(d.z)));
        if (steps == 0) return new Span(origin, new Heading(0, -1), 0, 1);
        return new Span(origin, Heading.of(d.x, d.z), d.y / steps, steps);
    }

    /** The radius of a bubble round this body: a sphere that clears its bounding box with a little room. */
    public static double bubbleRadius(Entity e) {
        double w = e.getBbWidth(), h = e.getBbHeight();
        return Mth.clamp(Math.sqrt(w * w + h * h) * 0.5 + 0.35, 0.8, 3.5);
    }

    /** The bubble's centre: the middle of the body. */
    public static Vec3 bubbleCentre(Entity e) { return e.position().add(0, e.getBbHeight() * 0.5, 0); }

    /** How a crushed bubble shrinks: from its full size to 35% over {@code ticks}, slowing as it closes. */
    public static double crushScale(float age, float ticks) {
        float k = Mth.clamp(age / ticks, 0, 1);
        return 1 - 0.65 * (1 - (1 - k) * (1 - k));
    }
}
