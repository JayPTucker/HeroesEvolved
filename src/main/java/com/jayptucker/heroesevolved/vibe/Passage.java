package com.jayptucker.heroesevolved.vibe;

import com.jayptucker.heroesevolved.compat.ragdoll.RagdollLink;
import com.jayptucker.heroesevolved.network.BreachPassPayload;
import com.jayptucker.heroesevolved.network.BreachWalkPayload;
import com.jayptucker.heroesevolved.vibe.VibeBreaches.Gate;
import com.jayptucker.heroesevolved.vibe.VibeBreaches.Mouth;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundMoveVehiclePacket;
import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Going through a breach without a hitch (the user, December 2026: "make them smoother when it comes to walking through").
 *
 * <p>The server used to notice a player had crossed a mouth, a trip over the network late, and teleport them a fixed step
 * past the other one, standing still, looking where the server last knew. They saw themselves walk on past the door, then
 * snap. Now the player's own client carries them through on the very frame their eye meets the opening
 * ({@code client/BreachWalkClient}): the same place across the far mouth, the same way relative to it, the same speed, and no
 * packet to wait for. It says so ({@link BreachWalkPayload}) and the server checks and follows ({@link #follow}); if it never
 * hears, it moves them itself after {@link #WAIT} ticks. A game-test player has no client, so there it always does.
 *
 * <p>Everybody watching is told just before the body moves ({@link BreachPassPayload}), so their copy of it goes through the
 * door too. Without that a body seen from the side slid across the land from one mouth to the other.
 */
public final class Passage {
    /** Ticks the server lets a player's own client take them through before it does it for them. */
    static final int WAIT = 10;
    /** The least that is left of a pace after a tick: what a body on the ground, and one in the air, carries into the next. */
    private static final double GROUND = .546, AIR = .91;

    /** A player the server saw cross, whose client hasn't said so yet. */
    private record Wait(Gate gate, Mouth from, double side, long since) {}
    /** A traveler the client never took through: the server does it now. */
    record Due(double side) {}
    private record Step(ServerPlayer p, Vec3 at, Vec3 step) {}

    private static final Map<UUID, ServerPlayer> LEADS = new HashMap<>();
    private static final Map<UUID, Wait> WAITS = new HashMap<>();
    private static final Map<UUID, Step> STEPS = new HashMap<>();
    /** Where each ridden thing's middle was last tick, by the gate it is near (Wide Load). */
    private static final Map<Integer, Map<UUID, Vec3>> RIDDEN = new HashMap<>();

    private Passage() {}

    // ---- Who takes whom through

    /** From a client that has just been shown a breach: it will carry its own player through. */
    public static void ready(ServerPlayer p) { LEADS.put(p.getUUID(), p); }

    static boolean leads(LivingEntity t, Gate gate, Mouth from, Mouth to) {
        return t instanceof ServerPlayer p && LEADS.get(p.getUUID()) == p && from.level() == to.level() && VibeBreaches.sees(gate, from, p);
    }
    static boolean wait(LivingEntity t, Gate gate, Mouth from, double side, long now) {
        WAITS.putIfAbsent(t.getUUID(), new Wait(gate, from, side, now));
        return true;
    }
    static Due due(LivingEntity t, Gate gate, Mouth from, long now) {
        Wait w = WAITS.get(t.getUUID());
        if (w == null || w.gate != gate || w.from != from || now - w.since < WAIT) return null;
        WAITS.remove(t.getUUID());
        // Turned back, or went round it: they are not through.
        Vec3 off = t.getBoundingBox().getCenter().subtract(from.center());
        return off.dot(from.direction()) * w.side > 0 && off.lengthSqr() < 36 ? new Due(w.side) : null;
    }

    /** What the client said ({@code BreachWalkPayload}). Refused, they are put back where the server has them. */
    public static void walked(ServerPlayer p, int view, boolean back, Vec3 at, Vec3 velocity, float yaw, float pitch) {
        WAITS.remove(p.getUUID());
        if (!finite(at) || !finite(velocity) || !Float.isFinite(yaw) || !Float.isFinite(pitch)
                || !VibeBreaches.walked(p, view, back, at, velocity, yaw, pitch))
            p.connection.teleport(p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getXRot());
    }
    private static boolean finite(Vec3 v) { return Double.isFinite(v.x) && Double.isFinite(v.y) && Double.isFinite(v.z); }

    /** They are already there on their own screen: the server's copy joins them, and nothing is sent back to pull at them. */
    static boolean follow(ServerPlayer p, Vec3 at, Vec3 velocity, float yaw, float pitch) {
        // A step across the world in one tick is no crash, whatever a ragdoll mod makes of it.
        RagdollLink.ownMove(p, RagdollLink.PUT);
        p.absMoveTo(at.x, at.y, at.z, yaw, pitch);
        p.connection.resetPosition();
        p.serverLevel().getChunkSource().move(p);
        p.setDeltaMovement(velocity);
        p.hasImpulse = true;
        p.resetFallDistance();
        STEPS.remove(p.getUUID());
        return true;
    }

    // ---- Where they come out, and how fast

    /** How a body is moving now, whatever moves it: a player's own running never shows in the server's idea of their motion. */
    static Vec3 pace(LivingEntity t) {
        Step step = t instanceof ServerPlayer p ? STEPS.get(p.getUUID()) : null;
        return step == null || step.p != t ? t.getDeltaMovement() : pace(t, step.step);
    }
    /** The motion that carries a body on at the pace it was {@code measured} going in the last tick. */
    static Vec3 pace(LivingEntity t, Vec3 measured) {
        if (!(t instanceof ServerPlayer) || measured.lengthSqr() > 16) return t.getDeltaMovement();
        double kept = t.onGround() ? GROUND : AIR;
        Vec3 pushed = t.getDeltaMovement(), own = new Vec3(measured.x * kept, t.onGround() ? 0 : measured.y, measured.z * kept);
        return own.lengthSqr() > pushed.lengthSqr() ? own : pushed;
    }

    /**
     * The same place across {@code to} as a body at {@code feet} has across {@code from}, just past it on the side it was
     * heading for, moved on out of the opening only as far as it takes to fit. Null when there is no room at all.
     */
    static Vec3 arrival(LivingEntity t, Mouth from, Mouth to, double side, Vec3 feet) {
        double half = VibeBreaches.dimensions(t).height() / 2;
        Vec3 out = to.center().add(from.rotate(feet.add(0, half, 0).subtract(from.center()), to));
        double past = out.subtract(to.center()).dot(to.direction()) * side;
        if (past < .05) out = out.add(to.direction().scale((.05 - past) * side));
        if (VibeBreaches.openCenter(t, to)) for (double on = 0; on <= 1.25; on += .125) for (double lift : new double[]{0, .125, .3, .55, 1.05}) {
            Vec3 at = out.add(to.direction().scale(on * side)).add(0, lift - half, 0);
            if (VibeBreaches.clear(t, to.level(), VibeBreaches.dimensions(t).makeBoundingBox(at).deflate(.005))) return settle(t, to.level(), at, false);
        }
        Vec3 step = to.arrival(t, side);
        return VibeBreaches.openCenter(t, to) && VibeBreaches.safeArrival(t, to, step) ? step : null;
    }

    /**
     * Feet exactly on the floor there, on either side. The two mouths rarely stand at the very same height over their floors: a
     * hair above is in the air, a tick without a foothold that broke a runner's stride, and a hair below falls through the floor.
     * Whoever {@code walks} in walks out on the floor, up to a step down.
     */
    public static Vec3 settle(Entity t, Level level, Vec3 at, boolean walks) {
        double down = .01 + (walks ? t.maxUpStep() : 0);
        Vec3 over = at.add(0, .01, 0);
        double drop = Entity.collideBoundingBox(t, new Vec3(0, -down, 0), t.getBoundingBox().move(over.subtract(t.position())), level, List.of()).y;
        return walks && drop < 1e-5 - down ? at : over.add(0, drop, 0);
    }

    // ---- Telling whoever can see

    /** {@code t} is about to go through {@code from} and be at {@code at}: every client that has it carries its copy through. */
    static void tell(Gate gate, Mouth from, Entity t, Mouth to, Vec3 at, float yaw, float pitch, Vec3 velocity) {
        if (from.level() != to.level()) return;
        send(t, new BreachPassPayload(t.getId(), VibeBreaches.window(gate, from), at, yaw, pitch, velocity, 0), true);
    }
    /** The same, for a player whose own client has already done it. */
    static void seen(Gate gate, VibeBreaches.View window, ServerPlayer p, boolean back) {
        send(p, new BreachPassPayload(p.getId(), back ? -1 : window.id, p.position(), p.getYRot(), p.getXRot(), p.getDeltaMovement(), 0), false);
    }
    /** Their eye goes to {@code at} over {@code ticks} while their body is already there. */
    static void glide(ServerPlayer p, Vec3 at, int ticks) {
        send(p, new BreachPassPayload(p.getId(), -1, at, p.getYRot(), p.getXRot(), Vec3.ZERO, ticks), true);
    }
    private static void send(Entity t, CustomPacketPayload payload, boolean self) {
        try {
            if (self && t instanceof ServerPlayer) PacketDistributor.sendToPlayersTrackingEntityAndSelf(t, payload);
            else PacketDistributor.sendToPlayersTrackingEntity(t, payload);
        } catch (RuntimeException ignored) { /* A game-test fake player has no connection. */ }
    }

    // ---- Horses, boats and carts (Wide Load)

    /** What carries a rider goes through a wide door with them on it. */
    static void rides(Gate gate) {
        Map<UUID, Vec3> was = RIDDEN.getOrDefault(gate.id, Map.of()), next = new HashMap<>();
        for (Mouth from : gate.mouths()) {
            Mouth to = gate.next(from);
            for (Entity ride : from.level().getEntities((Entity) null, new AABB(from.center(), from.center()).inflate(10), e -> e.isVehicle() && !e.isPassenger() && !(e instanceof ServerPlayer))) {
                if (next.containsKey(ride.getUUID())) continue;
                Vec3 center = ride.getBoundingBox().getCenter(), before = was.get(ride.getUUID());
                next.put(ride.getUUID(), center);
                if (before == null || before.distanceToSqr(center) > 64 || from.level() != to.level()
                        || VibeGeometry.crossing(before, center, from.center(), from.direction(), gate.width(), gate.height()) == null) continue;
                double side = center.subtract(before).dot(from.direction()) < 0 ? -1 : 1, half = ride.getBbHeight() / 2;
                Vec3 out = to.center().add(from.rotate(center.subtract(from.center()), to)).add(to.direction().scale(side * .1)), at = null;
                for (double lift = 0; lift <= 1.25 && at == null; lift += .25)
                    if (from.level().noCollision(ride, ride.getBoundingBox().move(out.add(0, lift, 0).subtract(center)))) at = out.add(0, lift - half, 0);
                if (at == null) continue;
                float turn = to.yaw() - from.yaw();
                Vec3 velocity = from.rotate(center.subtract(before), to);
                tell(gate, from, ride, to, at, ride.getYRot() + turn, ride.getXRot(), velocity);
                ride.teleportTo(at.x, at.y, at.z);
                ride.setYRot(ride.getYRot() + turn);
                ride.setDeltaMovement(velocity);
                ride.hurtMarked = true;
                from.level().getChunkSource().broadcast(ride, new ClientboundTeleportEntityPacket(ride));
                if (ride.getControllingPassenger() instanceof ServerPlayer driver) driver.connection.send(new ClientboundMoveVehiclePacket(ride));
                for (Entity rider : ride.getIndirectPassengers()) if (rider instanceof ServerPlayer p) p.resetFallDistance();
                next.put(ride.getUUID(), ride.getBoundingBox().getCenter());
            }
        }
        RIDDEN.put(gate.id, next);
    }

    // ---- The world ticking

    static void tick(MinecraftServer server) {
        List<Gate> all = VibeBreaches.open();
        if (all.isEmpty()) { STEPS.clear(); WAITS.clear(); RIDDEN.clear(); return; }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) step(p);
        for (Gate gate : all) if (gate.owner.server == server && !server.getPlayerList().getPlayers().contains(gate.owner)) step(gate.owner);
        WAITS.values().removeIf(w -> !all.contains(w.gate));
        List<Integer> open = all.stream().map(gate -> gate.id).toList();
        RIDDEN.keySet().retainAll(open);
    }
    private static void step(ServerPlayer p) {
        Step was = STEPS.get(p.getUUID());
        Vec3 step = was == null || was.p != p || was.at.distanceToSqr(p.position()) > 16 ? Vec3.ZERO : p.position().subtract(was.at);
        STEPS.put(p.getUUID(), new Step(p, p.position(), step));
    }

    static void forget(ServerPlayer p) { WAITS.remove(p.getUUID()); STEPS.remove(p.getUUID()); LEADS.remove(p.getUUID(), p); }
    static void clear() { LEADS.clear(); WAITS.clear(); STEPS.clear(); RIDDEN.clear(); }

}
