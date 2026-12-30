package com.jayptucker.heroesevolved.flight;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.FlightVisualSyncService;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Cutback (Jetstream, December 2026): you dart through the foe you aim at, up to {@link #RANGE} blocks away, cutting it
 * as your body passes, and come out {@link #PAST} blocks beyond it turned to face it. Two more presses within
 * {@link #WINDOW} ticks of a pass ending (free follow-ups; a press during a pass waits for it to end) cut back through it
 * from the far side; the third pass throws it up and away (never a boss). Each pass deals {@link #damage}.
 *
 * <p>A pass is flown, not blinked: the server sets your velocity each tick along a line fixed when the pass begins
 * ({@link #SPEED} blocks a tick, under the 3.9 a vanilla motion packet carries), swept so walls stop it, and borrows
 * Skyburst's burst so cruise doesn't steer you meanwhile. The cut lands on the tick the line reaches the foe, if the foe
 * is still on it (stepping aside beats it). Runs keep their {@code ServerPlayer} and tick on the server tick.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Cutback {
    public static final String NODE = "flight_cutback";
    /** How far off the foe can be, how far past it you come out, how fast a pass flies (blocks a tick). */
    public static final double RANGE = 16, PAST = 5, SPEED = 2.6;
    /** How near the line a foe's body must be to be cut. */
    public static final double REACH = 1.2;
    /** Ticks after a pass ends that the next press still cuts back; passes in a run. */
    public static final int WINDOW = 60, PASSES = 3;

    /** One pass's damage, before half of what a fall adds to a blow. */
    public static float damage(int tier) { return 2 + .5F * Mth.clamp(tier, 1, 5); }

    /** How far along its line a pass has flown {@code age} ticks after it began. */
    public static double flown(float age) { return Math.max(0, age) * SPEED; }

    private static final class Pass {
        final Vec3 start, dir; final double length, toFoe; int age; boolean cut;
        Pass(Vec3 start, Vec3 dir, double length, double toFoe) { this.start = start; this.dir = dir; this.length = length; this.toFoe = toFoe; }
    }
    private static final class Run {
        final ServerPlayer owner; final ServerLevel level; final int tier; LivingEntity target;
        Pass pass; int passes, waited; boolean queued;
        Run(ServerPlayer owner, int tier, LivingEntity target) {
            this.owner = owner; this.level = owner.serverLevel(); this.tier = tier; this.target = target;
        }
    }
    private static final Map<UUID, Run> RUNS = new HashMap<>();

    private Cutback() {}

    /** The foe a pass would go through now, or null. */
    public static LivingEntity aim(ServerPlayer p) {
        return Targeting.livingEntityInRange(p, RANGE, net.minecraft.world.level.ClipContext.Fluid.NONE,
                t -> FlightSkillService.hostile(p, t));
    }

    public static boolean canUse(ServerPlayer p) { return !RUNS.containsKey(p.getUUID()) && aim(p) != null; }

    /** Whether a run is going (a pass flying, or waiting for the next press). */
    public static boolean running(ServerPlayer p) { return RUNS.containsKey(p.getUUID()); }

    /** Whether a pass is flying now: no other maneuver starts meanwhile. */
    public static boolean passing(ServerPlayer p) {
        Run run = RUNS.get(p.getUUID());
        return run != null && run.pass != null;
    }

    static boolean start(ServerPlayer p, int tier) {
        LivingEntity target = aim(p);
        if (target == null || RUNS.containsKey(p.getUUID())) return false;
        if (!FlightService.hasActiveSession(p)) FlightService.startFlightSession(p, 0);
        Run run = new Run(p, Mth.clamp(tier, 1, 5), target);
        RUNS.put(p.getUUID(), run);
        return begin(run);
    }

    /**
     * The next press: during a pass it waits for the pass to end; after one, it cuts back through the foe. False when no
     * run waits (or it has run out), so the key casts as usual.
     */
    public static boolean press(ServerPlayer p) {
        Run run = RUNS.get(p.getUUID());
        if (run == null) return false;
        if (run.pass != null) {
            if (run.passes + (run.queued ? 1 : 0) >= PASSES) return true;
            run.queued = true;
            return true;
        }
        if (run.passes >= PASSES || run.waited > WINDOW || !begin(run)) { end(run); return false; }
        return true;
    }

    /** Plans a pass through the foe and sets off; false if the foe is gone or out of reach. */
    private static boolean begin(Run run) {
        ServerPlayer p = run.owner;
        LivingEntity t = run.target;
        if (t == null || !t.isAlive() || t.level() != run.level || !p.hasLineOfSight(t)) return false;
        Vec3 body = FlightVisualGeometry.bodyCenter(p.position()), foe = t.getBoundingBox().getCenter();
        double toFoe = body.distanceTo(foe);
        if (toFoe > RANGE + PAST + 2 || toFoe < 1e-3) return false;
        Vec3 dir = foe.subtract(body).scale(1 / toFoe);
        run.pass = new Pass(p.position(), dir, toFoe + PAST, toFoe);
        run.waited = 0;
        run.queued = false;
        int ticks = Mth.ceil(run.pass.length / SPEED);
        FlightDynamicsService.beginBurst(p, ticks + 1);
        ArmPosePayload.show(p, ArmPose.FLIGHT_BRACE, ticks + 2);
        Vec3 from = FlightVisualGeometry.bodyCenter(run.pass.start);
        SetPiecePayload.send(run.level, Piece.FLIGHT_CUTBACK, from, from.add(dir.scale(run.pass.length)), run.passes + 1, p);
        run.level.playSound(null, p.blockPosition(), SoundEvents.BREEZE_JUMP, SoundSource.PLAYERS, .9F, 1.5F + .15F * run.passes);
        return true;
    }

    @SubscribeEvent
    public static void serverTick(ServerTickEvent.Post event) { tick(event.getServer()); }

    public static void tick(MinecraftServer server) {
        if (RUNS.isEmpty()) return;
        for (var entry : List.copyOf(RUNS.entrySet())) {
            Run run = entry.getValue();
            ServerPlayer p = run.owner;
            if (p.getServer() != server || RUNS.get(entry.getKey()) != run) continue;
            if (!p.isAlive() || p.isRemoved() || p.serverLevel() != run.level || !PowerRules.canAct(p)
                    || !SkillTreeService.has(p, NODE)) {
                RUNS.remove(entry.getKey(), run);
                if (run.pass != null) halt(p);
                continue;
            }
            if (run.pass == null) {
                if (++run.waited > WINDOW) RUNS.remove(entry.getKey(), run);
                continue;
            }
            // Another maneuver (a roll, a coil, a dive, the Tempest) takes the flight over: the pass stops where it is.
            if (FlightDynamicsService.isCharging(p) || DiveBombService.isDiving(p) || FlightService.isCycloneActive(p)
                    || FlightSkillService.isRolling(p)) {
                RUNS.remove(entry.getKey(), run);
                run.pass = null;
                ArmPosePayload.clearIf(p, ArmPose.FLIGHT_BRACE);
                continue;
            }
            fly(run);
        }
    }

    /** One tick of a pass: along its line, swept, cutting the foe as the line reaches it. */
    private static void fly(Run run) {
        ServerPlayer p = run.owner;
        Pass pass = run.pass;
        p.resetFallDistance();
        // The last step was sent last tick: stop now, turned to face the foe for the next pass.
        if (pass.age > 0 && flown(pass.age) >= pass.length - 1e-3) { finish(run); return; }
        double before = flown(pass.age), after = Math.min(pass.length, flown(++pass.age));
        if (!pass.cut && after + REACH >= pass.toFoe) {
            pass.cut = true;
            cut(run);
        }
        double step = after - before;
        if (step < 1e-3) { finish(run); return; }
        Vec3 actual = SpeedService.swept(p, pass.dir.scale(step)).subtract(p.position());
        // A wall: the pass ends where it is.
        if (actual.lengthSqr() < .01 * step * step) { finish(run); return; }
        FlightService.setPlayerVelocity(p, actual);
    }

    /** The cut: the foe's body must still be on the line (it can step aside). The third throws it, unless it is a boss. */
    private static void cut(Run run) {
        ServerPlayer p = run.owner;
        LivingEntity t = run.target;
        Pass pass = run.pass;
        if (t == null || !t.isAlive() || t.level() != run.level) return;
        Vec3 foe = t.getBoundingBox().getCenter(), from = FlightVisualGeometry.bodyCenter(pass.start);
        double along = foe.subtract(from).dot(pass.dir);
        Vec3 nearest = from.add(pass.dir.scale(Mth.clamp(along, 0, pass.length)));
        if (nearest.distanceTo(foe) > REACH + t.getBbWidth() * .5 + .4) return;
        boolean last = run.passes == PASSES - 1;
        Signatures.hit(t, p.damageSources().playerAttack(p), damage(run.tier) + (float) (Height.blow(p) - FlightGeometry.BLOW) * .5F);
        // As long as they hit, it costs them nothing.
        Height.fought(p);
        if (last) {
            Signatures.fling(t, pass.dir.multiply(1, 0, 1).scale(.9).add(0, .75, 0));
            ArmPosePayload.show(p, ArmPose.FLIGHT_UPPERCUT, 10);
        }
        SetPiecePayload.send(run.level, Piece.FLIGHT_STRUCK, foe, foe.add(pass.dir), last ? 2 : 1, null);
        run.level.playSound(null, t.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, .9F, 1.3F + .1F * run.passes);
        run.level.playSound(null, t.blockPosition(), SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, last ? .9F : .45F, 1.4F);
    }

    private static void finish(Run run) {
        ServerPlayer p = run.owner;
        halt(p);
        run.pass = null;
        run.passes++;
        ArmPosePayload.clearIf(p, ArmPose.FLIGHT_BRACE);
        if (run.target != null && run.target.isAlive()) face(p, run.target.getBoundingBox().getCenter());
        if (run.passes >= PASSES) { RUNS.remove(p.getUUID(), run); return; }
        if (run.queued && !begin(run)) RUNS.remove(p.getUUID(), run);
    }

    private static void halt(ServerPlayer p) {
        FlightDynamicsService.endBurst(p);
        FlightService.setPlayerVelocity(p, Vec3.ZERO);
        FlightVisualSyncService.syncToTrackingPlayers(p);
    }

    /** Turns you to look at the foe without touching where your own client has you. */
    private static void face(ServerPlayer p, Vec3 at) {
        Vec3 d = at.subtract(p.getEyePosition());
        float yaw = (float) (Mth.atan2(-d.x, d.z) * Mth.RAD_TO_DEG), pitch = (float) (-Mth.atan2(d.y, d.horizontalDistance()) * Mth.RAD_TO_DEG);
        p.setYRot(yaw);
        p.setYHeadRot(yaw);
        p.setYBodyRot(yaw);
        p.setXRot(pitch);
        if (p.connection != null)
            p.connection.teleport(p.getX(), p.getY(), p.getZ(), yaw, pitch,
                    EnumSet.of(RelativeMovement.X, RelativeMovement.Y, RelativeMovement.Z));
    }

    private static void end(Run run) { RUNS.remove(run.owner.getUUID(), run); }

    /** Death, logout, a respec or the power taken: the pass stops where it is. */
    public static void forget(ServerPlayer p) {
        Run run = RUNS.remove(p.getUUID());
        if (run != null && run.pass != null) {
            FlightDynamicsService.endBurst(p);
            ArmPosePayload.clearIf(p, ArmPose.FLIGHT_BRACE);
        }
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) { RUNS.clear(); }
}
