package com.jayptucker.heroesevolved.pyro;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.flight.FlightService;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.pyro.PyroMoves.Move;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Firestorm: a ring of fire that burns whoever crosses it, climbs into walls while the key is held, and uses up the air inside.
 * Sneaking, the lid shuts on it and everyone in there goes dark together.
 */
final class Storms {
    private Storms() {}

    static boolean press(ServerPlayer p, Press how) {
        if (how == Press.SNEAK) return lid(p);
        if (how == Press.SPRINT) {
            PyroMoves.pose(p, ArmPose.FIRE_RELEASE, 12);
            PyroMoves.sound(p, p.position(), SoundEvents.FIRECHARGE_USE, 1.1F, .9F);
            Casts.start(new Hoop(p));
            return true;
        }
        LivingEntity foe = how == Press.DODGE ? PyroMoves.attacker(p, 16) : null;
        Vec3 at = foe != null ? foe.position() : how == Press.AIR ? p.position() : aimed(p, 20);
        Ring was = standing(p);
        if (was != null) was.stop();
        PyroMoves.pose(p, ArmPose.FIRE_SWEEP, 18);
        PyroMoves.sound(p, at, SoundEvents.FIRECHARGE_USE, 1.2F, .6F);
        Ring ring = new Ring(p, at, how, foe);
        Casts.start(ring);
        ring.shown();
        return true;
    }

    /** The ground they look at, out to {@code reach}. */
    static Vec3 aimed(ServerPlayer p, double reach) {
        Vec3 eye = p.getEyePosition();
        BlockHitResult hit = p.serverLevel().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(reach)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (hit.getType() == HitResult.Type.BLOCK && hit.getDirection() == Direction.UP) return hit.getLocation();
        Vec3 over = hit.getLocation().subtract(p.getLookAngle().scale(.4));
        Vec3 ground = FlightService.ground(p.serverLevel(), over, 1, 24);
        return ground != null ? ground : p.position();
    }

    static Ring standing(ServerPlayer p) { return Casts.running(p, Ring.class); }

    /** Real fire here and there round a point, where a server allows it. */
    static void scorch(ServerPlayer p, Vec3 at, double radius, int points) {
        PyroService.igniteCircle(p, at, radius, points, PyroService.isBlue(p));
    }

    static final class Ring extends PyroMoves.Fire {
        Vec3 at;
        final Press how;
        private LivingEntity on;
        private double radius = PyroGeometry.RING;
        private boolean walls, landed;
        /** Loose Ring: which way it was kicked. */
        private Vec3 rolls;
        private int lid = -1, rolled;
        private final Map<UUID, Integer> burned = new HashMap<>(), within = new HashMap<>();

        Ring(ServerPlayer p, Vec3 at, Press how, LivingEntity on) {
            super(p); this.at = at; this.how = how; this.on = on;
            if (how == Press.DODGE) radius = 1.5; else if (how == Press.AIR) radius = 2.8;
        }
        @Override protected boolean loose() { return true; }
        double radius() { return radius; }
        boolean walls() { return walls; }
        private boolean up() { return age > PyroGeometry.STORM_WARNING; }

        void shown() { PyroMoves.show(p, Piece.PYRO_FIRESTORM_PRIME, at, at, PyroMoves.hue(p, radius), how == Press.AIR ? p : null); }

        @Override protected boolean tick() {
            if (!level.hasChunkAt(BlockPos.containing(at))) return false;
            if (how == Press.AIR && !landed) {
                // It falls with them, and lands when they do.
                at = p.position();
                if (age % 6 == 0) PyroMoves.show(p, Piece.PYRO_FIRESTORM, at, at, PyroMoves.hue(p, 1.3), p);
                if (!p.onGround()) return age < 100;
                landed = true; age = PyroGeometry.STORM_WARNING;
                p.resetFallDistance();
                PyroMoves.show(p, Piece.PYRO_SWEEP_KICK, at, at, PyroMoves.hue(p, radius), null);
                for (LivingEntity t : StyleHits.foes(p, at.add(0, .6, 0), radius + .5)) PyroService.burn(p, t, PyroMoves.damage(p, 3), 5);
            }
            if (age <= PyroGeometry.STORM_WARNING) {
                if (on != null && on.isAlive() && age < 6) at = on.position();
                // The mark stands until the fire does, with no gap between them.
                if (age == 5) shown();
                if (age == PyroGeometry.STORM_WARNING) {
                    scorch(p, at, radius, 14);
                    PyroMoves.sound(p, at, SoundEvents.BLAZE_SHOOT, 1.3F, .65F);
                }
                return true;
            }
            if (lid >= 0) {
                if (++lid < PyroGeometry.LID) return true;
                int held = 0;
                boolean kiln = PyroMoves.has(p, "kiln");
                for (LivingEntity t : inside(1)) {
                    if (!t.isOnFire()) PyroService.kindle(p, t, 3);
                    if (Embers.starve(p, t, t.getRemainingFireTicks(), kiln && held < 3)) held++;
                }
                return false;
            }
            if (rolls != null && !roll()) return false;
            if (!walls && how == Press.TAP && Press.held(p, Move.STORM.key) && age > PyroGeometry.STORM_WARNING + 2) {
                walls = true; radius = PyroGeometry.WALLS;
                PyroMoves.sound(p, at, SoundEvents.FIRECHARGE_USE, 1.3F, .45F);
            }
            if ((age - PyroGeometry.STORM_WARNING) % 8 == 1) PyroMoves.show(p, Piece.PYRO_FIRESTORM, at, at, PyroMoves.hue(p, radius), null, walls ? 1 : 0);
            if (age % 4 == 0) {
                for (LivingEntity t : inside(.6)) {
                    double out = t.position().subtract(at).horizontalDistance();
                    // The fire is the ring itself: crossing it burns, and standing in it goes on burning.
                    if (out > radius - 1.1 && age - burned.getOrDefault(t.getUUID(), -100) > 15) {
                        burned.put(t.getUUID(), age);
                        PyroService.burn(p, t, PyroMoves.damage(p, 2), 5);
                    }
                    if (walls) {
                        if (out > radius - .9) Casts.move(t, at.subtract(t.position()).multiply(1, 0, 1).normalize().scale(.24).add(0, .06, 0));
                        // Short of air: after two seconds in there whatever is burning goes out by itself.
                        if (within.merge(t.getUUID(), 4, Integer::sum) >= PyroGeometry.AIRLESS && t.isOnFire()) { Embers.starve(p, t); within.put(t.getUUID(), 0); }
                    }
                }
                PyroService.eatProjectiles(p, at.add(0, 1, 0), radius, false);
                com.jayptucker.heroesevolved.expansion.PowerReactions.firestorm(p, level, at, radius);
            }
            if (age % 20 == 0) PyroMoves.sound(p, at, SoundEvents.FIRE_AMBIENT, 1, .8F);
            return age < PyroGeometry.RING_STANDS + (walls ? 50 : 0);
        }

        java.util.List<LivingEntity> inside(double more) {
            return level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(radius + more, 3, radius + more),
                    t -> PyroService.hostile(p, t) && t.position().subtract(at).horizontalDistance() < radius + more && PyroService.visibleFrom(level, at, t));
        }

        void shut() {
            if (lid >= 0) return;
            lid = 0; age = Math.max(age, PyroGeometry.STORM_WARNING + 1);
            PyroMoves.show(p, Piece.PYRO_LID, at, at.add(0, 1, 0), radius, null);
            PyroMoves.sound(p, at, SoundEvents.FIRE_EXTINGUISH, 1.3F, .5F);
            PyroMoves.sound(p, at, SoundEvents.IRON_TRAPDOOR_CLOSE, .9F, .5F);
        }

        /** Loose Ring: kicked, it rolls away by itself until it hits something. */
        boolean kick(Vec3 way) {
            if (rolls != null || !up() || lid >= 0 || !PyroMoves.has(p, "loose_ring")) return false;
            rolls = way.multiply(1, 0, 1).normalize().scale(.55);
            PyroMoves.sound(p, at, SoundEvents.BLAZE_SHOOT, 1.1F, .8F);
            return true;
        }
        private boolean roll() {
            Vec3 next = at.add(rolls), chest = at.add(0, 1, 0);
            Vec3 ground = FlightService.ground(level, next.add(0, 1.2, 0), 0, 5);
            boolean stopped = ++rolled > 60 || ground == null || !StyleHits.exposed(p, chest, chest.add(rolls.normalize().scale(radius)));
            if (!stopped) {
                at = new Vec3(next.x, ground.y, next.z);
                if (age % 3 == 0) PyroMoves.show(p, Piece.PYRO_FIRESTORM, at, at, PyroMoves.hue(p, radius), null, 2);
                return true;
            }
            for (LivingEntity t : inside(1)) PyroService.burn(p, t, PyroMoves.damage(p, 4), 5);
            PyroMoves.show(p, Piece.PYRO_BURST, at, at, PyroMoves.hue(p, radius + .5), null);
            PyroMoves.sound(p, at, SoundEvents.GENERIC_EXPLODE.value(), .9F, 1.2F);
            return false;
        }
    }

    /** Shut the lid: everything inside goes dark together. */
    private static boolean lid(ServerPlayer p) {
        Ring ring = standing(p);
        if (ring == null) return false;
        PyroMoves.pose(p, ArmPose.PYRO_LID, 18);
        ring.shut();
        return true;
    }

    /** A kick or a sweep that meets their own ring. */
    static boolean kicked(ServerPlayer p, Vec3 from, double reach) {
        Ring ring = standing(p);
        if (ring == null || ring.at.subtract(from).horizontalDistance() > reach + ring.radius || Math.abs(ring.at.y - from.y) > 3) return false;
        return ring.kick(ring.at.subtract(p.position()));
    }

    /** It rolls ahead of them like a hoop, on its edge. */
    static final class Hoop extends PyroMoves.Fire {
        private Vec3 at; private final Vec3 way;
        private final Set<UUID> hit = new HashSet<>();
        Hoop(ServerPlayer p) { super(p); way = StyleHits.level(p); at = p.position().add(way.scale(1.4)); }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            Vec3 next = at.add(way.scale(.78));
            Vec3 chest = at.add(0, 1, 0);
            Vec3 ground = FlightService.ground(level, next.add(0, 1.3, 0), 0, 6);
            if (ground == null || !StyleHits.exposed(p, chest, chest.add(way.scale(1.3)))) { ended(); return false; }
            next = new Vec3(next.x, ground.y, next.z);
            PyroMoves.show(p, Piece.PYRO_HOOP, at, next, PyroMoves.hue(p, PyroGeometry.HOOP), null, age);
            at = next;
            for (LivingEntity t : StyleHits.foes(p, at.add(0, 1, 0), 1.5)) if (hit.add(t.getUUID())) {
                PyroService.burn(p, t, PyroMoves.damage(p, 4), 5);
                StyleHits.shove(t, way.scale(.4).add(0, .3, 0));
            }
            if (age % 6 == 0) { PyroMoves.sound(p, at, SoundEvents.BLAZE_BURN, .7F, 1.2F); PyroService.ignite(p, level, BlockPos.containing(at), PyroService.isBlue(p)); }
            if (age >= PyroGeometry.HOOP_ROLLS) { ended(); return false; }
            return true;
        }
        private void ended() {
            PyroMoves.show(p, Piece.PYRO_BURST, at, at, PyroMoves.hue(p, 1.6), null);
            for (LivingEntity t : StyleHits.foes(p, at.add(0, .8, 0), 2)) if (hit.add(t.getUUID())) PyroService.burn(p, t, PyroMoves.damage(p, 3), 4);
        }
    }
}
