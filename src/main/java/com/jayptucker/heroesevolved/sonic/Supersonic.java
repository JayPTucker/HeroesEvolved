package com.jayptucker.heroesevolved.sonic;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Supersonic (Resonant Breaker, December 2026, in Wider Shatter's old place): she throws a scream behind her and
 * outruns it. The dash ({@link StyleMotion#dash}, pushed each tick so ground friction can't eat it) flings her up to
 * {@link SonicGeometry#SUPERSONIC_REACH} blocks along her heading, and the path is planned and fixed the moment she goes
 * ({@link SpeedService#sweptFrom}: as far as her body fits). The path is drawn at once as a trail of held air, the
 * telegraph; from {@link SonicGeometry#SUPERSONIC_BOOM} ticks the boom runs down it at
 * {@link SonicGeometry#SUPERSONIC_BOOM_SPEED} blocks a tick, and each foe still on it is struck as the boom reaches its
 * point ({@link SonicGeometry#supersonicBoomAt}, the drawing's own timing): 3 + tier, thrown aside (never a boss) and
 * left Ringing. Stepping off the trail before the boom arrives beats it. Her landing is cushioned.
 *
 * <p>The run keeps its {@code ServerPlayer} and ticks on the server tick ({@code SonicSkills.tick}), so game-test
 * players run it too.
 */
public final class Supersonic {
    private static final int MAX_STRUCK = 24;

    static final class Run {
        final ServerPlayer owner; final ServerLevel level; final Vec3 from, to; final long start; final int tier;
        final Set<UUID> struck = new HashSet<>();
        Run(ServerPlayer owner, Vec3 from, Vec3 to, long start, int tier) {
            this.owner = owner; this.level = owner.serverLevel(); this.from = from; this.to = to; this.start = start; this.tier = tier;
        }
        double length() { return from.distanceTo(to); }
    }
    private static final Map<UUID, Run> RUNS = new HashMap<>();

    private Supersonic() {}

    /** Level along her look: where she goes. */
    static Vec3 heading(ServerPlayer p) {
        Vec3 look = p.getLookAngle().multiply(1, 0, 1);
        if (look.lengthSqr() < 1e-4) look = Vec3.directionFromRotation(0, p.getYRot()).multiply(1, 0, 1);
        return look.normalize();
    }

    /** Where the dash would end now: as far along her heading as her body fits, up to the reach. */
    static Vec3 end(ServerPlayer p) {
        return SpeedService.sweptFrom(p, p.position(), heading(p).scale(SonicGeometry.SUPERSONIC_REACH), point -> true, true);
    }

    /** A wall right in front leaves nowhere to go: refused before anything is paid. */
    public static boolean canUse(ServerPlayer p) {
        return !running(p) && !p.isPassenger() && end(p).distanceTo(p.position()) >= 2;
    }

    static boolean start(ServerPlayer p, int tier) {
        if (!canUse(p)) return false;
        Vec3 dir = heading(p), feet = p.position(), stop = end(p);
        double length = stop.distanceTo(feet);
        Vec3 chest = new Vec3(0, p.getBbHeight() * .55, 0);
        ServerLevel level = p.serverLevel();
        Run run = new Run(p, feet.add(chest), stop.add(chest), now(p), tier);
        RUNS.put(p.getUUID(), run);
        boolean airborne = !p.onGround();
        StyleMotion.dash(p, dir.scale(length / SonicGeometry.SUPERSONIC_TICKS), airborne ? 0 : .06,
                SonicGeometry.SUPERSONIC_TICKS, SonicGeometry.SUPERSONIC_TICKS + 2, false, airborne);
        StyleMotion.cushion(p, SonicGeometry.SUPERSONIC_TICKS + 30);
        // Head first and streamlined, the chest leading: the dive's body, laid level.
        ArmPosePayload.show(p, ArmPose.SONIC_DIVE, SonicGeometry.SUPERSONIC_TICKS + 4);
        SonicGeometry.show(level, Piece.SONIC_SUPERSONIC, run.from, run.to, 1, p);
        SonicService.voice(p, true);
        SonicService.sound(level, feet, SoundEvents.WIND_CHARGE_BURST.value(), 1.0F, 0.8F);
        // The scream thrown back blows the dust behind her flat.
        SonicService.kickDust(level, run.from, dir.reverse(), 3.5, 4);
        CameraShakePayload.sendAround(level, feet, 10, .12F, 6);
        return true;
    }

    /** Whether a boom is still on its way behind her. */
    public static boolean running(ServerPlayer p) { return RUNS.containsKey(p.getUUID()); }

    /** The run in flight (tests read its fixed path). */
    static Run run(ServerPlayer p) { return RUNS.get(p.getUUID()); }

    static void tick(long now) {
        if (RUNS.isEmpty()) return;
        for (var entry : List.copyOf(RUNS.entrySet())) {
            Run run = entry.getValue();
            if (RUNS.get(entry.getKey()) != run) continue;
            ServerPlayer p = run.owner;
            if (!p.isAlive() || p.isRemoved() || p.serverLevel() != run.level || !SonicService.singer(p)) {
                RUNS.remove(entry.getKey(), run);
                continue;
            }
            long age = now - run.start;
            if (age < SonicGeometry.SUPERSONIC_BOOM) continue;
            if (age == SonicGeometry.SUPERSONIC_BOOM) {
                SonicService.sound(run.level, run.from, SoundEvents.WARDEN_SONIC_BOOM, 0.7F, 1.35F);
                SonicService.sound(run.level, run.from, SoundEvents.GENERIC_EXPLODE.value(), 0.45F, 1.6F);
                CameraShakePayload.sendAround(run.level, run.from.lerp(run.to, .5), 14, .2F, 8);
                Vec3 path = run.to.subtract(run.from);
                if (path.lengthSqr() > 1e-4) SonicService.kickDust(run.level, run.from, path.normalize(), run.length(), 3);
            }
            boom(run, age);
            if (age >= SonicGeometry.supersonicBoomAt(run.length())) RUNS.remove(entry.getKey(), run);
        }
    }

    /** The boom this tick: every foe still on the path whose point the boom has reached is struck, once. */
    private static void boom(Run run, long age) {
        Vec3 path = run.to.subtract(run.from);
        double length = path.length();
        Vec3 dir = length < 1e-4 ? heading(run.owner) : path.scale(1 / length);
        double width = SonicGeometry.SUPERSONIC_WIDTH;
        AABB box = new AABB(run.from, run.to).inflate(width + 1, 2.5, width + 1);
        for (LivingEntity t : run.level.getEntitiesOfClass(LivingEntity.class, box,
                t -> SonicService.canHit(run.owner, t) && !run.struck.contains(t.getUUID()))) {
            if (run.struck.size() >= MAX_STRUCK) return;
            Vec3 mid = t.getBoundingBox().getCenter();
            double along = Math.clamp(mid.subtract(run.from).dot(dir), 0, length);
            if (SonicGeometry.supersonicBoomAt(along) > age) continue;
            Vec3 off = mid.subtract(run.from.add(dir.scale(along)));
            if (off.horizontalDistance() > width + t.getBbWidth() * .5 || Math.abs(off.y) > 2.2) continue;
            run.struck.add(t.getUUID());
            SonicService.hit(run.owner, t, SonicGeometry.supersonicDamage(run.tier));
            SonicService.ring(run.owner, t);
            if (Signatures.boss(t)) continue;
            // Thrown aside, off the line the boom runs down, and a little along it.
            Vec3 side = off.multiply(1, 0, 1);
            if (side.lengthSqr() < 1e-3) side = new Vec3(-dir.z, 0, dir.x).scale((t.getId() & 1) == 0 ? 1 : -1);
            SonicService.push(t, side.normalize().scale(.9).add(dir.scale(.25)).add(0, .4, 0));
        }
    }

    static void forget(ServerPlayer p) { RUNS.remove(p.getUUID()); }

    static void clear() { RUNS.clear(); }

    private static long now(ServerPlayer p) { return SonicService.now(p); }
}
