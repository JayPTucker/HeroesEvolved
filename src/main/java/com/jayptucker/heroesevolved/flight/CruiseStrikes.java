package com.jayptucker.heroesevolved.flight;

import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * What flying does to whatever is in the way, with no key pressed. <b>The barrier's shockwave:</b> a boom ({@link SoundBarrier}) throws
 * every foe within {@link #SHOCK_RADIUS} out from the flight path and staggers them, for no damage; while the barrier is ready to
 * break, a collar of condensation tightens ahead of the flyer as they near it. <b>Flying into somebody</b> is a blow like any other:
 * it's worth how far they've fallen, and costs half of it ({@link Height#blow}).
 */
public final class CruiseStrikes {
    private CruiseStrikes() {}

    // ------------------------------------------------------------------ the barrier's shockwave
    /** Foes this far from where the barrier broke are thrown. */
    public static final double SHOCK_RADIUS = 6;
    /** Ticks of the stagger (Slowness III) the shockwave leaves. */
    public static final int SHOCK_STAGGER = 30;
    /**
     * From this speed (blocks a tick) up to the barrier, the collar of a boom to come tightens ahead of a ready flyer:
     * not there at the second cruise speed (1.6), closing as the flyer speeds up to the third (2.5).
     */
    public static final double SHOCK_WARN = 1.8;

    // ------------------------------------------------------------------ ram
    /** Slowest travel (blocks a tick) that counts as flying into somebody, and not bumping them. */
    public static final double RAM_MIN_SPEED = 1.2;
    /** Ticks before the same foe can be rammed again. */
    public static final int RAM_REHIT = 20;
    /** Ticks of travel averaged into the speed the ram reads (packets bunch, as for the barrier). */
    static final int WINDOW = 3;

    // ------------------------------------------------------------------ state

    /** One flyer's last few steps and the foes they have just hit. */
    private static final class Flyer {
        final double[] window = new double[WINDOW];
        int samples;
        final Map<UUID, Long> rammed = new HashMap<>();
    }

    private static final Map<UUID, Flyer> FLYERS = new HashMap<>();

    /**
     * Who flying fast may knock about: only someone in a fight with the flyer ({@code SuperMeter.foe}: a monster, a
     * villain, a mob that has turned on them, a player they may fight) whom Flight may hurt. These come from flying
     * itself, so a flight low over a village or a pasture never bowls over the villagers or the cows.
     */
    static boolean foe(ServerPlayer player, LivingEntity target) {
        return FlightSkillService.hostile(player, target) && com.jayptucker.heroesevolved.combat.SuperMeter.foe(player, target);
    }

    // ------------------------------------------------------------------ the barrier's shockwave

    /** The barrier broke at {@code center} with the flyer going {@code direction}: foes round it are thrown and staggered. */
    static void shockwave(ServerPlayer player, Vec3 center, Vec3 direction) {
        ServerLevel level = player.serverLevel();
        Vec3 path = direction.lengthSqr() < 1e-6 ? Vec3.ZERO : direction.normalize();
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(SHOCK_RADIUS),
                t -> t != player && foe(player, t) && player.hasLineOfSight(t)
                        && t.getBoundingBox().getCenter().distanceToSqr(center) <= SHOCK_RADIUS * SHOCK_RADIUS)
                .stream().limit(24).toList()) {
            Vec3 body = target.getBoundingBox().getCenter();
            // Out from the path, not from the point: a flyer going past throws what is beside them aside.
            Vec3 off = body.subtract(center);
            Vec3 away = off.subtract(path.scale(off.dot(path) * .6)).multiply(1, 0, 1);
            if (away.lengthSqr() < 1e-4) away = new Vec3(-path.z, 0, path.x);
            double near = 1 - .5 * Math.sqrt(body.distanceToSqr(center)) / SHOCK_RADIUS;
            double resist = Math.max(.3, 1 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) * .6);
            // Photographed at 1.15 the husks only rocked on their heels: thrown, they must clearly leave their spot.
            Vec3 throwVelocity = away.normalize().scale(1.5 * near * resist).add(0, (.35 + .2 * near) * resist, 0);
            Signatures.fling(target, throwVelocity);
            if (target instanceof ServerPlayer other && !Signatures.boss(target))
                other.connection.send(new ClientboundSetEntityMotionPacket(other));
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, SHOCK_STAGGER, 2, false, false, true), player);
            // The struck side answers: a small front of pressed air on the face the boom reached.
            SetPiecePayload.send(level, Piece.FLIGHT_IMPACT, body, body.subtract(away.normalize()),
                    (float) (.7 + .4 * near), null);
        }
    }

    // ------------------------------------------------------------------ each tick of a flight

    /**
     * A tick of flight from {@code from} to {@code to} (the real travel, as the server saw it): a ram for each foe the
     * body passed through, and a vortex if the flyer is carving a tight turn low over the ground. Only cruise rams and
     * leaves vortices ({@code cruising}): a dash, a roll or a dive has its own hits.
     */
    public static void travel(ServerPlayer player, Vec3 from, Vec3 to, boolean cruising) {
        Vec3 step = to.subtract(from);
        double travelled = step.length();
        if (travelled > 30) return; // a teleport, not a flight
        Flyer flyer = FLYERS.computeIfAbsent(player.getUUID(), id -> new Flyer());
        flyer.window[flyer.samples++ % WINDOW] = travelled;
        double speed = 0;
        for (int i = 0, n = Math.min(flyer.samples, WINDOW); i < n; i++) speed += flyer.window[i] / n;
        if (!cruising) return;
        long now = player.serverLevel().getGameTime();
        flyer.rammed.values().removeIf(at -> now - at >= RAM_REHIT);
        if (speed < RAM_MIN_SPEED || travelled < .05) return;
        Set<UUID> struck = new HashSet<>(flyer.rammed.keySet());
        if (!FlightMoves.ram(player, from, to, struck)) return;
        for (UUID id : struck) flyer.rammed.putIfAbsent(id, now);
        com.jayptucker.heroesevolved.network.CameraShakePayload.sendAround(player.serverLevel(), to, 16, .3F, 6);
    }

    /** Forgets a flyer (logout, death, a new dimension, the power lost). */
    public static void forget(ServerPlayer player) { FLYERS.remove(player.getUUID()); }
    /** The server is stopping: nothing may keep its level. */
    public static void clear() { FLYERS.clear(); }
}
