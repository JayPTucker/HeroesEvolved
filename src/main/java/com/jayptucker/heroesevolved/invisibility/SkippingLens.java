package com.jayptucker.heroesevolved.invisibility;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Skipping Lens (Aegis, December 2026): you throw your lens at the foe you aim at, up to {@link ForceGeometry#SKIP_RANGE}
 * blocks away. It strikes, skips to the nearest other foe within {@link ForceGeometry#SKIP_REACH} blocks that it can
 * reach in a clear line, and so on, each foe once and {@link ForceGeometry#SKIP_STRIKES} in all, then flies back to your
 * hand. A boss is struck but never thrown.
 *
 * <p>The server keeps the drawing's schedule: each leg is flown in {@link ForceGeometry#skipTicks} ticks, sent as one
 * {@code FORCE_SKIP} piece bound to the foe it flies at, and the strike lands on the tick the drawn lens arrives. Each
 * strike is a force move's own blow ({@code ForceFieldService.hurt}): it obeys PvP.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class SkippingLens {
    private static final class Flight {
        final ServerPlayer owner; final ServerLevel level; final boolean unseen; final float damage;
        final Set<UUID> struck = new HashSet<>();
        /** The foe this leg flies at; null on the way home. */
        LivingEntity target; Vec3 from; long arrive; int strikes;
        Flight(ServerPlayer owner, boolean unseen, float damage) {
            this.owner = owner; this.level = owner.serverLevel(); this.unseen = unseen; this.damage = damage;
        }
    }
    private static final Map<UUID, Flight> FLIGHTS = new HashMap<>();

    private SkippingLens() {}

    /** The foe the throw would reach now, or null. */
    public static LivingEntity aim(ServerPlayer p) {
        return Targeting.livingEntityInSight(p, ForceGeometry.SKIP_RANGE, e -> ForceFieldService.foe(p, e));
    }

    /** One lens at a time: it must come home before it can be thrown again. */
    public static boolean canUse(ServerPlayer p) { return PowerRules.canAct(p) && !flying(p) && aim(p) != null; }

    static boolean cast(ServerPlayer p) {
        if (!PowerRules.canAct(p) || flying(p)) return false;
        LivingEntity t = aim(p);
        if (t == null) return false;
        boolean unseen = !Panes.shining(p);
        Flight f = new Flight(p, unseen, ForceGeometry.skipDamage(ForceFieldService.level(p)));
        FLIGHTS.put(p.getUUID(), f);
        launch(f, ForceFieldService.hand(p), t, f.level.getGameTime());
        // Drawn back across the body and thrown: the Push's thrust.
        ArmPosePayload.show(p, ArmPose.FORCE_PUSH, 10);
        ForceFieldService.sound(f.level, p.getEyePosition(), SoundEvents.WIND_CHARGE_THROW, .8F, 1.5F);
        ForceFieldService.sound(f.level, p.getEyePosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, .7F, 1.8F);
        InvisibilityService.gives(p);
        return true;
    }

    private static void launch(Flight f, Vec3 from, LivingEntity t, long now) {
        Vec3 to = ForceGeometry.bubbleCentre(t);
        int ticks = ForceGeometry.skipTicks(from.distanceTo(to));
        f.target = t; f.from = from; f.arrive = now + ticks;
        // Only the first leg leaves the hand: its seed names the thrower, so the art starts it at the visible palm.
        SetPiecePayload.sendSeeded(f.level, Piece.FORCE_SKIP, from, to, ticks, t, 0, f.strikes == 0 ? f.owner.getId() : -1 - f.strikes);
    }

    private static void home(Flight f, Vec3 from, long now) {
        int ticks = ForceGeometry.homeTicks(from.distanceTo(f.owner.getEyePosition()));
        f.target = null; f.from = from; f.arrive = now + ticks;
        SetPiecePayload.send(f.level, Piece.FORCE_SKIP_HOME, from, f.owner.getEyePosition(), ticks, f.owner);
    }

    static void tick(long time) {
        if (FLIGHTS.isEmpty()) return;
        for (Flight f : List.copyOf(FLIGHTS.values())) {
            ServerPlayer p = f.owner;
            if (FLIGHTS.get(p.getUUID()) != f) continue;
            if (p.isRemoved() || p.level() != f.level) { FLIGHTS.remove(p.getUUID(), f); continue; }
            if (time < f.arrive) continue;
            LivingEntity t = f.target;
            if (t == null) {
                // Caught: the palms come up to take it back.
                FLIGHTS.remove(p.getUUID(), f);
                ArmPosePayload.show(p, ArmPose.FORCE_SHIELD, 6);
                ForceFieldService.sound(f.level, p.getEyePosition(), SoundEvents.AMETHYST_BLOCK_CHIME, .9F, 1.6F);
                continue;
            }
            Vec3 at = t.isAlive() && t.level() == f.level ? ForceGeometry.bubbleCentre(t) : f.from;
            if (t.isAlive() && t.level() == f.level) strike(f, t);
            if (FLIGHTS.get(p.getUUID()) != f) continue;
            LivingEntity next = f.strikes < ForceGeometry.SKIP_STRIKES ? next(f, at) : null;
            if (next != null) launch(f, at, next, time);
            else home(f, at, time);
        }
    }

    private static void strike(Flight f, LivingEntity t) {
        ServerPlayer p = f.owner;
        f.struck.add(t.getUUID());
        f.strikes++;
        Vec3 dir = ForceGeometry.bubbleCentre(t).subtract(f.from);
        dir = dir.lengthSqr() < 1e-4 ? p.getLookAngle() : dir.normalize();
        // Each foe is struck once a throw, so its ordinary hurt cooldown is no shield against this one blow.
        t.invulnerableTime = 0;
        // Only the first of them comes from nowhere.
        ForceFieldService.hurt(p, t, (float) (f.damage * Panes.nowhere(p, f.unseen && f.strikes == 1)));
        if (!Signatures.boss(t)) ForceFieldService.throwAway(t, dir.multiply(1, 0, 1).scale(.45).add(0, .25, 0));
        ForceFieldService.sound(f.level, t.getEyePosition(), SoundEvents.AMETHYST_BLOCK_HIT, 1.2F, 1.2F + .1F * f.strikes);
        ForceFieldService.sound(f.level, t.getEyePosition(), SoundEvents.PLAYER_ATTACK_STRONG, .7F, 1.3F);
    }

    /** The nearest foe it hasn't struck within its skip, in a clear line from where it is. */
    private static LivingEntity next(Flight f, Vec3 at) {
        double reach = ForceGeometry.SKIP_REACH;
        return f.level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(reach),
                        e -> e != f.owner && !f.struck.contains(e.getUUID()) && ForceFieldService.foe(f.owner, e)
                                && ForceGeometry.bubbleCentre(e).distanceToSqr(at) <= reach * reach
                                && Signatures.clear(f.level, at, ForceGeometry.bubbleCentre(e)))
                .stream().min(Comparator.comparingDouble(e -> ForceGeometry.bubbleCentre(e).distanceToSqr(at))).orElse(null);
    }

    /** Whether this player's lens is out (tests, the HUD). */
    public static boolean flying(ServerPlayer p) { return FLIGHTS.containsKey(p.getUUID()); }
    /** How many foes this throw has struck so far (tests). */
    public static int strikes(ServerPlayer p) { Flight f = FLIGHTS.get(p.getUUID()); return f == null ? 0 : f.strikes; }

    public static void forget(ServerPlayer p) { FLIGHTS.remove(p.getUUID()); }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) { FLIGHTS.clear(); }
}
